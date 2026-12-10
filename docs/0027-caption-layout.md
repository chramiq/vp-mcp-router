# 0027: captions are laid out by VP's editor, not by the API

## Context

A shape placed through `create_element` renders **without its name**. Read-back after placement:
caption `0×0`, `presentationOption = 4`.

The presentation option is not the cause. Every VP-authored shape in the project (class, actor,
table, note) also reads back `4` (`FOLLOW_DIAGRAM`) and draws its name. The caption is simply never
laid out — VP does that in its editor, and an API-created view never gets that pass. The
Actor/State2/DecisionNode recipes in `createElement` are hand-computed geometry working around the
same gap for three specific types.

Same family, third symptom: a named connector's label is drawn wherever the last free caption slot
was, which for an API-created link is the top-left corner of the canvas.

This is also the caption open item recorded twice before: ADR-0013 ("State captions don't show
names — same class of bug as actor captions, open item") and ADR-0015 ("State/decision captions:
zero-area caption boxes"). Those recipes stay; what changes is that they are no longer the only
path.

## API surface

- `IBaseDiagramElement.resetCaption()`, `resetCaptionSize()` — the recompute. `ICaptionUIModel`
  has only geometry (`get/setWidth`, `get/setHeight`, `setBounds`, `setSide`, `setVisible`), so it
  cannot recompute anything itself.
- `ICaptionUIModel.SIDE_FREEMOVE` (12) — free placement, used for connector labels.
- `IConnectorUIModel.getPoints()` — the routed polyline, source for the label anchor.

## Decision

- `settleCaption(view)` runs after `create_element` places a view: `resetCaptionSize()` **then**
  `resetCaption()`, nothing else. Size before content matters — the other order leaves the old box
  in place. It runs *before* the Actor/State2/DecisionNode geometry recipes, which are more
  specific and still win.
- `placeConnectorCaption(connector)` runs when `connect` carries a name (a JSON-null name is not
  a name): `SIDE_FREEMOVE` plus bounds centred on the middle segment of the routed polyline, six
  points above it. The box keeps a minimum of 120×16 so a short label like `WSS` does not produce a
  hairline caption; those two minima and the offset are deliberate, not derived.
- `presentationOption` is never touched. Pinning it to `STANDARD` would override the diagram's
  icon/keyword look, and the option is not the defect.

## Consequences

- Shapes created by `create_element` draw their names.
- Connector labels sit on their link instead of in the canvas corner.
- Scope: `create_raw`, `show_element` and `duplicate_diagram` also create views and are **not**
  covered here — deferred rather than widened in this PR.
- Both resets park a flag inside VP, so a read issued in the same batch still reports `0×0`; the
  caption is correct on the next tool request. That is why the live check below reads the diagram
  again in a separate call.

## Verification

Live on VP 18.1, throwaway deployment diagram: a component's caption went `0×0` → `156×50` and
rendered `«component» ProbeComp`; the read-back happened on a later request, as the deferred reset
requires.

Regression check on the recipes, same session: an Actor created through the API keeps its recipe
caption exactly — box `100,100 40×70`, caption `95,170 50×15` — so the deferred recompute does not
undo hand-computed geometry.

Unit layer: `CaptionSettlementTest` — size-before-content order, connector captions, the label
anchored on the middle segment of a 4-point route (for even `n`, `(n-1)/2` selects the left middle
segment while `n/2` selects one segment too many), no presentation-option override, null view.

# 0029: choose the shape when placing an element or a connector

## Context

`create_element` and `connect` could only place from a model type: model-first
`createDiagramElement(diagram, model)` with a hardcoded fallback (`LifeLine → InteractionLifeLine`).
ADR-0014 made that a creation *strategy* rather than a type switch; this adds the caller's explicit
choice to it, without removing the model-first attempt or its fallback.
Some shapes are not reachable that way:

- On a deployment diagram, `create_element {model_type: "Interface"}` is refused — VP answers
  `Cannot place "Interface" on this diagram`. The interface ball is a connector-created shape.
- VP's provided/required interface comes from internal creators (`ProvidedInterface` → `Realization`,
  `RequiredInterface` → `Usage`), reachable only through the typed connector overload.

A caller had no way to ask for such a shape and no way to learn why it was refused.

## API surface

- `DiagramManager.createDiagramElement(IDiagramUIModel, String shapeType)`,
  `IDiagramUIModel.createDiagramElement(String shapeType)` — shape-first placement.
- `DiagramManager.createConnector(IDiagramUIModel, String connectorType, IDiagramElement,
  IDiagramElement, Point[])` — the typed overload `connect` already used for ER foreign keys.
- `IBaseDiagramElement.setModelElement(IModelElement)` / `getModelElement()` — who owns the view.

## Decision

- Both ops accept an optional `shape`, passed to the shape-first calls. Existing no-shape
  model-first placement and the LifeLine view-first fallback keep their previous behavior.
- The view's own model wins when it has one; otherwise the model built from `model_type` is bound
  with `setModelElement`. The applied entry reports the effective `vp_id`.
- A connector shape supplies its own model, so `rel_type` becomes optional on `connect`; when it is
  given it is still validated.
- A shape connector has no `Association` ends, so end fields (`*_multiplicity`, `*_aggregation`,
  `*_navigable`, `identifying`) are rejected when `shape` is present instead of being applied to
  nothing.
- Shape-carrying ops are planned **unverified**: VP may veto the shape or bind a different model,
  and only a read-back can tell. A refusal names the shape instead of a bare "cannot place".

## Consequences

- An interface can be built end to end: `create_element {model_type: "Class", shape:
  "StructuredInterface"}` places it (VP auto-names it `Class`, reported as `name_warning`), then
  `update_element {name, stereotypes: ["Interface"]}` renders it as a ball, with `Realization` from
  the provider and `Usage` from the consumer.
- Measured limits, recorded so they are not rediscovered: `shape: "Interface"` refused on
  deployment diagrams; `ProvidedInterface`/`RequiredInterface` connector shapes refused there too;
  `ComponentInterface` places an **invisible** shape bound to a `Component`, so it is not a
  substitute.
- A shape that places but binds a different model surfaces as `name_warning`, never as a silent
  rename.

## Verification

Live on VP 18.1, throwaway deployment diagram: `StructuredInterface` placed and rendered as a ball
with its name; the same request through `model_type: "Interface"` alone was refused;
`ProvidedInterface` as a connector shape returned null and failed naming the shape;
`ComponentInterface` placed but stayed invisible.

Unit layer: `PlanValidatorTest` — shape planned and marked unverified, blank/non-string shapes
rejected, typed connector shape planned separately from `rel_type`, and shape alone accepted
without `rel_type`. `ViewFirstPlacementTest` pins model-first versus LifeLine fallback identity.

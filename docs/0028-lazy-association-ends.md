# 0028: association ends are built lazily; report what cannot be applied

## Context

`connect` created a relationship model and set its end properties in the same call. VP, however,
builds association ends lazily, together with the open diagram. When the diagram had not been
opened by the batch flow, `getFromEnd()`/`getToEnd()` could come back `null`, and
`applyAssociationEnd` returned on anything that was not an `IAssociationEnd` — no error, no note,
and no key in the applied entry. A caller asking for `0..1` / `0..*` had no way to tell whether the
multiplicity had been written.

## API surface

- `IDiagramManager.openDiagram(IDiagramUIModel)` — already called by `create_diagram`.
- `IEndRelationship.getFromEnd()/getToEnd()` — present only after VP builds them.
- `IAssociationEnd.setMultiplicity/setAggregationKind/setNavigable` (ADR-0024).

## Decision

- `connect` opens the diagram before building the connector.
- Requested end fields that cannot be applied are reported in `skipped_fields`, matching the
  `update_member` convention. The filter lives in `requestedEndFields(op, prefix)`, a pure helper,
  so the reporting rule is unit-tested without VP.

## Consequences

- Multiplicities survive on every relationship whose ends are `IAssociationEnd`.
- Where they cannot be applied the applied entry says which fields were dropped, instead of the
  caller discovering it by reading the model back. That includes `identifying` on every non-FK,
  aggregation/navigability on a ForeignKey, and all requested end fields on models without ends.
- `openDiagram` is the same call `open_diagram` makes, so it activates the diagram's tab. In a
  batch that means one activation per `connect`; memoising it per batch is a follow-up, recorded
  rather than hidden because it is a visible side effect of this fix.

## Verification

Unit layer: `EndFieldReportingTest` — order, empty case, explicit-null versus `false`, models
without ends, unsupported ForeignKey fields, and `identifying` with valid association ends.
Live on VP 18.1, deployment diagram: an association carried `from_multiplicity = 0..1` and
`to_multiplicity = 0..*` through apply, both echoed from the model and drawn on the canvas.

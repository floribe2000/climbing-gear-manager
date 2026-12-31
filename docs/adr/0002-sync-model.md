# 2. Synchronise changed fields, the server decides

## Context

The Android app works offline for days. The same person edits the same inventory on several devices, possibly with
different versions of the app.

## Decision

Clients send mutations and pull changes, see `docs/PLAN.md` §7 and `core.sync`.

- An update contains only the fields that were changed, and the last write per field wins. A field is always sent as a
  whole, for example the complete list of items in a kit.
- `null` clears a field, a missing field stays as it is.
- Every mutation names its record in `recordId`, because an update or a delete does not contain the record's id.
- A rejected mutation is answered with a fixed reason, which the app can translate, and with the server's version of
  the record. A retry gets the same rejection. Without the record the client could not undo its change: an unchanged record does not show up in the next pull.
- Values of an enum that an app does not know are shown as `UNKNOWN`. An update does not send that value, because the
  field did not change, and the shared validation refuses it in new records.
- The owner of a record cannot be changed by an update.
- An inspection changes its item on the server. The newest inspection decides about the condition, not the one that
  arrives last. If clients sent the condition themselves, an old "passed" from a phone that was offline could replace a
  newer "damaged".
- After an app update the client pulls everything again, because the older version may have skipped or simplified data.

## Consequences

- An old device cannot revert an inspection that was recorded on another one.
- Two devices that change the same kit at the same time keep only the later list. This is also accepted for the
  members of a club (record 3), because it is rare and the app tells the user about it.

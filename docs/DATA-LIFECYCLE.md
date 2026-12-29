# Data lifecycle: what happens when something is deleted

Upkeep keeps five tables. Rows are cheap; a user's records are not, so every delete rule is a
deliberate choice rather than a cascade default.

```
rooms ──1:n──▶ items ──1:n──▶ tasks ──1:n──▶ service_logs
                 └──1:n──▶ documents
```

All foreign keys are enforced by SQLite (Room turns them on), and every child column is
indexed.

## The rules

### 1. Delete a room → the items survive
`items.room_id` is `ON DELETE SET NULL`.

A room is a label, and losing a label must never lose records. The items stay, become
"unassigned" (the card in Home shows them under *Your things*, not under any room), and the
user can move them later. Tasks, logs, documents and photos are untouched.

### 2. Delete an item → its tasks, logs and documents go with it
`tasks.item_id` and `documents.item_id` are `ON DELETE CASCADE`; `service_logs.task_id` is
`ON DELETE CASCADE` too, so the whole subtree goes in one transaction.

A task like "replace the water filter" has no meaning without the thing it describes, and a
document that belongs to nothing would still surface in vault search while pointing at an item
screen that no longer exists. Keeping them would also inflate the cost view with spend that no
longer has an owner.

**Consequence, and it is a real one:** deleting an item deletes its cost history. The
confirmation dialog in phase 2 must say so, and offer the export first.

### 3. Delete a task → its service history goes with it
History rows are keyed to a schedule. Today they cannot be attributed or displayed without it.
If phase 3 needs "what did I spend on this item" after a schedule was retired, the fix is to
retire the task (an `archived` flag) rather than delete it — a schema migration, not a
cascade change.

### 4. Files are never deleted by the database
Photos and scanned documents live in app-private storage (`files/photos`, `files/documents`);
the database stores only paths. SQLite cannot unlink files, so deletion is two-phase:

1. **Same transaction as the row delete:** the repository collects the file paths that are
   about to become unreachable.
2. **After the transaction commits:** it deletes those files best-effort. A failed `unlink`
   must never roll back a delete the user asked for.
3. **Safety net (phase 4):** an orphan sweep on app start compares the file tree against the
   paths in `documents.file_path` and `items.photo_path` and removes strays left behind by a
   crash between commit and unlink.

Phase 6 (ZIP backup/import) reuses the same two lists, so backup never depends on the sweep.

### 5. Nothing outside app-private storage is touched
Upkeep has no storage permissions, no `INTERNET` permission and no shared-file access. A
deleted document removes a copy the app made, never the photo the user took.

### 6. Deletion is permanent (for now)
There is no soft-delete column in schema version 1. If phase 3 adds "Undo" to item deletion,
it needs a `deleted_at` column plus a migration — a deliberate decision to make later, not an
accident of the schema.

# Data lifecycle: what happens when something is deleted

Upkeep keeps five tables, plus a small DataStore file for settings. Rows are cheap; a user's
records are not, so every delete rule is a deliberate choice rather than a cascade default.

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
There is no soft-delete column in schema version 2. If a later phase adds "Undo" to *item*
deletion, it needs a `deleted_at` column plus a migration — a deliberate decision to make later,
not an accident of the schema.

Deleting a task **completion**, by contrast, is fully reversible: see below.

## Completion is a write, and Undo is a second write

Marking a task done writes two things that must agree:

1. a `service_logs` row (the history entry, with optional cost and who did it), and
2. the task's new `next_due_date`, calculated by `RecurrenceCalculator`.

Both happen inside one `RoomDatabase.withTransaction` block in `TaskRepository.completeTask`,
so no observer can ever see "done but not rescheduled" or the reverse. The returned
`TaskCompletion` carries the new log id and the *previous* due date; that object is the entire
state Undo needs, which is why Undo cannot guess and cannot restore the wrong date.

`undoCompletion` deletes the log by id and writes the previous due date back, again in one
transaction. It is idempotent: running it twice leaves the same state.

The phases here are deliberately asymmetric with deletion: a completion is another row, so
reversing it is exact. A deleted *item* is gone along with its subtree, so undoing that would
need a soft delete, and it does not pretend to offer one.

## Snooze is a date change, not a record

Snoozing a task writes **one column** — `tasks.next_due_date` — and nothing else. No service log
is written, because nothing was done; no "snoozed" flag is stored, because a snooze is
indistinguishable from a due date the user chose. The returned `TaskSnooze` carries the previous
due date, which is all Undo needs to put it back exactly.

The target is the later of the option's offset from today and one day after the task's own due
date, so snoozing is strictly forward. Snoozing an overdue task therefore lands in the future,
not "tomorrow" relative to a date that has already passed.

## What the reminder job remembers, and where

Two things could be stored and only one is:

* **"What is due" is never stored.** The daily worker reads it from `tasks.next_due_date` at the
  moment it runs. A cached list would go stale the instant the user completes something from a
  notification, and would need invalidating from every write path.
* **"Have I already said this warranty is ending?" is stored**, in DataStore
  (`warranty_notified`, a set of `"itemId:daysLeft"` keys capped at 200). It is a fact about
  notifications, not about the user's data: it needs no migration, it is safe to lose (the worst
  case is one repeated warning), and it must not survive as a row that a future schema has to
  carry. Old keys are trimmed when the cap is reached.

Nothing about notifications is written to Room, so a user who denies the permission, or mutes a
channel, changes nothing in the database — and uninstalling is still a complete delete.

## Schema version 2

`tasks.anchor_date` was added for fixed calendar schedules. It is nullable and additive, so
existing rows keep working: a null anchor falls back to the task's current due date when the
schedule is read (`TaskEntity.toSchedule()`). `MIGRATION_1_2` performs a single
`ALTER TABLE tasks ADD COLUMN anchor_date INTEGER`; there is **no destructive fallback** in the
builder, because silently dropping a user's history is never the right answer to a missing
migration.

---

## Schema version 3: documents and the search index

Version 3 adds one real table (`documents`) and one virtual table (`search_index`). The rules
above did not change; documents inherit rule 2 (deleting an item deletes its documents) through a
`FOREIGN KEY … ON DELETE CASCADE`, exactly like tasks and logs.

### A document owns exactly two files

| Stored | Path | Written when |
| --- | --- | --- |
| the original | `files/documents/<uuid>.<ext>` | the pick is accepted, before the row exists |
| the thumbnail | `files/thumbnails/thumb-<uuid>.jpg` | after the copy, 512 px, JPEG q80 |

The copy is the point: a content URI from the scanner, the photo picker or a file provider can be
revoked, moved or emptied at any time. Upkeep never reads the original again, so nothing breaks
when it disappears.

### Deleting a document

`DocumentRepository.deleteDocument` reads the row's two paths first, deletes the row and its index
entry in **one transaction**, and only then unlinks the files. The order matters: a crash between
the steps leaves an unreferenced file, which the sweep removes; the reverse order could leave a
row pointing at nothing.

### Three ways a file can be left behind — and the answer to each

1. **The pick was copied but the editor was abandoned.** `DocumentEditorViewModel.onCleared`
   deletes both files unless the row was saved. This is the normal cancel path, and it happens
   before the screen's exit animation finishes.
2. **The pick was replaced by a second pick.** The first copy is unlinked as soon as the second
   copy succeeds, so at most one unsaved copy exists at a time.
3. **The app died mid-copy or mid-delete.** Nothing in the app can clean up after a process death,
   so `DocumentRepository.runMaintenance()` runs once at startup: it lists every path still
   referenced by `documents`, `items` and `service_logs` and deletes every file in the app's own
   `documents/`, `thumbnails/` and `photos/` directories that no row mentions. It never touches
   anything outside app-private storage (rule 5) and it does nothing at all when there are no
   records, so a fresh install cannot delete a file it is about to be told about.

A cancelled scan never reaches any of this: `DocumentScanner.parseResult` returns `null` for a
non-`RESULT_OK` result, and `onPicked(uri = null)` returns immediately. Nothing is copied, so
there is nothing to sweep.

### The search index is derived data

`search_index` holds nothing that is not already in `items`, `tasks` and `documents`: a `title`
and a `body` for each row, keyed by `docid = refId * 10 + kind` (1 item, 2 task, 3 document).
SQL triggers keep it in step on insert, update and delete, so it cannot drift while the app runs.

If it is ever wrong — a migration that predates a trigger, a future bug — it is safe to throw away
and rebuild, because it is derived. That is exactly what startup does when the index is empty but
records exist, and what `DocumentRepository.rebuildSearchIndex()` does on demand.

Deleting a row never depends on the index: the transaction deletes the real row first, and the
trigger (plus an explicit delete, belt and braces) removes the index entry.

### What is *not* indexed

- **File contents.** Only recognised text is indexed, and only once the user has saved the
  document.
- **Anything outside the app.** No content URI, no path and no thumbnail is written into the
  index; this is why a search result is a *link to a record*, never a link to a file.
- **The text before it is confirmed.** Recognition runs in the editor and lives in the form until
  Save. Abandon the editor and the recognised text is gone with the copy — deliberately, because
  it describes a document that does not exist.

# Step 3 — Custom and imported exercise definitions, one device

Backup and restore of exercise rows whose `source` is `import` or `user`. Shipped RepDB exercises
stay in the app binary and are not uploaded.

This step also folds body-weight backup into one backup process. Plans, sessions, diet phases, and
an in-progress workout stay out of backup.

Cloud writes go to the Firestore database of the Firebase project this build is configured with:
`bybon-stg` for debug, `bybon-f343b` for release.

## Domain

`ExerciseDefinition` carries `source`: `Shipped`, `Import`, or `User`. `id` and `name` are
non-blank. Strong-import nulls stay allowed. `updatedAt`, `deleted`, and `isArchived` are not
fields on that type.

A separate local sync row, keyed by exercise id, remembers a pending upsert or delete until that
Firestore write succeeds. After it succeeds, the sync row goes away. Upload re-reads the live Room
row. If an upsert’s row is gone, that write becomes a tombstone.

Shipped rows never get a pending sync row.

## Firestore

```
users (collection)
  └── {uid} (document)
        └── exercises (subcollection)
              └── some-new-lift (document)
                    name: Some New Lift
                    source: import
                    bodyPart: null
                    equipment: null
                    mechanic: null
                    primaryMuscles: []
                    secondaryMuscles: []
                    equipmentSlug: null
                    forceType: null
                    difficulty: null
                    tags: []
                    description: null
                    instructions: null
                    tips: null
                    imageStart: null
                    imagePeak: null
                    imageMain: null
                    updatedAt: <server timestamp>
                    deleted: false
```

The document ID is the exercise id. The document stores the full definition plus `source`,
`deleted`, and `updatedAt`. `updatedAt` is the time of the write. A delete keeps the document and
sets `deleted: true` with a new `updatedAt`. Image URL fields are stored when present. Import and
user rows usually have none.

Only that signed-in user can read and write their `users/{uid}` tree.

An invalid document fails the exercise slice: blank id, missing `updatedAt`, unknown `source`,
`source` `shipped`, or a definition that fails the id/name invariants. Pending exercise sync rows
stay.

## Backup process

One process runs the slices. Sign-in and app start run the full process: weights, then exercises.
A weight save or delete requests a weights-only run. A Strong import that adds at least one
exercise requests an exercises-only run. Later custom create, edit, or delete can request that
same exercises-only run. A signed-out user runs no sync. The job requires a network.

Each slice keeps its own last uid, cursor, pending rows, and last success. A conflict or failure
in one slice does not stop the other slice.

A full read of a slice runs on sign-in, when that slice’s cursor is missing, and when the
signed-in uid differs from that slice’s last uid. Every other run uploads that slice’s pending
rows and queries documents whose `updatedAt` is greater than the cursor.

The previous `weight-sync` job is replaced by this process.

## After sign-in

A successful sign-in runs the full process.

For exercises:

- The phone has no import or user exercises and the cloud has at least one non-deleted document:
  restore those definitions and show a summary.
- The cloud has no non-deleted documents: upload every import and user exercise on the phone. Do
  not ask.
- A cloud id the phone does not have, when every shared id already matches: add it and show the
  summary.
- A cloud id that already exists on the phone as shipped: conflict. Apply nothing for exercises.
- A shared id whose definition or source differs, or a cloud tombstone for a live phone import or
  user row: conflict. Apply nothing for exercises.
- The summary, when a restore imported at least one exercise, shows how many. A restore that
  imports nothing shows no summary.

A different user, while the phone has import or user exercises, conflicts the exercise slice,
including when that user’s cloud is empty. Shipped rows alone do not count.

Conflict is detect-and-report only. The phone and the backup stay as they are for that slice.

## Account

Account shows one combined backup status and still reports weights and exercises separately.

- Combined pending if either slice is pending.
- Combined last backup only when both slices finished with nothing pending.
- Each category shows its own pending, last success, summary, conflict, and failure.

One notification covers a conflict or failure in either slice. Tap opens Account.

Sign-out from the Account screen does not restore and does not delete local exercises.

## Done when

- Sign-in on a debug build uploads local import exercises when the cloud has none.
- A Strong import that adds an exercise, while signed in, uploads that definition.
- Clearing app state and signing in again restores those import exercises and shows how many.
- Shipped catalog rows are not written to Firestore.
- A weight conflict or failure still lets exercise backup run.
- Account shows combined backup status and per-category weight and exercise lines.

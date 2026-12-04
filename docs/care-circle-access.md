# 11.1 Care Circle Access Control

Shared pet profiles and records are restricted to caregivers the pet owner has authorized. The owner chooses, per caregiver, which of four permissions they have, and can remove them at any time.

## Data model

A pet becomes shared when its owner taps **Share with caregivers** on the Care Circle screen. That creates `pets/{petId}` (same id as the local pet):

| Field | Meaning |
|---|---|
| `ownerId` | The owner's uid. Has every permission. Only the owner changes access. Can't be changed. |
| `ownerName` | Shown to caregivers ("Shared by …"). |
| `name` | Pet name (also used by `ReminderRepository.loadMyPets`). |
| `members` | Uids allowed to open the pet. The owner is always a member. |
| `access` | `uid -> {name, role, view, logs, reminders, documents}` for each caregiver. |

| Permission | Allows |
|---|---|
| `view` | Reading the pet's records: documents, reminders, logs, activity and anything else under the pet |
| `logs` | Adding and editing care logs (`logs`), and marking a reminder done (`lastDoneAt` only) |
| `reminders` | Creating, editing and deleting reminders |
| `documents` | Adding, editing and deleting documents (Firestore entry and the Storage file) |

New caregivers start as: **Family**: view + logs. **Sitter**: logs only. (`CareAccess.newEntry`)

Members without `view` can still read the pet document itself (name and the access map), so they can see what they're allowed to do.

## Where it's enforced

- **`firestore.rules`**, `match /pets/{petId}`: the real enforcement. Covered by the tests listed below.
- **`storage.rules`**: the same checks for `pets/{petId}/documents/**` files. Not deployed yet; Firebase Storage has to be enabled first, and Storage needs the Blaze plan.
- **`CareAccess.java`**: the same rules in plain Java for the UI (`CareAccessTest`).
- **`CareCircleRepository.java`**: share, add caregiver by account email, set permission, remove, leave. Each change is also written to `pets/{petId}/activity` (11.2).
- **`PhaseTwoScreens.careCircle()`**: the Care Circle and per-person access screens. Signed out, they show the old sample screens, labeled as samples.

## Rules tests

The rules were checked with the Firestore emulator (`@firebase/rules-unit-testing`). The checks cover:

- strangers and signed-out users can't read a pet or its records
- caregivers can't grant themselves permissions, add or remove people, rename, delete or take over a pet
- caregivers can leave, and lose record access right away
- each record type follows its permission
- the activity log can't be edited or deleted, even by the owner
- the existing sitter link and user rules still behave the same

## Known gaps / for the team

- **Caregivers can't open shared pets yet.** Pets are still stored only on each phone. A caregiver's app lists only their own local pets, so a pet shared with them shows up only where the app reads Firestore (reminders via `loadMyPets`). Loading shared pets into the pet list belongs with 3.1 Care Circle / pet sync.
- **Adding a caregiver uses their account email.** It looks up `users` by `email`. That works because of the existing rule letting any signed-in user read every `users/{uid}` document. That rule also exposes everyone's profile (name, email, phone, birthday, photo) to any signed-in user. It should be narrowed, for example to a separate `userLookup/{email}` collection with only uid and name. This overlaps with 3.1's invite flow (Leon).
- **Screens don't yet hide actions a caregiver lacks.** The rules reject the write, and the app shows the error message. `CareCircleRepository.get().can(CareAccess.DOCUMENTS)` etc. can be used to hide buttons.
- **Deploying** replaces the live rules: review the diff first. `npx firebase-tools deploy --only firestore:rules --project purrfolio-b1e6a`

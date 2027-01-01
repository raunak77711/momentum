# Roles, administrator sign-in and the Admin Console

Momentum has two workspaces in one desktop application:

| Workspace | Who | Window title | Purpose |
|---|---|---|---|
| **User Workspace** | role `USER` | "Momentum – (name)" | Plan and record one's own activities, goals and categories |
| **Admin Console** | role `ADMIN` | "Momentum – Admin Console" | Manage the accounts, activity records and categories stored on this computer |

The coursework specification asks for an Admin Dashboard. It does **not** ask for separate
roles or a separate administrator login. Those are a design enhancement, made so that managing
the system is clearly separated from using it.

Test IDs: `TC-…` in [testing/automated-test-results.md](testing/automated-test-results.md),
`AUI-…` in [testing/admin-ui-walkthrough-results.md](testing/admin-ui-walkthrough-results.md).

## 1. Setting up the administrator

There is no built-in administrator account and no default password. The first administrator is
created once on each computer:

1. Start Momentum and press **Admin Login** on the sign-in screen.
2. Press **Set up administrator**. It is only shown while there is no active administrator.
3. Momentum writes a one-time code to `admin-setup-code.txt` in the data folder. Press **Open
   data folder**, open that file and read the code (`XXXX-XXXX-XXXX`).
4. Type the code, then choose a name, a username and a password, and press **Create
   administrator**. The Admin Console opens and the code file is deleted.

After that, sign in through **Admin Login** every time.

**Why a code?** Somebody has to be the first administrator, and the program cannot know who is
allowed to be. Reading the file proves that the person can open files on this computer, which
somebody who only sees the Momentum window has not proved. The code:

- comes from `SecureRandom`: 12 characters out of 31, without look-alikes such as 0/O and 1/I/L;
- is new each time the set-up screen is opened, and works only until Momentum is closed or the
  administrator is created;
- is compared with `MessageDigest.isEqual`, like a password hash.

**Forgotten administrator password.** There is no reset. A person who may change files on this
computer can close Momentum, make a copy of the data folder, and delete the administrator's
line in `users.csv`. Momentum then offers the set-up again. This works *because* Momentum
cannot protect files from someone who can edit them (section 7).

## 2. Authentication: who are you?

```
Sign-in screen ──(Sign in)──────► AuthController.login ───────► User Workspace   (role USER)
      │  └────(Create an account)► AuthController.register ────► User Workspace   (always USER)
      └──(Admin Login)──► Admin sign-in ─► loginAdmin ─────────► Admin Console    (role ADMIN)
                              └─(Set up administrator)─► setUpAdministrator ─► Admin Console
```

| Method | Accepts | Refuses |
|---|---|---|
| `register` | valid new details | Taken names. It has **no parameter for the role**, so it can only create `USER` accounts |
| `login` | correct password and role `USER` | An administrator: "This is an administrator account. Use Admin Login to sign in." |
| `loginAdmin` | correct password **and** role `ADMIN` | A correct ordinary account: "This account does not have administrator access. Go back to the user login." |
| `setUpAdministrator` | the current code, while there is no active administrator | A wrong code, a second administrator, a damaged accounts file |

All of them use the same password check (`AuthController.checkPassword`):

- Passwords are compared as salted PBKDF2-HMAC-SHA256 hashes (600,000 iterations), as before.
- A wrong password and an unknown username give the same message after the same amount of
  hashing, so the form does not reveal which usernames exist.
- A deactivated account is refused, and only someone who typed the correct password is told so.

The Admin Login button only opens another form. Pressing it gives no rights.

A successful sign-in stores the account in `Session`. Only `AuthController` can start or end a
session, because `Session.begin` and `end` are package-private. `logout` ends it, and the
next section explains why everything is then refused.

## 3. Authorization: what may you do?

| Operation | Signed out | USER | ADMIN |
|---|---|---|---|
| Register, sign in | yes | – | – |
| Read and change **own** records, goals and categories | no | yes | an administrator account keeps no records of its own |
| Read or change **another account's** records | no | no | activity records and categories; goals are not managed in the console |
| See the account list | no | no | yes, without hashes or salts |
| Activate, deactivate or delete an **ordinary** account | no | no | yes; deleting needs the username typed |
| Deactivate or delete an **administrator** account | no | no | no |
| Change a role | no | no | no; there is no such method |
| Read the audit log, create a backup | no | no | yes |

The rules are in one class, `AuthorizationService`, and they are checked in **two places**:

1. **In the controllers.** Every administrator controller asks `requireAdmin()` before it
   reads or changes anything. Every change goes through `AdminOperations`: the permission is
   checked, the work is done, and an audit entry is written.
2. **In the data access.** `FileHandler` asks its `AccessPolicy` before it reads or writes an
   account's record files, removes an account's folder or makes a backup. Even code that forgot
   the first check could not open another account's records.

Hiding a button is only for convenience. The tests call the controllers directly, without any
screen, and are refused (TC-SEC-01 to TC-SEC-04).

**Details worth knowing:**

- `AuthorizationService` looks the account up in the account list each time. It does not trust
  the copy made at sign-in, so a deactivated account loses its rights at once.
- `FileHandler` knows only the small interface `AccessPolicy` (in `momentum.util`). The
  utilities therefore do not depend on the controllers.
- Two files are written while nobody is signed in, so the policy does not cover them:
  `users.csv` (registration) and `audit-log.csv` (a refused administrator sign-in). The audit
  log can only be read through `AuditController`, which asks `requireAdmin()`. For `users.csv`,
  `AccountRegistry` has its own rules: `addUser` accepts
  only `USER`, `addAdministrator` only works while there is no active administrator, and no
  method changes a role. Its changing methods are package-private, so no screen can call them.
- An unreadable role in `users.csv` is read as `USER`, and an unreadable status as inactive:
  damage never gives more rights (TC-MIG-04).

## 4. What the console reuses

| Page | Built from |
|---|---|
| Overview | `AdminDashboardController` adds up each account's own `DashboardController` figures, so the totals always equal what the users see. A `HashMap` adds up equal category names; a `Queue` of five keeps the latest records |
| Users | `UserManagementController`: linear search, `SortUtil.mergeSort` |
| Activity Records | `AdminActivityController` **extends** `ActivityController`: same validation, saving, rollback and undo. `SearchPipeline` runs the same binary search, linear search and merge sort for both workspaces |
| Categories | `AdminCategoryController` **extends** `CategoryController`; the page is the user's own `CategoryView` with an account selector |
| Audit Logs | `AuditController`: linear search and two filters |
| System Settings | version, data folder, counts, theme, backup |

Each account's records stay in their own `Workspace` and folder. `AdminData` keeps a
`HashMap` from username to workspace, so a record cannot move to another owner. A
`Stack` of usernames remembers whose record was changed last, so Undo reverses the latest
change in the right account.

If one account's files cannot be read, that account is left out and reported. It is not shown as
empty, because saving an empty list would destroy its records (TC-USR-08).

## 5. Audit log

Every administrative change, administrator sign-in, sign-out and refused attempt adds a line to
`audit-log.csv`:

| Column | Example |
|---|---|
| timestamp | `2026-12-29T22:01:12` |
| administrator | `nora` |
| action | `RECORD_UPDATED` |
| target | `activity:sam/11`, `category:lee/4`, `account:sam` |
| outcome | `SUCCESS`, `DENIED` (not allowed) or `FAILED` (could not be saved) |

- It holds numbers and usernames only: no titles, names, passwords or hashes.
- An administrator sign-in with a username that does not exist is logged as `unknown`. The typed
  text is not kept, because people sometimes type a password in the username field.
- If the log cannot be saved, the change itself still counts. The Audit Logs page shows the
  problem, and the entry is saved with the next one (TC-AUD-03).
- Invalid input ("title is empty") changes nothing and is not logged.

## 6. Files and the upgrade of existing accounts

| File in the data folder | Content |
|---|---|
| `users.csv` | id, username, displayName, salt, passwordHash, iterations, createdAt, **role**, **status** |
| `accounts.properties` | the next account number, so numbers are never reused |
| `audit-log.csv` | the audit log |
| `admin-setup-code.txt` | exists only during the set-up |
| `backups/momentum-backup-….zip` | backups made in System Settings |
| `users.csv.before-roles-<time>` | the old accounts file, kept by the upgrade |

**Migration.** Versions before 1.1.0 stored six columns, without id, role and status. When the
accounts are read for the first time (`AccountRegistry.load`):

1. The old format is recognised by its six columns.
2. Every account becomes an **active USER** and gets a number in registration order. Name, salt,
   hash, iterations and creation date stay as they were, so every password still works.
3. The old file is copied to `users.csv.before-roles-<time>`.
4. The new file is written to a temporary file and then moved into place.

Activity, goal and category files are not changed. If the upgrade cannot be saved, the
accounts still work from memory and it is tried again later (TC-MIG-01 to TC-MIG-03).

**To go back to an older version of Momentum:** close it and replace `users.csv` with the
`before-roles` file, renamed to `users.csv`. Older versions cannot read the new format.
Accounts registered after the upgrade are not in the old file.

**Deleting an account** has three steps, so that an interruption never leaves half an account:
its folder is renamed to `~deleted-<username>`, the account is removed from `users.csv`, and then the
folder is deleted. The next start finishes a deletion if the account is already gone, or puts
the folder back if it is not (TC-MIG-05).

**Backup.** System Settings → Create backup writes one zip with every data file except earlier
backups, temporary files and the set-up code. The zip is read back and each file's checksum is
compared before it gets its final name. To restore, close Momentum and unzip it into the data
folder. There is no restore button.

## 7. What this does not protect

Roles are enforced **inside Momentum**. The data is ordinary files on the computer's disk:

- Anyone who can open the data folder can read every activity record, and can edit `users.csv`,
  for example to make themselves an administrator. Momentum cannot prevent that. Use
  separate operating-system accounts, folder permissions or disk encryption for it.
- Records are not encrypted. Only passwords are protected, by hashing.
- The audit log is an ordinary file as well. It shows what was done *through Momentum*, and
  it can be edited outside it, so it is not proof against tampering.
- A backup contains the password hashes and all records. Keep it as safe as the data folder.
- Sign-in attempts are slowed down by the hashing, but they are not limited in number.
- If the data folder is inside OneDrive, as this project folder is, the files may be uploaded.
  `-Dmomentum.data.dir=<folder>` moves them elsewhere.
- Administration covers this computer only. There is no network access.

## 8. Not included

These could be added later. They do **not** exist in this version:

- a second administrator, or changing the role of an account;
- changing or resetting a password;
- managing goals of other users in the console;
- restoring a backup from inside Momentum;
- encrypted data files.

The `FileHandler` calls are all made by controllers, never by screens, so the storage could be
replaced without changing the views.

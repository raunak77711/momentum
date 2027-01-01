# Sequence diagrams

These follow the real method calls in the code (Mermaid; export with <https://mermaid.live>).

## 1. Create an activity (CRUD: create)

```mermaid
sequenceDiagram
    actor User
    participant Form as ActivityFormDialog
    participant AC as ActivityController
    participant V as Validator
    participant WS as Workspace
    participant FH as FileHandler
    participant NC as NavigationController
    participant Screen as Visible screen

    User->>Form: types the fields, presses "Add activity"
    Form->>AC: createActivity(ActivityForm)
    AC->>V: validateTitle, parseDuration, parseDate, validateActivityDate ...
    alt input is invalid
        V-->>AC: throws ValidationException(field, message)
        AC-->>Form: ValidationException
        Form-->>User: message under the field, red outline
    else input is valid
        AC->>WS: takeNextActivityId(), addActivity(activity)
        Note over WS: ArrayList.add + RecentActivityQueue.add (oldest leaves after 5)
        AC->>FH: saveActivities(workspace)
        alt save fails (IOException)
            AC->>WS: revert (remove the new record)
            AC-->>Form: IOException, shown as a friendly message
        else saved
            AC->>WS: pushUndo(UndoAction.forCreate(...))
            AC->>WS: fireDataChanged()
            WS->>NC: onDataChanged()
            NC->>Screen: refresh()
            Form-->>User: dialog closes, toast: Activity "..." added (with Undo)
        end
    end
```

## 2. Delete, then undo (Stack)

```mermaid
sequenceDiagram
    actor User
    participant AV as ActivityView / ActivityActions
    participant AC as ActivityController
    participant WS as Workspace
    participant FH as FileHandler

    User->>AV: Delete
    AV-->>User: "Delete activity?" confirmation
    User->>AV: Delete (confirm)
    AV->>AC: deleteActivity(id)
    AC->>WS: indexOfActivity(id), removeActivity(id)
    Note over WS: queue rebuilt so it still shows the 5 newest records
    AC->>FH: saveActivities
    AC->>WS: pushUndo(UndoAction.forDelete(snapshot, index, categoryName))
    User->>AV: Undo (button, toast action or Ctrl+Z)
    AV->>AC: undo()
    AC->>WS: popUndo()  (most recent action first: LIFO)
    AC->>WS: insertActivity(index, snapshot)  (same id, same position)
    AC->>FH: saveActivities (and categories, if one had to be re-created)
    AC->>WS: fireDataChanged() then every screen refreshes
```

## 3. Exact search by title (binary search)

```mermaid
sequenceDiagram
    actor User
    participant AV as ActivityView
    participant AC as ActivityController
    participant SU as SortUtil
    participant SE as SearchUtil

    User->>AV: types "morning run" (Exact match, Title)
    Note over AV: 180 ms pause timer, then refresh
    AV->>AC: query(ActivityQuery)
    AC->>AC: filter by category and status (linear pass)
    Note over AC: SearchPipeline.run, also used by the Admin Console
    AC->>SU: mergeSort(filtered, TITLE_ORDER)  (timed as preprocessing)
    AC->>SE: binarySearchAll(sorted, "morning run", TITLE_KEY, TITLE_KEY_ORDER)  (timed as search)
    Note over SE: lowerBound + upperBound give the range of every equal title
    AC->>SU: mergeSort(matches, chosen field and direction)
    AC-->>AV: QueryResult(rows, totals, "Binary search", times)
    AV-->>User: table rows and "Binary search for title: merge sort x ms + search y ms"
```

## 4. Sign in (user)

```mermaid
sequenceDiagram
    actor User
    participant LV as LoginView
    participant SW as SwingWorker (background thread)
    participant AUTH as AuthController
    participant PU as PasswordUtil
    participant NC as NavigationController

    User->>LV: username + password, Sign in
    LV->>SW: execute()
    SW->>AUTH: login(username, password)
    AUTH->>PU: verify(password, salt, hash, iterations)
    Note over PU: PBKDF2-HMAC-SHA256, compared in constant time
    alt wrong details
        AUTH-->>LV: ValidationException "Incorrect username or password."
    else deactivated account, or role ADMIN
        AUTH-->>LV: ValidationException with the reason
    else correct
        AUTH->>AUTH: session.begin(user)
        AUTH-->>SW: User
        SW-->>LV: done() on the Event Dispatch Thread
        LV->>NC: signIn(user)
        NC->>AUTH: openWorkspace(user) (loads the CSV files, seeds samples once)
        NC->>NC: create controllers and screens, show Home
    end
```

## 5. Administrator sign-in

```mermaid
sequenceDiagram
    actor Admin as Administrator
    participant LV as AdminLoginView
    participant AUTH as AuthController
    participant REG as AccountRegistry
    participant S as Session
    participant LOG as AuditLog
    participant NC as NavigationController
    participant AN as AdminNavigationController

    Admin->>LV: username + password, Sign In
    LV->>AUTH: loginAdmin(username, password)  (in a SwingWorker)
    AUTH->>REG: find(username)
    AUTH->>AUTH: checkPassword (PBKDF2, also for an unknown username)
    alt wrong password, unknown username, deactivated, or role is not ADMIN
        AUTH->>LOG: record(Signed in, Denied)
        AUTH-->>LV: ValidationException with the reason, nobody is signed in
    else correct password and role ADMIN
        AUTH->>S: begin(administrator)
        AUTH->>LOG: record(Signed in, Success)
        AUTH-->>LV: User
        LV->>NC: openAdminConsole(administrator)
        NC->>AN: open()
        AN->>AN: AdminData.loadAll(), build the pages, show Overview
    end
```

## 6. An administrator edits a user's record

The two checks are marked (1) and (2).

```mermaid
sequenceDiagram
    actor Admin as Administrator
    participant V as AdminRecordActions / ActivityFormDialog
    participant D as AdminData
    participant C as AdminActivityController
    participant A as AuthorizationService
    participant FH as FileHandler
    participant LOG as AuditLog

    Admin->>V: Edit, change the duration, Save
    V->>D: activitiesOf("sam")
    D-->>V: the controller for sam's records
    V->>C: updateActivity(id, form)  (inherited from ActivityController)
    C->>A: beforeChange(): requireAdmin()  (1)
    alt not an active administrator
        A-->>V: AuthorizationException, nothing changed
    else allowed
        C->>C: validate, change sam's Workspace
        C->>FH: saveActivities(workspace)
        FH->>A: checkUserData("sam")  (2)
        FH->>FH: writeAtomically(data/users/sam/activities.csv)
        C->>C: pushUndo (Stack)
        C->>LOG: afterChange(): record(nora, Record updated, activity:sam/11, Success)
        C->>D: fireDataChanged(), the visible console page recalculates
    end
```

## 7. Setting up the first administrator

```mermaid
sequenceDiagram
    actor P as Person at this computer
    participant V as AdminSetupView
    participant AUTH as AuthController
    participant FH as FileHandler
    participant REG as AccountRegistry

    P->>V: Admin Login, Set up administrator
    V->>AUTH: beginAdminSetup()
    AUTH->>AUTH: refuse if an active administrator exists or users.csv is damaged
    AUTH->>FH: saveSetupCode(random code)
    FH-->>P: data/admin-setup-code.txt, opened outside Momentum
    P->>V: code, name, username, password twice
    V->>AUTH: setUpAdministrator(...)
    alt the code is wrong
        AUTH-->>V: "This is not the code in admin-setup-code.txt..."
    else the code is right
        AUTH->>REG: addAdministrator(account with role ADMIN)
        REG->>FH: saveUsers(...)
        AUTH->>FH: deleteSetupCode()
        AUTH-->>V: signed in, the Admin Console opens
    end
```

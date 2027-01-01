# Class diagrams

The diagrams are written in Mermaid, which GitHub renders directly. To put one in the report,
paste it into <https://mermaid.live> and export it as PNG or SVG. Only the important attributes
and methods are shown. The full list is in [../class-reference.md](../class-reference.md).
The methods of `SortUtil`, `SearchUtil`, `Validator` and `PasswordUtil` are static (utility
classes with private constructors), as are the `UndoAction.for...` factory methods and `Category.normalize`.

## 1. Model: data and the assessed data structures

```mermaid
classDiagram
    direction LR
    class Workspace {
        -User user
        -ArrayList~Activity~ activities
        -ArrayList~Category~ categories
        -HashSet~String~ categoryNames
        -ArrayList~Goal~ goals
        -RecentActivityQueue recentActivities
        -Stack~UndoAction~ undoStack
        -List~DataChangeListener~ listeners
        +addActivity(Activity)
        +insertActivity(int, Activity)
        +removeActivity(int) Activity
        +findActivity(int) Activity
        +isCategoryNameTaken(String) boolean
        +pushUndo(UndoAction)
        +popUndo() UndoAction
        +fireDataChanged()
    }
    class Activity {
        -int id
        -String title
        -String description
        -int categoryId
        -LocalDate date
        -int durationMinutes
        -Priority priority
        -ActivityStatus status
        -int goalId
        -LocalDateTime createdAt
        -boolean sample
        +copy() Activity
        +copyDetailsFrom(Activity)
        +isCompleted() boolean
    }
    class Goal {
        -int id
        -String title
        -LocalDate targetDate
        -LinkedList~Milestone~ milestones
        +addMilestone(Milestone)
        +insertMilestone(int, Milestone)
        +removeMilestone(int) Milestone
        +moveMilestone(int, int)
        +getProgressPercent() int
    }
    class Milestone {
        -int id
        -String title
        -boolean completed
    }
    class Category {
        -int id
        -String name
        +normalize(String) String
    }
    class RecentActivityQueue {
        +int CAPACITY
        -Queue~Activity~ queue
        +add(Activity)
        +remove(Activity) boolean
        +rebuild(List~Activity~)
        +newestFirst() List~Activity~
    }
    class UndoAction {
        -Type type
        -Activity snapshot
        -int index
        -String categoryName
        +forCreate(Activity, String) UndoAction
        +forUpdate(Activity, String) UndoAction
        +forDelete(Activity, int, String) UndoAction
    }
    class User {
        -int id
        -String username
        -String displayName
        -String salt
        -String passwordHash
        -int iterations
        -Role role
        -boolean active
        +withActive(boolean) User
        +isAdmin() boolean
    }
    class Role {
        <<enumeration>>
        USER
        ADMIN
    }
    class Priority {
        <<enumeration>>
        LOW
        MEDIUM
        HIGH
    }
    class ActivityStatus {
        <<enumeration>>
        PLANNED
        IN_PROGRESS
        COMPLETED
    }
    class DataChangeListener {
        <<interface>>
        +onDataChanged()
    }

    Workspace "1" o-- "1" User
    Workspace "1" *-- "*" Activity : ArrayList
    Workspace "1" *-- "*" Category : ArrayList + HashSet of names
    Workspace "1" *-- "*" Goal : ArrayList
    Workspace "1" *-- "1" RecentActivityQueue
    Workspace "1" *-- "*" UndoAction : Stack
    Workspace --> DataChangeListener : notifies
    Goal "1" *-- "*" Milestone : LinkedList (ordered)
    RecentActivityQueue "1" o-- "0..5" Activity : Queue (FIFO)
    UndoAction "1" o-- "1" Activity : snapshot
    User --> Role
    Activity --> Priority
    Activity --> ActivityStatus
    Activity ..> Category : categoryId
    Activity ..> Goal : goalId (optional)
```

## 2. Controllers and utilities

```mermaid
classDiagram
    direction TB
    class NavigationController {
        -MainFrame frame
        -Workspace workspace
        -EnumMap views
        +start()
        +navigate(Page)
        +openGoal(int)
        +logout()
        +setDarkTheme(boolean)
        -signIn(User)
        -buildShell()
    }
    class AuthController {
        +register(String, String, char[], char[]) User
        +login(String, char[]) User
        +loginAdmin(String, char[]) User
        +setUpAdministrator(...) User
        +logout()
        +openWorkspace(User) Workspace
    }
    class ActivityController {
        +createActivity(ActivityForm) Activity
        +updateActivity(int, ActivityForm) Activity
        +deleteActivity(int) Activity
        +changeStatus(int, ActivityStatus) Activity
        +undo() UndoAction
        +query(ActivityQuery) QueryResult
        #beforeChange()
        #afterChange(UndoAction, boolean, boolean)
        -validate(ActivityForm, ...) Activity
        -commit(UndoAction)
    }
    class SearchPipeline {
        +run(List, Function, ActivityQuery, int) QueryResult
    }
    class GoalController {
        +createGoal(String, String, String) Goal
        +updateGoal(int, String, String, String)
        +deleteGoal(int)
        +addMilestone(int, String, int) Milestone
        +moveMilestone(int, int, int) int
        +setMilestoneCompleted(int, int, boolean)
    }
    class CategoryController {
        +addCategory(String) Category
        +renameCategory(int, String)
        +deleteCategory(int)
        +moveActivitiesAndDelete(int, int) int
        +getCategoryUsage() List~CategoryStat~
    }
    class DashboardController {
        +getDashboardStats() DashboardStats
        +getHomeSummary() HomeSummary
    }
    class SettingsController {
        +isDarkTheme() boolean
        +setDarkTheme(boolean)
    }
    class SortUtil {
        +mergeSort(List, Comparator) List
        +sortActivities(List, SortField, boolean) List
        -sortRange(...)
        -merge(...)
    }
    class SearchUtil {
        +binarySearchByTitle(List, String) List
        +binarySearchByDate(List, LocalDate) List
        +lowerBound(...) int
        +upperBound(...) int
        +linearSearch(List, String, PartialField) List
    }
    class Validator {
        +validateTitle(String) String
        +parseDuration(String) int
        +parseDate(String, String, String) LocalDate
        +validateActivityDate(LocalDate, ActivityStatus, LocalDate)
        +validateCategoryName(String) String
    }
    class FileHandler {
        +loadUsers(LoadReport) List~User~
        +loadWorkspace(Workspace, LoadReport)
        +saveActivities(Workspace)
        +saveCategories(Workspace)
        +saveGoals(Workspace)
        +writeAtomically(Path, String)
    }
    class PasswordUtil {
        +generateSalt() String
        +hash(char[], String, int) String
        +verify(char[], String, String, int) boolean
    }

    NavigationController --> AuthController
    NavigationController --> ActivityController
    NavigationController --> GoalController
    NavigationController --> CategoryController
    NavigationController --> DashboardController
    NavigationController --> SettingsController
    AuthController --> FileHandler
    AuthController --> PasswordUtil
    ActivityController --> Validator
    ActivityController --> SearchPipeline
    SearchPipeline --> SortUtil
    SearchPipeline --> SearchUtil
    ActivityController --> FileHandler
    GoalController --> Validator
    GoalController --> FileHandler
    CategoryController --> Validator
    CategoryController --> FileHandler
    DashboardController ..> Workspace : reads
    ActivityController ..> Workspace : changes
```

## 3. Roles and the Admin Console

`AuthorizationService` is asked twice: by the administrator controllers (through
`AdminOperations`) and by `FileHandler` (through `AccessPolicy`). The administrator's record and
category controllers inherit the user's.

```mermaid
classDiagram
    direction TB
    class AuthController {
        +login(String, char[]) User
        +loginAdmin(String, char[]) User
        +logout()
    }
    class Session {
        -User user
        ~begin(User)
        ~end()
        +getUser() User
    }
    class AccountRegistry {
        -ArrayList~User~ users
        -HashSet~String~ namesInUse
        ~addUser(User) User
        ~addAdministrator(User) User
        ~setActive(String, boolean) User
        ~remove(String)
    }
    class AuthorizationService {
        +requireAdmin() User
        +checkUserData(String)
        +checkAdministration()
    }
    class AccessPolicy {
        <<interface>>
        +checkUserData(String)
        +checkAdministration()
    }
    class FileHandler {
        -AccessPolicy accessPolicy
        +setAccessPolicy(AccessPolicy)
    }
    class AuditLog {
        -ArrayList~AuditEntry~ entries
        ~record(String, Action, String, Outcome)
    }
    class AdminOperations {
        ~run(Action, String, Operation)
        ~log(Action, String, boolean)
    }
    class AdminData {
        -Map~String, Workspace~ workspaces
        -Stack~String~ changedOwners
        +loadAll() LoadReport
        +activitiesOf(String) ActivityController
        +categoriesOf(String) CategoryController
        +getAllRecords() List~ActivityRecord~
    }
    class ActivityController {
        #beforeChange()
        #afterChange(UndoAction, boolean, boolean)
    }
    class AdminActivityController {
        #beforeChange()
        #afterChange(UndoAction, boolean, boolean)
    }
    class CategoryController {
        #beforeChange()
        #afterChange(Change, int, boolean)
    }
    class AdminCategoryController {
        #beforeChange()
        #afterChange(Change, int, boolean)
    }
    class UserManagementController {
        +findAccounts(String, AccountSort, boolean) List~AccountSummary~
        +setActive(String, boolean)
        +deleteAccount(String, String)
    }
    class RecordManagementController {
        +query(RecordQuery) QueryResult~ActivityRecord~
    }
    class AdminDashboardController {
        +getStats() AdminStats
    }
    class AuditController {
        +find(String, Action, Outcome) List~AuditEntry~
    }
    class BackupController {
        +createBackup() Path
    }

    AuthController --> Session
    AuthController --> AccountRegistry
    AuthController --> AuditLog
    AuthorizationService ..|> AccessPolicy
    AuthorizationService --> Session
    AuthorizationService --> AccountRegistry
    FileHandler --> AccessPolicy : asks before opening records
    AdminOperations --> AuthorizationService : 1. permission
    AdminOperations --> AuditLog : 3. audit entry
    AdminActivityController --|> ActivityController
    AdminCategoryController --|> CategoryController
    AdminActivityController --> AdminOperations
    AdminCategoryController --> AdminOperations
    AdminData "1" *-- "*" AdminActivityController : one per account
    AdminData "1" *-- "*" AdminCategoryController : one per account
    UserManagementController --> AdminData
    RecordManagementController --> AdminData
    AdminDashboardController --> AdminData
    AdminDashboardController --> UserManagementController
    BackupController --> AdminData
    AuditController --> AuthorizationService
    AuditController --> AuditLog
```

## 4. MVC overview: which view talks to which controller

**User Workspace**

```mermaid
flowchart LR
    subgraph View["View (momentum.view)"]
        LV[LoginView / RegisterView]
        HV[HomeView]
        DV[DashboardView]
        AV[ActivityView + ActivityFormDialog]
        GV[GoalView + GoalFormDialog]
        CV[CategoryView]
        SV[SettingsView]
        AA[ActivityActions]
    end
    subgraph Controller["Controller (momentum.controller)"]
        NC[NavigationController]
        AC[AuthController]
        ACT[ActivityController]
        DC[DashboardController]
        GC[GoalController]
        CC[CategoryController]
        SC[SettingsController]
    end
    subgraph Model["Model (momentum.model)"]
        WS[(Workspace)]
    end
    subgraph Util["Util (momentum.util)"]
        FH[FileHandler]
        ALG[SortUtil / SearchUtil]
        VAL[Validator]
    end
    LV --> AC
    HV --> DC
    HV --> AA
    DV --> DC
    DV --> AA
    AV --> ACT
    AV --> AA
    AA --> ACT
    GV --> GC
    CV --> CC
    SV --> SC
    ACT --> WS
    GC --> WS
    CC --> WS
    DC --> WS
    AC --> FH
    ACT --> FH
    GC --> FH
    CC --> FH
    ACT --> ALG
    ACT --> VAL
    GC --> VAL
    CC --> VAL
    WS -. "DataChangeListener" .-> NC
    NC -. "refresh()" .-> View
```

**Admin Console**

```mermaid
flowchart LR
    subgraph View["View (momentum.view)"]
        LA[AdminLoginView / AdminSetupView]
        OV[AdminOverviewView]
        UV[AdminUsersView]
        RV[AdminRecordsView]
        CA[AdminCategoriesView + CategoryView]
        AU[AdminAuditView]
        SE[AdminSettingsView]
        RA[AdminRecordActions]
    end
    subgraph Controller["Controller (momentum.controller)"]
        AC[AuthController]
        AD[AdminDashboardController]
        UM[UserManagementController]
        RM[RecordManagementController]
        DATA[AdminData]
        AAC[AdminActivityController]
        ACC[AdminCategoryController]
        AUC[AuditController]
        BC[BackupController]
    end
    subgraph Model["Model (momentum.model)"]
        WS[(one Workspace per account)]
    end
    LA --> AC
    OV --> AD
    OV --> RA
    UV --> UM
    RV --> RM
    RV --> RA
    RA --> DATA
    DATA --> AAC
    CA --> DATA
    DATA --> ACC
    AU --> AUC
    SE --> UM
    SE --> RM
    SE --> BC
    AAC --> WS
    ACC --> WS
    AD --> DATA
    UM --> DATA
    RM --> DATA
```

Views never use `FileHandler` or change the `Workspace` directly. Every change goes through a
controller, which validates it, updates the Workspace, saves it and then notifies the
listeners. The navigation controller of the workspace refreshes the visible screen.

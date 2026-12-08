# Morsel — Architecture, Design Patterns & UI Builder Guide

## 1. Overview
**Morsel** is a Java 17 + Swing + FlatLaf desktop food-ordering and delivery platform organized into four clean layers:

```text
morsel/
├── Main.java                 # Initializes ThemeManager, Server facade, and Client EDT loop
├── controller/
│   ├── Client.java           # JFrame host + Stack<ClientState> screen navigation
│   ├── Server.java           # Thin Facade delegating to focused domain services
│   └── states/               # ClientState implementations (Auth, Customer, Merchant, Rider, Admin, Profile)
├── service/
│   ├── StorageService.java   # Generic Jackson JSON file reader/writer
│   ├── IdGenerator.java      # Persistent sequential IDs (uuid, oid, mid)
│   ├── AuthService.java      # Registration, SHA-256 auth, password/username updates, admin seeding
│   ├── CatalogService.java   # Menu CRUD, multi-field search, and menu image storage
│   └── OrderService.java     # Order lifecycle transitions & active rider dispatch
├── model/
│   ├── ClientContext.java    # Active logged-in Actor context
│   ├── actors/               # Actor hierarchy (Admin, Customer, Merchant, Rider)
│   ├── data/                 # MenuItem, Order (+ LineItem + transition validation), OrderEntry, UserEntry
│   └── exceptions/           # Domain-specific runtime exceptions
└── view/
    ├── UiBuilder.java        # Fluent Swing UI Builder (Forms, Tables, SegmentedTabs, Toolbars, TableCards)
    ├── UiComponents.java     # Shared cards, KPI strips, 8/4 overview splits, pill renderers, alert/confirm helpers
    ├── UiIcons.java          # Vector 2D icons (Dashboard, Profile, Logout, Moon/Sun, Refresh, Search)
    ├── MenuItemDialog.java   # Shared Add/Edit MenuItem modal with live thumbnail preview & validation
    ├── ThemeManager.java     # Blush-Rose Light / Espresso Dark FlatLaf setup, Preferences persistence, updateUI()
    ├── ImageUtils.java       # Thumbnail copying, scaling, caching, and fallback placeholder icon
    ├── BaseDashboardPanel.java
    └── *Panel.java           # Role dashboards, AuthPanel, ProfilePanel
```

---

## 2. Design Patterns Used

| Pattern | Category | Where It Lives | Purpose |
| :--- | :--- | :--- | :--- |
| **Facade** | Structural | `Server` | Provides a single clean API for controllers while delegating to `AuthService`, `CatalogService`, `OrderService`, and `IdGenerator`. |
| **Builder** | Creational | `UiBuilder` (`FormBuilder`, `TableBuilder`) | Eliminates repetitive `GridBagConstraints`, `DefaultTableModel`, `TableRowSorter`, and `JScrollPane` Swing boilerplate across panels. |
| **Template Method** | Behavioral | `BaseDashboardPanel` | Defines the shared sidebar rail/header frame and delegates `createMainContent()`, `getDashboardTitle()`, `onDashboard()`, and `onThemeChanged()` to each role dashboard. |
| **State** | Behavioral | `Client` + `ClientState` | Manages navigation history via `Stack<ClientState>` with `onEntry()`, `onExit()`, `onSuspend()`, and `onResume()` lifecycle hooks. |
| **Simple Factory** | Creational | `ClientAuthState.handleLogin()` | Instantiates the matching `Actor` subclass (`Admin`, `Customer`, `Merchant`, `Rider`) from `UserEntry.role`. |
| **Generic Wrapper** | Structural | `StorageService<T>` | Type-safe Jackson JSON persistence using `TypeReference<T>` and a `Supplier<T>` default-value factory. |

---

## 3. Domain Services (Splitting `Server`)

`Server` (`src/main/java/morsel/controller/Server.java`) delegates all persistence and domain rules to four focused services under `morsel.service`:

- **`IdGenerator`**: Owns `sharedState.json` and exposes `nextUserId()`, `nextOrderId()`, and `nextMenuItemId()`.
- **`AuthService`**: Owns `userStore.json` (persisted as a non-redundant JSON array `List<UserEntry>`, automatically migrating legacy map-keyed `userStore.json` files), SHA-256 password hashing, default `admin`/`admin123` seeding, credential validation, and username/password updates.
- **`CatalogService`**: Owns `catalogStore.json` and `src/main/resources/menu-images/`, handling menu CRUD by `itemId`, multi-field search (`name`, `description`, `category`), and image validation/storage.
- **`OrderService`**: Owns `orderStore.json` and `activeRiderStore.json`, enforcing `Order.isValidTransition(...)` forward lifecycle guards and managing rider online/offline dispatch.

---

## 4. Using `UiBuilder` (Fluent Swing UI Builder)

`UiBuilder` (`src/main/java/morsel/view/UiBuilder.java`) provides a declarative Java builder API that works with plain Maven (`mvn clean test`) without requiring IntelliJ `.form` bytecode instrumentation.

### Building a Form
```java
JPanel form = UiBuilder.form()
        .padding(30, 35, 30, 35)
        .title("Login to Morsel", 24)
        .row("Username:", usernameField)
        .row("Password:", passwordField)
        .centerRow(loginButton)
        .build();
```

### Building a Read-Only / Sortable Table & Card
```java
UiBuilder.TableBundle ordersBundle = UiBuilder.table("Order ID", "Customer", "Status", "Total")
        .statusColumn(2)          // Renders compact rounded pill badges inside clean table rows
        .sortable()               // Attaches TableRowSorter<DefaultTableModel>
        .build();

JPanel tableCard = UiBuilder.tableCard(ordersBundle, ordersCountLabel, null);
```
`TableBuilder` automatically styles uppercase table headers (`38px` height), horizontal hairline dividers (`40px+` row height), and padded text cells (`UiComponents.createPaddedTextRenderer()`). For tables with thumbnails:
```java
UiBuilder.TableBundle menuBundle = UiBuilder.table("Image", "Name", "Description", "Price", "Category")
        .columnClass(0, ImageIcon.class)
        .columnWidth(0, 70, 84)
        .rowHeight(60)
        .build();
```

### Segmented Pill Tabs, Toolbars & Sections
```java
UiBuilder.SegmentedTabs tabs = UiBuilder.segmentedTabs();
JPanel toolbar = UiBuilder.toolbarCard(leftControls, rightActions);

tabs.addTab("Orders", UiBuilder.tabSection(
        "All Platform Orders",
        kpiStrip,
        toolbar,
        tableCard,
        null
));
```

---

## 5. Shared Dialogs, Icons & Theme System

- **Alerts & Confirmations (`UiComponents`)**:
  - `UiComponents.showError(parent, msg)`, `showWarning(...)`, `showInfo(...)`, `confirm(...)`
  - `UiComponents.stylePrimaryButton(button)` (Stitch peach-terracotta `#E49B74` + `#3B1B08` text) and `styleSecondaryButton(button)`
  - `UiComponents.createKpiStrip(...)`, `createOverviewSplit(...)`, `createStatusRow(...)`, `createFeedItem(...)` for Stitch KPI strips and 8/4 overview layouts
  - `UiComponents.createStatusPill()` and `styleStatusPill(...)` for anti-aliased status pills (e.g., Rider Online/Offline)
- **Vector Icons (`UiIcons`)**:
  - `UiIcons.of(UiIcons.Kind.DASHBOARD | PROFILE | LOGOUT | MOON | SUN | REFRESH | SEARCH)` renders crisp `Graphics2D` icons matching the current component foreground.
- **Shared Menu Item Modal (`MenuItemDialog`)**:
  - `MenuItemDialog.show(parent, null)` opens **Add Menu Item**; `MenuItemDialog.show(parent, existingItem)` opens **Edit Menu Item** pre-populated with a live `48x48` thumbnail preview and finite `price > 0` validation.
- **Theming (`ThemeManager` + `docs/palette.md`)**:
  - `ThemeManager.initializeTheme()` registers `src/main/resources/themes/` (`FlatLightLaf.properties` & `FlatDarkLaf.properties`, including `arc = 12` rounded inputs) and restores the user's persisted Light/Dark preference via `java.util.prefs.Preferences`.
  - `ThemeManager.createThemeToggleButton(parent, afterToggle)` keeps toggle buttons synced across `AuthPanel`, `ProfilePanel`, and all dashboards using `FlatLaf.isLafDark()`, `UiIcons`, and `FlatLaf.updateUI()`.

---

## 6. Build & Verification

```powershell
# Compile and run all JUnit 5 tests
mvn clean test

# Launch the desktop application
mvn exec:java -Dexec.mainClass="morsel.Main"
```

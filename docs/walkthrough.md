# Morsel — Codebase Walkthrough

A category-by-category guide to every source, resource, test, and documentation file in **Morsel**, with a high-level breakdown of each file's code sections.

---

## 1. Entry Point & Build Configuration

### `pom.xml`
- **Role**: Maven build configuration targeting Java 17 (`UTF-8`).
- **Sections**:
  - **Project Coordinates & Properties**: `com.deliveryapp:delivery-system:1.0-SNAPSHOT`, `maven.compiler.source/target = 17`.
  - **Dependencies**: `com.formdev:flatlaf:3.4.1` (Look and Feel), `com.fasterxml.jackson.core:jackson-databind:2.17.0` (JSON persistence), `org.junit.jupiter:junit-jupiter:5.10.2` (test scope).
  - **Build Plugins**: `maven-surefire-plugin:3.2.5` for JUnit 5 execution.

### `src/main/java/morsel/Main.java`
- **Role**: Application bootstrap entry point.
- **Sections**:
  - **`main(String[] args)`**: Calls `ThemeManager.initializeTheme()` before Swing UI creation, instantiates `Server` and `Client`, and schedules `server.run()` and `client::run` on the Swing Event Dispatch Thread (`SwingUtilities.invokeLater`).

---

## 2. Controllers & State Stack Navigation

### `src/main/java/morsel/controller/Client.java`
- **Role**: Main Swing `JFrame` host and navigation state-stack manager (`1280x720`, centered, wired with `/icons/icon-192.png`).
- **Sections**:
  - **`State` Enum**: `AUTHENTICATION`, `CUSTOMER_HOME`, `MERCHANT_DASHBOARD`, `ADMIN_DASHBOARD`, `RIDER_DASHBOARD`, `PROFILE`.
  - **Frame & Context Setup**: Constructor builds `JFrame("Morsel")`, `ClientContext`, and `Stack<ClientState>`.
  - **Stack Transitions (`transitionTo`, `backtrack`)**: `transitionTo(cs)` suspends the top state (`onSuspend`), pushes the new state, invokes `onEntry()`, and swaps `mainFrame.setContentPane(...)`; `backtrack(n)` (or `-1` to unwind to auth) pops states with `onExit()`, clears `ClientContext` when back at auth, and calls `onResume()` on the newly exposed state.
  - **`run()`**: Pushes initial `ClientAuthState` and shows `mainFrame`.

### `src/main/java/morsel/controller/Server.java`
- **Role**: Thin **Facade** exposing backend operations to all `ClientState` controllers and `ServerTest`.
- **Sections**:
  - **Initialization (`run`)**: Ensures `dataDir` exists and constructs `IdGenerator`, `AuthService`, `CatalogService`, and `OrderService`.
  - **Auth & User Delegation**: `registerCredentials`, `validateCredentials`, `deleteCredentials`, `updatePassword`, `updateUsername`, `getAllUsers`.
  - **Catalog & Image Delegation**: `saveMenuItemImage`, `getMenuImageBytes`, `getCatalog`, `searchCatalog`, `addMenuItem`, `updateMenuItemById`, `removeMenuItemById`, `getMerchantMenu`, `getAllMenuItems`.
  - **Order & Rider Delegation**: `createOrder`, `updateOrderStatus`, `getManagedOrders`, `getOrderStatus`, `getAllOrders`, `registerActiveRider`, `unregisterActiveRider`, `updateRiderAvailability`, `getActiveRiders`, `assignActiveRider`, `getAvailableDeliveriesForRider`, `acceptDelivery`, `rejectDelivery`.

### `src/main/java/morsel/controller/states/ClientState.java`
- **Role**: Abstract base class for every screen state on `Client`'s stack.
- **Sections**:
  - **State Metadata**: Holds `linkedState`, `client`, and `enabled` flag.
  - **Abstract Contract**: `getView()`, `onEntry()`, `onExit()`, `onSuspend()`, `onResume()`.

### `src/main/java/morsel/controller/states/ClientAuthState.java`
- **Role**: Controls login, registration, and role-based dashboard routing.
- **Sections**:
  - **Constructor & Wiring**: Creates `AuthPanel` and binds login, register, and card-switch buttons.
  - **`handleLogin()`**: Validates inputs, authenticates via `client.server.validateCredentials(...)`, acts as a Simple Factory instantiating `Admin`/`Customer`/`Merchant`/`Rider`, populates `ClientContext`, and navigates.
  - **`handleRegister()`**: Validates non-empty fields, password confirmation, and role enum, then calls `registerCredentials(...)`.
  - **Lifecycle (`onEntry`, `onResume`)**: Resets form fields and syncs `AuthPanel`'s theme toggle button.

### `src/main/java/morsel/controller/states/ClientCustomerHomeState.java`
- **Role**: Customer controller managing menu search/category filtering, cart state, checkout, and order actions.
- **Sections**:
  - **Internal `CartEntry` & State**: Tracks `currentOrders`, in-memory `cart`, and category sync guard.
  - **Listener Setup**: Binds refresh, `Enter`/button search, clear, category dropdown, cart `+`/`-`/remove/clear/checkout, and order details/cancel/confirm-received actions.
  - **Cart & Multi-Merchant Checkout (`checkout`)**: Groups cart entries by `merchantId` via `LinkedHashMap<Long, Order>` and creates one `OrderEntry` per merchant.
  - **Order Lifecycle Actions**: Confirmation-guarded cancellation (`cancelSelectedOrder`) and `DELIVERED -> RECEIVED` confirmation.
  - **Refresh & Lifecycle**: Updates `CustomerDashboardPanel` with resolved merchant names and refreshes sidebar username on `onResume()`.

### `src/main/java/morsel/controller/states/ClientMerchantDashboardState.java`
- **Role**: Merchant controller for incoming orders, menu item CRUD, image uploads, and analytics KPIs.
- **Sections**:
  - **Listener Setup**: Wires order status buttons, order details, refresh, and menu Add/Edit/Remove actions.
  - **Order Status Management (`updateSelectedOrderStatus`)**: Guards transitions via `Order.isValidTransition`, confirms cancellations, and triggers `assignActiveRider` when moving to `DRIVER_ASSIGNMENT`.
  - **Shared Menu Dialog Flow (`openMenuItemDialog`, `saveSelectedImage`)**: Uses `MenuItemDialog.show(...)` for both create and edit, persisting chosen images via `Server.saveMenuItemImage`.
  - **Analytics & Refresh**: Computes active, completed, cancelled, and revenue KPIs and updates `MerchantDashboardPanel`.

### `src/main/java/morsel/controller/states/ClientRiderDashboardState.java`
- **Role**: Rider controller for availability sync, accepting/rejecting dispatch offers, and completing deliveries.
- **Sections**:
  - **Listener Setup**: Wires refresh, details dialogs, accept, reject, and mark-delivered buttons.
  - **Dispatch Actions**: Guards `acceptSelectedDelivery` against offline riders; handles `acceptDelivery`, `rejectDelivery`, and `DELIVERY -> DELIVERED`.
  - **Refresh & Lifecycle**: Partitions `getManagedOrders` into `currentDeliveries` (`DELIVERY`) and `deliveryHistory` (`DELIVERED`/`RECEIVED`/`CANCELLED`), syncing availability and sidebar username on `onEntry`/`onResume`.

### `src/main/java/morsel/controller/states/ClientAdminDashboardState.java`
- **Role**: Admin controller coordinating user/order refreshes, order detail inspection, and the live active-rider polling timer.
- **Sections**:
  - **Listener Setup**: Wires manual refresh buttons (with feedback) and `viewSelectedOrderDetails`.
  - **Lifecycle (`onEntry`, `onExit`, `onSuspend`, `onResume`)**: Quietly refreshes data on entry/resume, refreshes sidebar username, and starts/stops `AdminDashboardPanel`'s 3-second rider refresh timer.

### `src/main/java/morsel/controller/states/ClientProfileState.java`
- **Role**: Profile controller for username renaming, password changes, and role-specific activity stats.
- **Sections**:
  - **Username & Password Flows**: `showEditProfileDialog()` updates `Server` and `actor.setUsername(...)`; `showChangePasswordDialog()` builds a 3-field modal via `UiBuilder.form()` and calls `Server.updatePassword(...)`.
  - **Stats Loader (`refreshStats`)**: Loads order count (Customer), menu item count (Merchant), or completed deliveries (Rider).

---

## 3. Domain Services & JSON Persistence

### `src/main/java/morsel/service/StorageService.java`
- **Role**: Generic Jackson JSON persistence wrapper (`StorageService<T>`).
- **Sections**:
  - **Constructor**: Creates parent directories/file if missing, initializes Jackson `ObjectReader` / pretty `ObjectWriter`, and writes `defaultValue.get()` if empty.
  - **I/O Methods**: `writeTo(T value)` and `readFrom()`.

### `src/main/java/morsel/service/IdGenerator.java`
- **Role**: Persistent sequential ID generator backed by `sharedState.json`.
- **Sections**:
  - **`SharedState` DTO**: Holds `uuid`, `oid`, `mid` counters.
  - **ID Methods**: `nextUserId()`, `nextOrderId()`, `nextMenuItemId()` (each reads, increments, and flushes).

### `src/main/java/morsel/service/AuthService.java`
- **Role**: User credential store, SHA-256 hashing, and account management backed by `userStore.json`.
- **Sections**:
  - **Migration & Seeding**: `migrateLegacyMapStoreIfNeeded` converts older `HashMap<String, UserEntry>` files into a non-redundant JSON array `List<UserEntry>`; `seedDefaultAdminIfEmpty` ensures `admin`/`admin123` exists on fresh installs.
  - **Auth Operations**: `registerCredentials`, `validateCredentials`, `deleteCredentials`, `updatePassword`, `updateUsername`, `getAllUsers`.
  - **Helpers**: `findByUsername` and Base64-encoded SHA-256 `hash`.

### `src/main/java/morsel/service/CatalogService.java`
- **Role**: Menu catalog CRUD, multi-field search, and food image file storage (`catalogStore.json` + `src/main/resources/menu-images/`).
- **Sections**:
  - **Image Storage (`saveMenuItemImage`, `getMenuImageBytes`)**: Validates size (<= 8 MB), extension (`jpg`/`jpeg`/`png`/`gif`), `ImageIO` readability, and path traversal safety.
  - **Catalog Queries & Mutations**: `getCatalog`, `searchCatalog` (matches `name`, `description`, `category`), `addMenuItem`, `updateMenuItemById`, `removeMenuItemById`, `getMerchantMenu`.

### `src/main/java/morsel/service/OrderService.java`
- **Role**: Order storage (`orderStore.json`) and active rider registry (`activeRiderStore.json`).
- **Sections**:
  - **Order Operations**: `createOrder`, `updateOrderStatus` (enforces ownership, `CANCELLED` check, and `Order.isValidTransition`), `getManagedOrders`, `getOrderStatus`, `getAllOrders`.
  - **Rider Dispatch Operations**: `registerActiveRider`, `unregisterActiveRider`, `updateRiderAvailability`, `getActiveRiders`, `assignActiveRider`, `getAvailableDeliveriesForRider`, `acceptDelivery`, `rejectDelivery`.

---

## 4. Domain Models, Actors & Exceptions

### `src/main/java/morsel/model/ClientContext.java`
- **Role**: Session holder storing the active `Actor` and `clear()` for logout.

### `src/main/java/morsel/model/actors/`
- **`Actor.java`**: Base user model defining `Role` enum (`ADMIN`, `CUSTOMER`, `MERCHANT`, `RIDER`), `uuid`, `role`, and `username`.
- **`Admin.java`**, **`Customer.java`**, **`Merchant.java`**: Role-specific `Actor` subclasses binding their `Actor.Role` in constructor.
- **`Rider.java`**: `Actor` subclass with `@JsonCreator` / `@JsonProperty("uuid")` for `activeRiderStore.json` deserialization.

### `src/main/java/morsel/model/data/`
- **`UserEntry.java`**: Serializable credential record (`username`, `hashedPassword`, `role`, `uuid`).
- **`MenuItem.java`**: Catalog item POJO (`itemId`, `name`, `description`, `price`, `merchantId`, `category`, nullable `imagePath`).
- **`Order.java`**: Order aggregate containing `Status` enum (`SENT`, `PREPARING`, `DRIVER_ASSIGNMENT`, `DELIVERY`, `DELIVERED`, `RECEIVED`, `CANCELLED`), nested `LineItem` (`itemId`, `name`, `unitPrice`, `quantity`, `subtotal()`), `createdAtEpochMs`, `addItem`, `recalculateTotal`, and `isValidTransition(from, to)`.
- **`OrderEntry.java`**: Order wrapper linking `order`, `orderId`, `customerId`, `merchantId`, `riderId` (default `-1`), `lastStateUpdateId`, and `status` (`SENT`).

### `src/main/java/morsel/model/exceptions/`
- Runtime exceptions thrown by `AuthService` and `OrderService` / `ClientCustomerHomeState`:
  - `EmptyCartException.java`
  - `InvalidCredentialsException.java`
  - `NoSuchOrderException.java`
  - `NoSuchUserException.java`
  - `OrderAlreadyCancelledException.java`
  - `UnlikeValidationPasswordException.java`
  - `UserAlreadyExistsException.java`

---

## 5. UI Framework, Builders & Theme Infrastructure

### `src/main/java/morsel/view/ThemeManager.java`
- **Role**: Manages FlatLaf custom defaults, Light/Dark preference persistence (`Preferences`), and live `FlatLaf.updateUI()` switching.
- **Sections**:
  - **Setup & Persistence**: `initializeTheme()`, `applyTheme(dark, refreshWindows)`, `toggleTheme(parent)`, `isDarkMode()`.
  - **Toggle Button Factory**: `createThemeToggleButton` and `syncToggleButtonLabel` (keeps Light/Dark labels and `UiIcons` synchronized across all open windows).

### `src/main/java/morsel/view/UiBuilder.java`
- **Role**: Fluent Swing **Builder** framework producing Stitch-aligned layouts without `.form` files.
- **Sections**:
  - **Layout Helpers**: `actionBar`, `toolbarCard`, `tableCard` (rounded card + row-count footer), `tabSection` (title + optional KPI strip + toolbar + body + south).
  - **`SegmentedTabs`**: Custom `JPanel` + `CardLayout` pill tab switcher replacing `JTabbedPane`.
  - **`FormBuilder`**: Fluent `GridBagLayout` builder (`padding`, `title`, `row`, `fullRow`, `centerRow`, `build`).
  - **`TableBuilder` & `TableBundle`**: Configures read-only `DefaultTableModel`, uppercase padded headers, horizontal hairlines, column types/widths, `PillCellRenderer` status columns, and optional `TableRowSorter`.

### `src/main/java/morsel/view/UiComponents.java`
- **Role**: Shared Stitch UI factories, renderers, and dialog helpers.
- **Sections**:
  - **Alert & Confirm Helpers**: `showError`, `showWarning`, `showInfo`, `confirm`.
  - **Buttons & Cards**: `stylePrimaryButton`, `styleSecondaryButton`, `createCardPanel`, `createKpiCard`, `createKpiStrip`, `createOverviewSplit`, `createStatusRow`, `createFeedItem`.
  - **Pills & Table Renderers**: `createStatusPill` / `StatusPillLabel` (anti-aliased pill), `createStatusBadgeRenderer()` / `PillCellRenderer` (compact pill inside clean table cells), `createPaddedTextRenderer()`, `resolveStatusColors`.
  - **Order Inspection**: `buildUserDisplayMap`, `formatUserReference`, `showOrderDetailsDialog`.

### `src/main/java/morsel/view/UiIcons.java`
- **Role**: Lightweight `Graphics2D` vector `Icon` provider (`Kind`: `DASHBOARD`, `PROFILE`, `LOGOUT`, `MOON`, `SUN`, `REFRESH`, `SEARCH`) that automatically inherits component foreground color.

### `src/main/java/morsel/view/ImageUtils.java`
- **Role**: Thumbnail loading, scaling, caching, and fallback placeholder rendering.
- **Sections**:
  - **Disk Copy**: `copyToRuntimeImages`, `copyToDirectory`.
  - **Cache & Resolution**: `loadThumbnail` checks `ConcurrentHashMap`, resolves direct paths, `src/main/resources/`, `runtimeData/images/`, or classpath URLs, scales smoothly, or returns `getPlaceholderIcon`.

### `src/main/java/morsel/view/MenuItemDialog.java`
- **Role**: Unified Add/Edit `MenuItem` modal returning `Optional<MenuItemDialog.Result>`.
- **Sections**:
  - **`show(Component parent, MenuItem existing)`**: Builds a `UiBuilder.form()` with live `48x48` thumbnail preview, `JFileChooser` image picker, and non-empty name + finite `price > 0` validation.

### `src/main/java/morsel/view/BaseDashboardPanel.java`
- **Role**: Abstract **Template Method** shell shared by all 4 role dashboards.
- **Sections**:
  - **Left Sidebar Rail (`createNavigationPanel`)**: `198px` rail with Morsel logo, welcome/role block, active/secondary nav buttons (`Dashboard`, `Profile`, `Logout`) with `UiIcons`, and bottom `ThemeManager` toggle.
  - **Main Workspace (`createContentPanel`)**: `26pt` title header + abstract `createMainContent()` body.
  - **Lifecycle Hooks**: `refreshUserDisplay()`, `onThemeChanged()`, `getDashboardTitle()`, `onDashboard()`.

---

## 6. Screens & Role Dashboards

### `src/main/java/morsel/view/AuthPanel.java`
- **Role**: Login and registration screen using `CardLayout` inside a centered rounded card with top-right theme toggle, `FlatClientProperties.PLACEHOLDER_TEXT`, password reveal buttons, and `Enter`-key submission.

### `src/main/java/morsel/view/ProfilePanel.java`
- **Role**: Account settings and role-specific stats view.
- **Sections**:
  - **Header**: Icon + title, `Back to Dashboard`, `ThemeManager` toggle, and red `Logout` button.
  - **Content Cards**: `Account Information` card (username, disabled role selector, UUID), conditional `Activity & Statistics` card (Customer orders, Merchant restaurant/menu count, Rider completed deliveries), and `Edit Profile` / `Change Password` actions.

### `src/main/java/morsel/view/CustomerDashboardPanel.java`
- **Role**: Customer workspace using `UiBuilder.SegmentedTabs`.
- **Sections**:
  - **Orders Tab**: 3-card KPI strip + toolbar (`View Details`, `Cancel Order`, `Confirm Received`) + status-badged orders table card with row count footer.
  - **Menu Tab**: Search/category toolbar card + thumbnail & merchant menu table card with quantity spinner and `Add to Cart` footer bar.
  - **Cart Tab**: Line-item table card + live `Cart (N)` tab badge + `-`/`+`/remove/clear/checkout toolbar.

### `src/main/java/morsel/view/MerchantDashboardPanel.java`
- **Role**: Merchant workspace using `UiBuilder.SegmentedTabs`.
- **Sections**:
  - **Orders Tab**: 3-card KPI strip + order action/refresh toolbar + status-badged orders table card.
  - **Menu Management Tab**: Add/Edit/Remove toolbar + thumbnail menu table card.
  - **Analytics Tab**: 4-card KPI strip + Stitch 8/4 split (`Order Pipeline Summary` rows + `Recent Orders` feed).

### `src/main/java/morsel/view/RiderDashboardPanel.java`
- **Role**: Rider workspace with top availability status bar (`StatusPillLabel` + `Go Online`/`Go Offline` + `Refresh`) and 3 `SegmentedTabs` (`Available Deliveries`, `Current Deliveries`, `Delivery History`).

### `src/main/java/morsel/view/AdminDashboardPanel.java`
- **Role**: Admin workspace using `UiBuilder.SegmentedTabs`.
- **Sections**:
  - **Users Tab**: Live search + role filter toolbar card + sortable `JTable` with role pill badges and `"Showing X of Y users"` footer.
  - **Orders Tab**: 3-card KPI strip + status filter toolbar card + sortable `JTable` with status pill badges and `"Showing X of Y orders"` footer.
  - **System Tab**: 4-card KPI strip + Stitch 8/4 split (`Platform Health & Operations` status rows + `Recent Order Activity` feed) + 3-second active-rider `Timer`.

---

## 7. Resources, Tests & Documentation

### Theme & Image Resources (`src/main/resources/`)
- **`themes/FlatLightLaf.properties`**: Blush-rose light palette (`#FCF1EE` canvas, `#F9EAE6` sidebar, `#FEF1EC` toolbars, `#E49B74` primary CTA, `arc = 12` inputs).
- **`themes/FlatDarkLaf.properties`**: Espresso dark palette (`#18120F` canvas, `#201A17` sidebar/toolbar, `#1E1815` cards, `#E49B74` primary CTA, `arc = 12` inputs).
- **`icons/icon-192.png`**, **`icons/icon-512.png`**: App icon and branding mark.
- **`menu-images/`**: Uploaded food thumbnails referenced by `MenuItem.imagePath`.

### Tests (`src/test/java/morsel/ServerTest.java`)
- **Role**: JUnit 5 suite (`@TempDir` isolated storage) with 8 tests covering:
  - Default admin seeding, auth lifecycle, username/password updates
  - Merchant menu CRUD isolation by `itemId`
  - End-to-end order and rider delivery lifecycle
  - `MenuItem.imagePath` persistence and `ImageUtils` thumbnail scaling + fallback placeholder
  - Multi-field `searchCatalog` (`name`, `description`, `category`)
  - Invalid backward `Order.Status` transition rejection
  - Light & Dark `ThemeManager` custom defaults loading
  - Non-redundant `userStore.json` array serialization and legacy map-format auto-migration

### Documentation (`docs/`)
- **`docs/palette.md`**: Brand identity, color token tables, corner radii, and semantic status tokens.
- **`docs/guide.md`**: Architecture overview, design patterns, `UiBuilder` usage, and build commands.
- **`docs/walkthrough.md`**: This file-by-file and section-by-section codebase reference.
- **`docs/layout.md`**: High-level package/directory tree outline.
- **`docs/TODO.md`**: Historical implementation checklist (all core items completed).

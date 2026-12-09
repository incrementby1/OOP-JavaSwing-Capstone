# Morsel Full-Branch QA & Bug Fix Audit

**Project**: `com.deliveryapp:delivery-system:1.0-SNAPSHOT` (`d:\vibecoded\oop`)  
**Java Target / Build**: Java 17 (UTF-8), Maven 3.10.0, Surefire 3.2.5, JUnit Jupiter 5.10.2  
**Audit Scope**: Full-branch review across all four roles (`Customer`, `Merchant`, `Rider`, `Admin`), authentication and profile flows, Swing views and modal dialogs, state controllers, domain services (`InputValidator`, `AuthService`, `CatalogService`, `OrderService`, `StorageService`), domain models (`Order`, `Order.LineItem`, `MenuItem`), and JSON persistence compatibility (`runtimeData/`).

---

## 1. Executive Summary

All **6 reported bugs (`BUG-R1-1` through `BUG-R4-1`)** and **9 additional QA findings (`BUG-QA-1` through `BUG-QA-9`)** discovered during full-branch auditing have been resolved, verified against the existing regression suite (`ServerTest`, `ThemeUiTest`), and covered by new automated domain and Swing UI integration tests (`ValidationAndCatalogTest`, `UiFlowsAndSyncTest`).

- **Pre-edit baseline**: `16/16` passing (`ServerTest` 12, `ThemeUiTest` 4)
- **Final suite**: `27/27` passing (`ServerTest` 12, `ThemeUiTest` 4, `ValidationAndCatalogTest` 6, `UiFlowsAndSyncTest` 5), `0` failures, `0` errors, `0` skipped
- **Persistence compatibility**: Existing `runtimeData/` JSON schemas preserved; all automated tests run against isolated `@TempDir` directories.

---

## 2. Reported Requirements & Bugs (`R1`–`R4`)

### `BUG-R1-1` — Customer Orders View Does Not Auto-Synchronize on Status Changes
- **Locations**:
  - `src/main/java/morsel/controller/states/ClientCustomerHomeState.java` (`onEntry`, `onResume`, `onSuspend`, `onExit`, `startOrderPolling`, `stopOrderPolling`, `refreshOrders`, `pollOrdersNow`, `isOrderPollingRunning`)
  - `src/main/java/morsel/view/CustomerDashboardPanel.java` (`ordersToolbar`)
- **Root Cause**: `ClientCustomerHomeState` only called `refreshOrders(false)` on entry, resume, after customer-initiated checkout/cancel/confirm actions, and from the Menu tab's manual `Refresh` button. While logged in on the `Orders` tab, merchant cancellations (`CANCELLED`) and rider delivery updates (`DELIVERED`) were never reflected automatically.
- **Fix Applied**:
  - Added a `2000 ms` Swing EDT `javax.swing.Timer` (`ORDERS_POLL_INTERVAL_MS = 2000`) in `ClientCustomerHomeState`, started in `onEntry()` / `onResume()` and stopped in `onSuspend()` / `onExit()`.
  - Guarded timer ticks by `if (!enabled || client.getContext().actor == null) return;` and routed background polls through `refreshOrders(false, true)` so transient I/O errors log to `System.err` instead of popping modal error dialogs.
  - Preserved `CustomerDashboardPanel`'s Stitch-aligned `ordersToolbar` without adding redundant Refresh buttons.
- **Verification**: `UiFlowsAndSyncTest.customerOrdersAutoSyncOnMerchantCancelAndRiderDeliveryWithoutManualRefresh` verifies timer lifecycle (`onEntry`/`onSuspend`/`onResume`/`onExit`), `pollOrdersNow()` on merchant `CANCELLED`, and live `2000 ms` EDT timer auto-update on rider `DELIVERED`.

### `BUG-R2-1` — Unbounded Merchant Prices & IEEE-754 Floating-Point Precision Loss
- **Locations**:
  - `src/main/java/morsel/service/InputValidator.java` (`parseAndValidatePrice`, `validatePrice`)
  - `src/main/java/morsel/service/CatalogService.java` (`validateMenuItem`)
  - `src/main/java/morsel/view/MenuItemDialog.java` (`show`)
  - `src/main/java/morsel/model/data/Order.java` (`LineItem.subtotalDecimal`, `LineItem.subtotal`, `recalculateTotalDecimal`, `recalculateTotal`)
  - `src/main/java/morsel/controller/states/ClientCustomerHomeState.java` (`updateCartView`)
  - `src/main/java/morsel/view/UiComponents.java` (`formatCurrency`)
- **Root Cause**: `MenuItemDialog` previously parsed prices with `Double.parseDouble` and only checked `Double.isFinite(price) && price > 0`, accepting `10d`, `10f`, `1e5`, `10.999`, and 20+ digit integers (e.g., `11111111111111111111`), which corrupted low-order digits in `double` (`11111111111111110000.00`). Meanwhile `Order.recalculateTotal()` and `updateCartView()` summed `double` values directly (`1.111e19 + 99.0 == 1.111e19`, dropping `$99.00`).
- **Fix Applied**:
  - Created `InputValidator` enforcing strict ASCII decimal syntax (`^(?:[0-9]+(?:\.[0-9]{1,2})?|\.[0-9]{1,2})$`), bounds `[$0.01, $999,999.99]`, and scale `<= 2` in both `parseAndValidatePrice(String)` and `validatePrice(double)` (called by `CatalogService.validateMenuItem`).
  - Added `Order.LineItem.subtotalDecimal()` and `Order.recalculateTotalDecimal()` using `BigDecimal` (`RoundingMode.HALF_UP`, scale 2), and updated `ClientCustomerHomeState.updateCartView()` and `UiComponents.formatCurrency(BigDecimal)` / `formatCurrency(double)` to compute and render exact decimal totals.
- **Verification**: `ValidationAndCatalogTest.parseAndValidatePriceRejectsInvalidInputsAndAcceptsValidBounds`, `validateDoublePriceAndServerMenuCrudEnforceBoundsAndPrecision`, and `orderMathUsesExactBigDecimalWithoutDroppedCentsOrOverflow` (verifying `$999999.99 * 99 + $0.01 = $98999999.02` and `$999999.99 + $99.00 = $1000098.99`).

### `BUG-R2-2` — Order Quantity Accepts/Converts Unicode Digits (`２`, `٢`) & Silently Reverts Invalid Input
- **Locations**:
  - `src/main/java/morsel/service/InputValidator.java` (`parseAndValidateQuantity`)
  - `src/main/java/morsel/view/CustomerDashboardPanel.java` (`createMainContent` `quantitySpinner`/`quantityField`, `getSelectedQuantity`, `resetQuantitySpinner`)
  - `src/main/java/morsel/controller/states/ClientCustomerHomeState.java` (`addSelectedToCart`)
- **Root Cause**: Swing's default `JSpinner.NumberEditor` uses `DecimalFormat` (`Character.digit(ch, 10)`), silently converting Unicode digits such as fullwidth `２` or Arabic-Indic `٢` into `2`, while `getSelectedQuantity()` swallowed `ParseException` and fell back to the previous spinner integer (`2`) for non-numeric inputs (`²`, `abc`, `🍔`).
- **Fix Applied**:
  - Implemented `InputValidator.parseAndValidateQuantity(String)` requiring strict ASCII `^[0-9]+$` in `[1, 99]`.
  - Configured `quantityField` with `JFormattedTextField.PERSIST` and a custom `AbstractFormatterFactory` delegating `stringToValue` to `InputValidator.parseAndValidateQuantity`.
  - Updated `CustomerDashboardPanel.getSelectedQuantity()` to validate raw `quantityField.getText()` directly and throw `IllegalArgumentException` on failure; `ClientCustomerHomeState.addSelectedToCart()` catches `IllegalArgumentException`, displays `UiComponents.showError(...)`, leaves the cart untouched, and does not convert invalid field text.
- **Verification**: `ValidationAndCatalogTest.parseAndValidateQuantityRejectsNonNumericUnicodeAndOutOfBounds` and `UiFlowsAndSyncTest.customerQuantityRejectsUnicodeAndNonNumericWithoutConvertingAndPreservesColumnWidths`.

### `BUG-R3-1` — Duplicate Merchant Menu Item Listings Allowed & Uncaught `IllegalArgumentException` on EDT
- **Locations**:
  - `src/main/java/morsel/service/CatalogService.java` (`addMenuItem`, `updateMenuItemById`, `validateMenuItem`)
  - `src/main/java/morsel/controller/states/ClientMerchantDashboardState.java` (`openMenuItemDialog`)
- **Root Cause**: `CatalogService.addMenuItem` and `updateMenuItemById` did not check whether the same `merchantId` already owned an item with the same trimmed, case-insensitive name. Additionally, `ClientMerchantDashboardState.openMenuItemDialog` only caught `IOException`, leaving `IllegalArgumentException` uncaught on the EDT.
- **Fix Applied**:
  - Normalized (`trim()`) `name`, `description`, and `category` in `CatalogService.validateMenuItem`.
  - Enforced case-insensitive per-merchant uniqueness in `addMenuItem` and `updateMenuItemById` (excluding `existing.getItemId() == itemId` on edit, and allowing identical names across distinct merchants).
  - Updated `ClientMerchantDashboardState.openMenuItemDialog` to catch `IllegalArgumentException` and display `UiComponents.showError(dashboardPanel, ex.getMessage())`.
- **Verification**: `ValidationAndCatalogTest.catalogBlocksDuplicateNamesPerMerchantAllowsCrossMerchantAndTrimsFields`.

### `BUG-R3-2` — Non-ASCII / Unicode Passwords Accepted & Masked Register Error Handling
- **Locations**:
  - `src/main/java/morsel/service/InputValidator.java` (`isAsciiPrintablePassword`, `validateAsciiPassword`)
  - `src/main/java/morsel/service/AuthService.java` (`registerCredentials`, `updatePassword`)
  - `src/main/java/morsel/controller/states/ClientAuthState.java` (`handleRegister`, `handleLogin`)
  - `src/main/java/morsel/controller/states/ClientProfileState.java` (`showChangePasswordDialog`)
- **Root Cause**: Passwords were never validated for ASCII printability across registration, password updates, or login. Furthermore, `ClientAuthState.handleRegister()` previously caught `IllegalArgumentException` around both role parsing and `registerCredentials(...)` and unconditionally showed `"Invalid role selected."`, while `ClientProfileState.showChangePasswordDialog()` did not catch `IllegalArgumentException` at all.
- **Fix Applied**:
  - Added `InputValidator.isAsciiPrintablePassword(String/char[])` (`0x20..0x7E`, non-null/non-empty) and `validateAsciiPassword(String)` (also rejecting blank/whitespace-only).
  - Enforced `validateAsciiPassword` in `AuthService.registerCredentials` and `AuthService.updatePassword`.
  - Separated `Actor.Role.valueOf(...)` into its own `try/catch` in `ClientAuthState.handleRegister()`, added ASCII validation on register and login (`isAsciiPrintablePassword` on login so `"   "` still yields `"Invalid username or password."` while non-ASCII/control yields the ASCII error), and added `IllegalArgumentException` validation/handling in `ClientProfileState.showChangePasswordDialog()`.
- **Verification**: `ValidationAndCatalogTest.enforcesAsciiPrintablePasswordsAndTrimsUsernames` and `UiFlowsAndSyncTest.authAndProfileUiRejectNonAsciiPasswordsWithClearErrors`.

### `BUG-R4-1` — Silent Add-to-Cart With No User Confirmation
- **Locations**:
  - `src/main/java/morsel/controller/states/ClientCustomerHomeState.java` (`addSelectedToCart`)
- **Root Cause**: `addSelectedToCart()` added/incremented the cart entry and updated the Cart table/tab badge silently with no confirmation popup.
- **Fix Applied**:
  - Added explicit `UiComponents.showInfo(dashboardPanel, "Added to Cart", ...)` confirmation dialogs upon adding a new item or incrementing quantity (reporting item name, added quantity, and resulting cart item quantity).
- **Verification**: `UiFlowsAndSyncTest.addToCartShowsConfirmationUpdatesTabAndEnforcesMax99Cap`.

---

## 3. Full-Branch QA Findings (`BUG-QA-1`–`BUG-QA-9`)

| ID | Area | Location(s) | Root Cause & Impact | Fix Applied & Verification |
|----|------|-------------|---------------------|----------------------------|
| **BUG-QA-1** | Selection loss on poll/refresh | `CustomerDashboardPanel.setOrders`, `MerchantDashboardPanel.setOrders` & `setMenuItems`, `RiderDashboardPanel.setAvailableDeliveries` & `setCurrentDeliveries` & `setDeliveryHistory`, `AdminDashboardPanel.setUsers` & `setOrders` | Unconditional `tableModel.setRowCount(0)` wiped user selection on every poll tick even when data had not changed. | Added `rowsEqual(...)` no-op skip when table rows are unchanged, and captured/restored selected domain ID (`#orderId`, `uuid`, item name) across rebuilds (with `convertRowIndexToModel`/`convertRowIndexToView` in sortable `AdminDashboardPanel` tables). Verified in `UiFlowsAndSyncTest`. |
| **BUG-QA-2** | Stale polling in Merchant, Rider, Admin | `ClientMerchantDashboardState`, `ClientRiderDashboardState`, `ClientAdminDashboardState`, `AdminDashboardPanel` | Merchant and Rider lacked background polling timers; Admin's `riderRefreshTimer` only refreshed active riders while leaving Users, Orders, and System Overview stale. | Added `3000 ms` EDT polling timers to Merchant and Rider states with `onEntry`/`onResume` start and `onSuspend`/`onExit` stop, plus `refreshAllSilently()` in `AdminDashboardPanel` updating users, orders, and active riders silently. Verified in `UiFlowsAndSyncTest`. |
| **BUG-QA-3** | Rider Go Online/Offline stale tables | `RiderDashboardPanel.toggleAvailability`, `onDashboard`, `ClientRiderDashboardState` | Toggling availability updated `Server` but never notified `ClientRiderDashboardState` to refresh Available/Current delivery tables. | Added `setOnAvailabilityChanged(Runnable)` hook on `RiderDashboardPanel` invoked in `toggleAvailability()` and `onDashboard()`, wired to `refreshDeliveries(false)` in `ClientRiderDashboardState`. Verified in `UiFlowsAndSyncTest`. |
| **BUG-QA-4** | `MenuItemDialog` field loss & scientific notation | `src/main/java/morsel/view/MenuItemDialog.java` (`show`) | Validation error closed dialog and discarded all form inputs/selected image; Edit mode formatted price via `String.valueOf(double)` (`1.0` or scientific notation). | Wrapped `JOptionPane.showConfirmDialog` in a retry loop preserving field values/image selection on validation failure, and prefilled Edit price via `BigDecimal.valueOf(existing.getPrice()).setScale(2, RoundingMode.HALF_UP).toPlainString()`. |
| **BUG-QA-5** | Floating-point revenue drift | `ClientMerchantDashboardState.updateAnalytics`, `MerchantDashboardPanel`, `AdminDashboardPanel`, `UiComponents.showOrderDetailsDialog` | Revenue/order sums used `double +=` and `String.format("$%.2f", ...)` exposing IEEE-754 drift and locale formatting issues. | Switched all revenue/order aggregations to `BigDecimal` + `UiComponents.formatCurrency(...)`, adding `BigDecimal` overloads on `MerchantDashboardPanel.setAnalyticsMetrics` and `CustomerDashboardPanel.setCartItems`. Verified in `UiFlowsAndSyncTest` (`$98999999.02`). |
| **BUG-QA-6** | `Order.addItem` overflow & table column truncation | `Order.addItem`, `CustomerDashboardPanel`, `MerchantDashboardPanel`, `AdminDashboardPanel` | `existing.quantity += quantity` could overflow `int`; currency columns lacked `minWidth`, truncating large valid totals with `...`. | Guarded `Order.addItem` with `(int) Math.min(Integer.MAX_VALUE, (long) existing.quantity + quantity)` and set `minWidth` (`110`–`115`) and `preferredWidth` (`130`–`135`) on currency columns across Customer, Merchant, and Admin tables. Verified in both new test suites. |
| **BUG-QA-7** | Cart max-99 silent cap & stale catalog checkout | `ClientCustomerHomeState.addSelectedToCart`, `checkout` | Adding past 99 silently capped or updated without user clarity; `checkout()` did not guard against deleted catalog items or `IllegalArgumentException`. | Added explicit max-99 warning when already at `99` and `"capped at maximum 99"` info message when clamping; validated cart items against live `getCatalog()` and caught `IllegalArgumentException` in `checkout()`. Verified in `UiFlowsAndSyncTest`. |
| **BUG-QA-8** | Username whitespace normalization & Profile error handling | `AuthService.registerCredentials`, `AuthService.updateUsername`, `ClientProfileState.showEditProfileDialog` | Direct calls to `AuthService` did not `.trim()` usernames (`"alice"` vs `" alice "`); `ClientProfileState.showEditProfileDialog` did not catch `IllegalArgumentException`. | Trimmed `user` in `registerCredentials` and trimmed `newUsername` before `oldUsername.equals(newUsername)` and duplicate checks in `updateUsername`; caught `IllegalArgumentException` in `ClientProfileState.showEditProfileDialog`. Verified in `ValidationAndCatalogTest`. |
| **BUG-QA-9** | Admin sidebar "Dashboard" tab reset | `AdminDashboardPanel.onDashboard` | Clicking sidebar `Dashboard` refreshed data without switching back to tab 0 (`Users`), unlike Customer/Merchant/Rider dashboards. | Added `selectTab(0)` in `AdminDashboardPanel.onDashboard()`. Verified in `UiFlowsAndSyncTest`. |

---

## 4. Verification Results

- **Command**: `mvn test`
- **Test Suites**:
  - `morsel.ServerTest`: `12` run, `0` failures, `0` errors, `0` skipped
  - `morsel.ThemeUiTest`: `4` run, `0` failures, `0` errors, `0` skipped
  - `morsel.ValidationAndCatalogTest`: `6` run, `0` failures, `0` errors, `0` skipped
  - `morsel.UiFlowsAndSyncTest`: `5` run, `0` failures, `0` errors, `0` skipped
- **Total**: **`27` run, `0` failures, `0` errors, `0` skipped** (`BUILD SUCCESS`)
- **Runtime Data Hygiene**: All unit and Swing integration tests use `@TempDir` isolated storage directories; `runtimeData/` in the repository remains unmodified.

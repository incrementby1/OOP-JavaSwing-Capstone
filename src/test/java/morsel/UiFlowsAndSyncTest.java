package morsel;

import morsel.controller.Client;
import morsel.controller.Server;
import morsel.controller.states.ClientAdminDashboardState;
import morsel.controller.states.ClientAuthState;
import morsel.controller.states.ClientCustomerHomeState;
import morsel.controller.states.ClientMerchantDashboardState;
import morsel.controller.states.ClientProfileState;
import morsel.controller.states.ClientRiderDashboardState;
import morsel.model.actors.Actor;
import morsel.model.actors.Admin;
import morsel.model.actors.Customer;
import morsel.model.actors.Merchant;
import morsel.model.actors.Rider;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.data.UserEntry;
import morsel.view.AdminDashboardPanel;
import morsel.view.AuthPanel;
import morsel.view.CustomerDashboardPanel;
import morsel.view.MerchantDashboardPanel;
import morsel.view.ProfilePanel;
import morsel.view.RiderDashboardPanel;
import morsel.view.ThemeManager;
import morsel.view.UiBuilder;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.awt.event.AWTEventListener;
import java.awt.event.WindowEvent;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

class UiFlowsAndSyncTest {

    @TempDir
    Path tempDir;

    private Server server;

    @BeforeEach
    void setUp() throws Exception {
        server = new Server(tempDir.toString());
        server.run();
        SwingUtilities.invokeAndWait(() -> {
            ThemeManager.initializeTheme();
            ThemeManager.applyTheme(false, false);
        });
    }

    @AfterEach
    void restoreTheme() throws Exception {
        SwingUtilities.invokeAndWait(() -> ThemeManager.applyTheme(false, false));
    }

    // -------------------------------------------------------------------------
    // R1: Customer order status sync & real timer polling + selection preservation
    // -------------------------------------------------------------------------

    @Test
    void customerOrdersAutoSyncOnMerchantCancelAndRiderDeliveryWithoutManualRefresh() throws Exception {
        server.registerCredentials("cust_r1", "pw", "pw", Actor.Role.CUSTOMER);
        server.registerCredentials("merch_r1", "pw", "pw", Actor.Role.MERCHANT);
        server.registerCredentials("rid_r1", "pw", "pw", Actor.Role.RIDER);

        UserEntry custEntry = server.validateCredentials("cust_r1", "pw");
        UserEntry merchEntry = server.validateCredentials("merch_r1", "pw");
        UserEntry ridEntry = server.validateCredentials("rid_r1", "pw");

        MenuItem pizza = new MenuItem("Margherita", "Classic", 12.00, merchEntry.uuid, "Pizza");
        server.addMenuItem(pizza);

        Order o1 = new Order();
        o1.addItem(pizza, 1);
        OrderEntry entry1 = server.createOrder(o1, merchEntry.uuid, custEntry.uuid);

        Order o2 = new Order();
        o2.addItem(pizza, 2);
        OrderEntry entry2 = server.createOrder(o2, merchEntry.uuid, custEntry.uuid);

        Client client = new Client(server);
        AtomicReference<ClientCustomerHomeState> custStateRef = new AtomicReference<>();
        try {
            SwingUtilities.invokeAndWait(() -> {
                client.run();
                Customer customer = new Customer(custEntry.uuid);
                customer.setUsername(custEntry.username);
                client.getContext().actor = customer;

                ClientCustomerHomeState custState = new ClientCustomerHomeState(client);
                custStateRef.set(custState);
                client.transitionTo(custState);

                assertTrue(custState.isOrderPollingRunning(), "Polling timer should start on onEntry");
                CustomerDashboardPanel panel = (CustomerDashboardPanel) custState.getView();
                JTable ordersTable = panel.getOrdersTable();
                assertEquals(2, ordersTable.getRowCount());
                assertEquals("SENT", ordersTable.getValueAt(0, 1));
                assertEquals("SENT", ordersTable.getValueAt(1, 1));

                // Transition to Profile suspends Customer polling; backtrack resumes it
                client.transitionTo(new ClientProfileState(client));
                assertFalse(custState.isOrderPollingRunning(), "Polling timer should stop on onSuspend");
                client.backtrack(1);
                assertTrue(custState.isOrderPollingRunning(), "Polling timer should restart on onResume");

                // Select row 1 (#order2) on Orders tab (tab 0)
                ordersTable.setRowSelectionInterval(1, 1);
            });

            // Merchant cancels order 1 via Server without touching Menu tab or Refresh button
            assertTrue(server.updateOrderStatus(merchEntry.uuid, entry1.orderId, Order.Status.CANCELLED));

            SwingUtilities.invokeAndWait(() -> {
                ClientCustomerHomeState custState = custStateRef.get();
                custState.pollOrdersNow();

                CustomerDashboardPanel panel = (CustomerDashboardPanel) custState.getView();
                JTable ordersTable = panel.getOrdersTable();
                assertEquals("CANCELLED", ordersTable.getValueAt(0, 1));
                assertEquals(1, ordersTable.getSelectedRow(), "Row selection should be preserved across poll");
                assertEquals("#" + entry2.orderId, ordersTable.getValueAt(ordersTable.getSelectedRow(), 0));
            });

            // Rider accepts and marks order 2 DELIVERED; verify real 2000ms EDT polling timer picks it up
            assertTrue(server.updateOrderStatus(merchEntry.uuid, entry2.orderId, Order.Status.DRIVER_ASSIGNMENT));
            assertTrue(server.acceptDelivery(ridEntry.uuid, entry2.orderId));
            assertTrue(server.updateOrderStatus(ridEntry.uuid, entry2.orderId, Order.Status.DELIVERED));

            long deadline = System.currentTimeMillis() + 5000L;
            String observedStatus = "";
            while (System.currentTimeMillis() < deadline) {
                AtomicReference<String> statusRef = new AtomicReference<>();
                SwingUtilities.invokeAndWait(() -> {
                    CustomerDashboardPanel panel = (CustomerDashboardPanel) custStateRef.get().getView();
                    statusRef.set(String.valueOf(panel.getOrdersTable().getValueAt(1, 1)));
                });
                observedStatus = statusRef.get();
                if ("DELIVERED".equals(observedStatus)) {
                    break;
                }
                Thread.sleep(150L);
            }
            assertEquals("DELIVERED", observedStatus, "Real 2000ms Timer should auto-refresh order status to DELIVERED");

            SwingUtilities.invokeAndWait(() -> {
                CustomerDashboardPanel panel = (CustomerDashboardPanel) custStateRef.get().getView();
                JTable ordersTable = panel.getOrdersTable();
                assertEquals(1, ordersTable.getSelectedRow(), "Selected row (#order2) must stay selected after timer refresh");
                assertEquals("#" + entry2.orderId, ordersTable.getValueAt(1, 0));
                List<String> labels = collectLabelTexts(panel);
                assertTrue(labels.contains("2"), "Total orders KPI should show 2");
                assertTrue(labels.contains("1"), "Completed KPI should show 1");
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                if (custStateRef.get() != null) {
                    custStateRef.get().onExit();
                    assertFalse(custStateRef.get().isOrderPollingRunning(), "Polling timer must stop on onExit");
                }
                client.backtrack(-1);
                client.getMainFrame().setVisible(false);
                client.getMainFrame().dispose();
            });
        }
    }

    // -------------------------------------------------------------------------
    // R1 & QA: Merchant, Rider, and Admin polling lifecycles & callbacks
    // -------------------------------------------------------------------------

    @Test
    void merchantRiderAndAdminPollingLifecyclesAndCallbacksWorkCleanly() throws Exception {
        server.registerCredentials("cust_mra", "pw", "pw", Actor.Role.CUSTOMER);
        server.registerCredentials("merch_mra", "pw", "pw", Actor.Role.MERCHANT);
        server.registerCredentials("rid_mra", "pw", "pw", Actor.Role.RIDER);

        UserEntry custEntry = server.validateCredentials("cust_mra", "pw");
        UserEntry merchEntry = server.validateCredentials("merch_mra", "pw");
        UserEntry ridEntry = server.validateCredentials("rid_mra", "pw");
        UserEntry adminEntry = server.validateCredentials("admin", "admin123");

        MenuItem taco = new MenuItem("Taco", "Beef", 7.50, merchEntry.uuid, "Main");
        server.addMenuItem(taco);

        Client client = new Client(server);
        AtomicReference<ClientMerchantDashboardState> merchStateRef = new AtomicReference<>();
        AtomicReference<ClientRiderDashboardState> riderStateRef = new AtomicReference<>();
        AtomicReference<ClientAdminDashboardState> adminStateRef = new AtomicReference<>();
        boolean[] atAuth = {false};

        try (DialogInterceptor dialogs = new DialogInterceptor()) {
            // 1. Merchant lifecycle & pollOrdersNow
            SwingUtilities.invokeAndWait(() -> {
                client.run();
                atAuth[0] = true;
                Merchant merchant = new Merchant(merchEntry.uuid);
                merchant.setUsername(merchEntry.username);
                client.getContext().actor = merchant;

                ClientMerchantDashboardState mState = new ClientMerchantDashboardState(client);
                merchStateRef.set(mState);
                client.transitionTo(mState);
                atAuth[0] = false;
                assertTrue(mState.isOrderPollingRunning());

                client.transitionTo(new ClientProfileState(client));
                assertFalse(mState.isOrderPollingRunning());
                client.backtrack(1);
                assertTrue(mState.isOrderPollingRunning());
            });

            Order order = new Order();
            order.addItem(taco, 2);
            OrderEntry createdOrder = server.createOrder(order, merchEntry.uuid, custEntry.uuid);

            SwingUtilities.invokeAndWait(() -> {
                ClientMerchantDashboardState mState = merchStateRef.get();
                mState.pollOrdersNow();
                MerchantDashboardPanel mPanel = (MerchantDashboardPanel) mState.getView();
                JTable ordersTable = findFirstTable(mPanel);
                assertNotNull(ordersTable);
                assertEquals(1, ordersTable.getRowCount());
                assertEquals("#" + createdOrder.orderId, ordersTable.getValueAt(0, 0));

                client.backtrack(-1);
                atAuth[0] = true;
                assertFalse(mState.isOrderPollingRunning());
            });

            // 2. Rider lifecycle, pollDeliveriesNow, and Go Online availability callback
            assertTrue(server.updateOrderStatus(merchEntry.uuid, createdOrder.orderId, Order.Status.DRIVER_ASSIGNMENT));

            SwingUtilities.invokeAndWait(() -> {
                Rider rider = new Rider(ridEntry.uuid);
                rider.setUsername(ridEntry.username);
                client.getContext().actor = rider;

                ClientRiderDashboardState rState = new ClientRiderDashboardState(client);
                riderStateRef.set(rState);
                client.transitionTo(rState);
                atAuth[0] = false;
                assertTrue(rState.isDeliveryPollingRunning());

                client.transitionTo(new ClientProfileState(client));
                assertFalse(rState.isDeliveryPollingRunning());
                client.backtrack(1);
                assertTrue(rState.isDeliveryPollingRunning());

                rState.pollDeliveriesNow();
                RiderDashboardPanel rPanel = (RiderDashboardPanel) rState.getView();
                JTable availableTable = findFirstTable(rPanel);
                assertNotNull(availableTable);
                assertEquals(1, availableTable.getRowCount());

                // Go Online via button -> callback refreshes tables and dialog interceptor closes info popup
                rPanel.getToggleAvailabilityButton().doClick();
                assertTrue(rPanel.isAvailable());
                assertTrue(dialogs.anyMatch("Status Changed", "available"));

                client.backtrack(-1);
                atAuth[0] = true;
                assertFalse(rState.isDeliveryPollingRunning());
            });

            // 3. Admin lifecycle & sidebar Dashboard tab reset to 0
            SwingUtilities.invokeAndWait(() -> {
                Admin admin = new Admin(adminEntry.uuid);
                admin.setUsername(adminEntry.username);
                client.getContext().actor = admin;

                ClientAdminDashboardState aState = new ClientAdminDashboardState(client);
                adminStateRef.set(aState);
                client.transitionTo(aState);
                atAuth[0] = false;
                AdminDashboardPanel aPanel = (AdminDashboardPanel) aState.getView();
                assertTrue(aPanel.isRiderRefreshTimerRunning());

                client.transitionTo(new ClientProfileState(client));
                assertFalse(aPanel.isRiderRefreshTimerRunning());
                client.backtrack(1);
                assertTrue(aPanel.isRiderRefreshTimerRunning());

                // Switch to System tab (index 2), then click sidebar "Dashboard" -> resets to tab 0 ("Users")
                aPanel.selectTab(2);
                UiBuilder.SegmentedTabs tabs = findComponent(aPanel, UiBuilder.SegmentedTabs.class);
                assertNotNull(tabs);
                JButton dashboardBtn = findButtonByText(aPanel, "Dashboard");
                assertNotNull(dashboardBtn);
                dashboardBtn.doClick();
                assertEquals("Users", tabs.getTitleAt(0));
                assertTrue(findFirstTable(aPanel).isShowing(), "Users table should be showing after Dashboard reset");

                client.backtrack(-1);
                atAuth[0] = true;
                assertFalse(aPanel.isRiderRefreshTimerRunning());
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                if (merchStateRef.get() != null) merchStateRef.get().onExit();
                if (riderStateRef.get() != null) riderStateRef.get().onExit();
                if (adminStateRef.get() != null) adminStateRef.get().onExit();
                if (!atAuth[0]) {
                    client.backtrack(-1);
                }
                client.getMainFrame().setVisible(false);
                client.getMainFrame().dispose();
            });
        }
    }

    // -------------------------------------------------------------------------
    // R2: Quantity Unicode/non-numeric rejection, table column widths & BigDecimal precision
    // -------------------------------------------------------------------------

    @Test
    void customerQuantityRejectsUnicodeAndNonNumericWithoutConvertingAndPreservesColumnWidths() throws Exception {
        server.registerCredentials("cust_r2", "pw", "pw", Actor.Role.CUSTOMER);
        server.registerCredentials("merch_r2", "pw", "pw", Actor.Role.MERCHANT);
        UserEntry custEntry = server.validateCredentials("cust_r2", "pw");
        UserEntry merchEntry = server.validateCredentials("merch_r2", "pw");

        MenuItem burger = new MenuItem("Burger", "Juicy", 9.99, merchEntry.uuid, "Main");
        server.addMenuItem(burger);

        Client client = new Client(server);
        AtomicReference<ClientCustomerHomeState> custStateRef = new AtomicReference<>();
        AtomicReference<MerchantDashboardPanel> merchPanelRef = new AtomicReference<>();

        try (DialogInterceptor dialogs = new DialogInterceptor()) {
            SwingUtilities.invokeAndWait(() -> {
                client.run();
                Customer customer = new Customer(custEntry.uuid);
                customer.setUsername(custEntry.username);
                client.getContext().actor = customer;

                ClientCustomerHomeState custState = new ClientCustomerHomeState(client);
                custStateRef.set(custState);
                client.transitionTo(custState);

                CustomerDashboardPanel panel = (CustomerDashboardPanel) custState.getView();
                panel.showMenuTab();
                assertEquals(1, panel.getMenuTable().getRowCount());
                panel.getMenuTable().setRowSelectionInterval(0, 0);

                String[] badInputs = {
                        "\uFF12",       // fullwidth '２'
                        "\u0662",       // Arabic-Indic '٢'
                        "\u00B2",       // superscript '²'
                        "abc",
                        "\uD83C\uDF54", // burger emoji 🍔
                        "0",
                        "-1",
                        "100",
                        "1.5",
                        ""
                };

                for (String bad : badInputs) {
                    dialogs.clear();
                    panel.getQuantityField().setText(bad);
                    panel.getAddToCartButton().doClick();

                    assertTrue(dialogs.anyMatch("Error", "Quantity"),
                            "Expected Quantity error dialog for input: " + bad + ", got: " + dialogs.captured);
                    assertFalse(dialogs.anyMatch("Added to Cart", ""),
                            "Must not show Added to Cart for invalid quantity: " + bad);
                    assertEquals(0, panel.getCartTable().getRowCount(),
                            "Cart must stay empty after invalid quantity: " + bad);
                    assertEquals(bad, panel.getQuantityField().getText(),
                            "Quantity field must not silently convert '" + bad + "' (e.g. to '2')");
                }

                // Valid ASCII "3" succeeds
                dialogs.clear();
                panel.getQuantityField().setText("3");
                panel.getAddToCartButton().doClick();
                assertTrue(dialogs.anyMatch("Added to Cart", "3 x Burger"));
                assertEquals(1, panel.getCartTable().getRowCount());
                assertEquals(3, panel.getCartTable().getValueAt(0, 2));

                // Verify table column minWidth guarantees and BigDecimal total formatting
                assertTrue(panel.getMenuTable().getColumnModel().getColumn(4).getMinWidth() >= 110);
                assertTrue(panel.getCartTable().getColumnModel().getColumn(1).getMinWidth() >= 115);
                assertTrue(panel.getCartTable().getColumnModel().getColumn(3).getMinWidth() >= 115);
                assertTrue(panel.getOrdersTable().getColumnModel().getColumn(3).getMinWidth() >= 115);

                panel.setCartItems(
                        List.of(new Order.LineItem(burger.getItemId(), "Royal Set", 999999.99, 99)),
                        new BigDecimal("98999999.02")
                );
                assertEquals("Total: $98999999.02", panel.getCartTotalLabel().getText());

                Merchant merchant = new Merchant(merchEntry.uuid);
                merchant.setUsername(merchEntry.username);
                MerchantDashboardPanel mPanel = new MerchantDashboardPanel(merchant, () -> {}, () -> {});
                merchPanelRef.set(mPanel);

                List<JTable> merchantTables = collectTables(mPanel);
                assertEquals(2, merchantTables.size());
                // ordersTable col 4 (Total) and menuTable col 3 (Price)
                assertTrue(merchantTables.get(0).getColumnModel().getColumn(4).getMinWidth() >= 115);
                assertTrue(merchantTables.get(1).getColumnModel().getColumn(3).getMinWidth() >= 110);

                mPanel.setAnalyticsMetrics(1, 0, 1, 0, new BigDecimal("98999999.02"));
                assertTrue(collectLabelTexts(mPanel).contains("$98999999.02"));
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                if (custStateRef.get() != null) custStateRef.get().onExit();
                client.backtrack(-1);
                client.getMainFrame().setVisible(false);
                client.getMainFrame().dispose();
            });
        }
    }

    // -------------------------------------------------------------------------
    // R3: UI password rejection in ClientAuthState & ClientProfileState
    // -------------------------------------------------------------------------

    @Test
    void authAndProfileUiRejectNonAsciiPasswordsWithClearErrors() throws Exception {
        server.registerCredentials("prof_ui", "oldpass1", "oldpass1", Actor.Role.CUSTOMER);
        UserEntry profEntry = server.validateCredentials("prof_ui", "oldpass1");

        Client client = new Client(server);
        try (DialogInterceptor dialogs = new DialogInterceptor()) {
            SwingUtilities.invokeAndWait(() -> {
                client.run();
                ClientAuthState authState = new ClientAuthState(client);
                client.transitionTo(authState);
                AuthPanel authPanel = (AuthPanel) authState.getView();

                List<JTextField> textFields = collectNonPasswordTextFields(authPanel);
                List<JPasswordField> passwordFields = collectPasswordFields(authPanel);
                assertEquals(2, textFields.size());
                assertEquals(3, passwordFields.size());

                // 1. Register with non-ASCII password -> ASCII error, NOT "Invalid role selected."
                authPanel.getShowRegisterButton().doClick();
                textFields.get(1).setText("bob_ui");
                passwordFields.get(1).setText("pass\uD83D\uDD25");
                passwordFields.get(2).setText("pass\uD83D\uDD25");
                dialogs.clear();
                authPanel.getRegisterButton().doClick();

                assertTrue(dialogs.anyMatch("Error", "ASCII"),
                        "Expected ASCII password error, got: " + dialogs.captured);
                assertFalse(dialogs.anyMatch("Error", "Invalid role selected"));

                // 2. Login with spaces-only -> "Invalid username or password."
                authPanel.getShowLoginButton().doClick();
                textFields.get(0).setText("admin");
                passwordFields.get(0).setText("   ");
                dialogs.clear();
                authPanel.getLoginButton().doClick();

                assertTrue(dialogs.anyMatch("Error", "Invalid username or password."),
                        "Expected invalid credentials error for spaces-only password, got: " + dialogs.captured);

                // 3. Login with non-ASCII -> ASCII error
                textFields.get(0).setText("admin");
                passwordFields.get(0).setText("pass\uD83D\uDD25");
                dialogs.clear();
                authPanel.getLoginButton().doClick();

                assertTrue(dialogs.anyMatch("Error", "ASCII"),
                        "Expected ASCII error on login with emoji password, got: " + dialogs.captured);

                // 4. ClientProfileState Change Password with non-ASCII -> ASCII error, oldpass1 still valid
                Customer profCustomer = new Customer(profEntry.uuid);
                profCustomer.setUsername(profEntry.username);
                client.getContext().actor = profCustomer;
                ClientProfileState profileState = new ClientProfileState(client);
                client.transitionTo(profileState);
                ProfilePanel profilePanel = (ProfilePanel) profileState.getView();

                dialogs.clear();
                dialogs.setCustomHandler(ctx -> {
                    if ("Change Password".equals(ctx.title())) {
                        List<JPasswordField> fields = collectPasswordFields(ctx.dialog());
                        if (fields.size() == 3) {
                            fields.get(0).setText("oldpass1");
                            fields.get(1).setText("pass\uD83D\uDD25");
                            fields.get(2).setText("pass\uD83D\uDD25");
                        }
                        ctx.optionPane().setValue(JOptionPane.OK_OPTION);
                        ctx.dialog().dispose();
                        return true;
                    }
                    return false;
                });

                profilePanel.getChangePasswordButton().doClick();
                assertTrue(dialogs.anyMatch("Error", "ASCII"),
                        "Expected ASCII error when changing password in Profile, got: " + dialogs.captured);
            });

            assertFalse(server.getAllUsers().containsKey("bob_ui"));
            assertNotNull(server.validateCredentials("prof_ui", "oldpass1"));
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                client.backtrack(-1);
                client.getMainFrame().setVisible(false);
                client.getMainFrame().dispose();
            });
        }
    }

    // -------------------------------------------------------------------------
    // R4: Add-to-Cart confirmation feedback & max-99 cap/warning
    // -------------------------------------------------------------------------

    @Test
    void addToCartShowsConfirmationUpdatesTabAndEnforcesMax99Cap() throws Exception {
        server.registerCredentials("cust_r4", "pw", "pw", Actor.Role.CUSTOMER);
        server.registerCredentials("merch_r4", "pw", "pw", Actor.Role.MERCHANT);
        UserEntry custEntry = server.validateCredentials("cust_r4", "pw");
        UserEntry merchEntry = server.validateCredentials("merch_r4", "pw");

        MenuItem ramen = new MenuItem("Ramen", "Tonkotsu", 10.00, merchEntry.uuid, "Noodles");
        server.addMenuItem(ramen);

        Client client = new Client(server);
        AtomicReference<ClientCustomerHomeState> custStateRef = new AtomicReference<>();

        try (DialogInterceptor dialogs = new DialogInterceptor()) {
            SwingUtilities.invokeAndWait(() -> {
                client.run();
                Customer customer = new Customer(custEntry.uuid);
                customer.setUsername(custEntry.username);
                client.getContext().actor = customer;

                ClientCustomerHomeState custState = new ClientCustomerHomeState(client);
                custStateRef.set(custState);
                client.transitionTo(custState);

                CustomerDashboardPanel panel = (CustomerDashboardPanel) custState.getView();
                panel.showMenuTab();
                panel.getMenuTable().setRowSelectionInterval(0, 0);
                UiBuilder.SegmentedTabs tabs = findComponent(panel, UiBuilder.SegmentedTabs.class);
                assertNotNull(tabs);

                // 1. Add qty 2 -> explicit "Added to Cart" confirmation + Cart (2) + $20.00
                dialogs.clear();
                panel.getQuantityField().setText("2");
                panel.getAddToCartButton().doClick();

                assertTrue(dialogs.anyMatch("Added to Cart", "Added 2 x Ramen"),
                        "Expected Added to Cart dialog, got: " + dialogs.captured);
                assertEquals(1, panel.getCartTable().getRowCount());
                assertEquals(2, panel.getCartTable().getValueAt(0, 2));
                assertEquals("Cart (2)", tabs.getTitleAt(2));
                assertEquals("Total: $20.00", panel.getCartTotalLabel().getText());

                // 2. Add qty 98 (2 + 98 = 100 -> capped at 99, added 97)
                dialogs.clear();
                panel.getQuantityField().setText("98");
                panel.getAddToCartButton().doClick();

                assertTrue(dialogs.anyMatch("Added to Cart", "capped at maximum 99"),
                        "Expected capped-at-99 Added to Cart dialog, got: " + dialogs.captured);
                assertTrue(dialogs.anyMatch("Added to Cart", "97 x Ramen"));
                assertEquals(99, panel.getCartTable().getValueAt(0, 2));
                assertEquals("Cart (99)", tabs.getTitleAt(2));

                // 3. Add qty 1 when already at 99 -> warning, NO "Added to Cart"
                dialogs.clear();
                panel.getQuantityField().setText("1");
                panel.getAddToCartButton().doClick();

                assertTrue(dialogs.anyMatch("Cart", "Maximum quantity (99)"),
                        "Expected max-99 warning dialog, got: " + dialogs.captured);
                assertFalse(dialogs.anyMatch("Added to Cart", ""));
                assertEquals(99, panel.getCartTable().getValueAt(0, 2));
                assertEquals("Cart (99)", tabs.getTitleAt(2));
            });
        } finally {
            SwingUtilities.invokeAndWait(() -> {
                if (custStateRef.get() != null) custStateRef.get().onExit();
                client.backtrack(-1);
                client.getMainFrame().setVisible(false);
                client.getMainFrame().dispose();
            });
        }
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private record CapturedDialog(String title, String message, int messageType) {}

    private record DialogContext(JDialog dialog, JOptionPane optionPane, String title) {}

    private static final class DialogInterceptor implements AutoCloseable {
        final List<CapturedDialog> captured = new CopyOnWriteArrayList<>();
        private volatile FunctionHandler customHandler;
        private final AWTEventListener listener;

        interface FunctionHandler {
            boolean handle(DialogContext ctx);
        }

        DialogInterceptor() {
            this.listener = event -> {
                if (event instanceof WindowEvent we && we.getID() == WindowEvent.WINDOW_OPENED) {
                    Window w = we.getWindow();
                    if (w instanceof JDialog dialog) {
                        JOptionPane pane = findComponent(dialog, JOptionPane.class);
                        if (pane != null) {
                            String title = dialog.getTitle() != null ? dialog.getTitle() : "";
                            String msg = pane.getMessage() != null ? pane.getMessage().toString() : "";
                            captured.add(new CapturedDialog(title, msg, pane.getMessageType()));

                            FunctionHandler handler = this.customHandler;
                            if (handler != null && handler.handle(new DialogContext(dialog, pane, title))) {
                                return;
                            }
                            SwingUtilities.invokeLater(() -> {
                                if (dialog.isDisplayable()) {
                                    pane.setValue(JOptionPane.OK_OPTION);
                                    dialog.dispose();
                                }
                            });
                        }
                    }
                }
            };
            Toolkit.getDefaultToolkit().addAWTEventListener(listener, AWTEvent.WINDOW_EVENT_MASK);
        }

        void setCustomHandler(FunctionHandler handler) {
            this.customHandler = handler;
        }

        void clear() {
            captured.clear();
        }

        boolean anyMatch(String titleExact, String messageSubstring) {
            for (CapturedDialog d : captured) {
                if (titleExact.equals(d.title()) && d.message().contains(messageSubstring)) {
                    return true;
                }
            }
            return false;
        }

        @Override
        public void close() {
            Toolkit.getDefaultToolkit().removeAWTEventListener(listener);
        }
    }

    private static <T extends Component> T findComponent(Component root, Class<T> type) {
        if (type.isInstance(root)) {
            return type.cast(root);
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                T found = findComponent(child, type);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    private static JTable findFirstTable(Component root) {
        return findComponent(root, JTable.class);
    }

    private static List<JTable> collectTables(Component root) {
        List<JTable> list = new ArrayList<>();
        collectByType(root, JTable.class, list);
        return list;
    }

    private static List<JTextField> collectNonPasswordTextFields(Component root) {
        List<JTextField> all = new ArrayList<>();
        collectByType(root, JTextField.class, all);
        all.removeIf(tf -> tf instanceof JPasswordField);
        return all;
    }

    private static List<JPasswordField> collectPasswordFields(Component root) {
        List<JPasswordField> list = new ArrayList<>();
        collectByType(root, JPasswordField.class, list);
        return list;
    }

    private static List<String> collectLabelTexts(Component root) {
        List<JLabel> labels = new ArrayList<>();
        collectByType(root, JLabel.class, labels);
        List<String> texts = new ArrayList<>(labels.size());
        for (JLabel lbl : labels) {
            if (lbl.getText() != null) {
                texts.add(lbl.getText());
            }
        }
        return texts;
    }

    private static JButton findButtonByText(Component root, String text) {
        List<JButton> buttons = new ArrayList<>();
        collectByType(root, JButton.class, buttons);
        for (JButton btn : buttons) {
            if (text.equals(btn.getText())) {
                return btn;
            }
        }
        return null;
    }

    private static <T extends Component> void collectByType(Component root, Class<T> type, List<T> out) {
        if (type.isInstance(root)) {
            out.add(type.cast(root));
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                collectByType(child, type, out);
            }
        }
    }
}

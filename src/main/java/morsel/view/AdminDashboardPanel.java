package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;
import morsel.controller.Server;
import morsel.model.actors.Actor;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.data.UserEntry;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Admin dashboard panel aligned to Stitch wireframes (List & Filter + Overview & Config).
 */
public class AdminDashboardPanel extends BaseDashboardPanel {

    private final Server server;

    private JTable usersTable;
    private DefaultTableModel usersTableModel;
    private TableRowSorter<DefaultTableModel> usersSorter;
    private JTextField userSearchField;
    private JComboBox<String> userRoleFilter;
    private JLabel usersCountLabel;

    private JTable ordersTable;
    private DefaultTableModel ordersTableModel;
    private TableRowSorter<DefaultTableModel> ordersSorter;
    private JComboBox<String> orderStatusFilter;
    private JLabel ordersCountLabel;
    private List<OrderEntry> loadedOrders = new ArrayList<>();
    private Map<Long, String> loadedUserNames = Collections.emptyMap();

    private JButton refreshUsersButton;
    private JButton refreshOrdersButton;
    private JButton viewOrderDetailsButton;

    // Orders KPI Strip
    private JLabel ordersTabTotalLabel;
    private JLabel ordersTabActiveLabel;
    private JLabel ordersTabRevenueLabel;

    // System Overview Strip + 8/4 Split
    private JLabel totalUsersLabel;
    private JLabel totalOrdersLabel;
    private JLabel activeRidersLabel;
    private JLabel activeMerchantsLabel;
    private JPanel systemHealthRowsPanel;
    private JPanel systemActivityFeedPanel;
    private Timer riderRefreshTimer;
    private UiBuilder.SegmentedTabs tabbedPane;

    private int cachedUsersCount = 0;
    private int cachedMerchantsCount = 0;
    private int cachedActiveRidersCount = 0;

    public AdminDashboardPanel(Actor admin, Runnable onLogout, Runnable onProfile, Server server) {
        super(admin, onLogout, onProfile);
        this.server = server;
    }

    @Override
    protected String getDashboardTitle() {
        return "Admin Dashboard";
    }

    @Override
    protected JPanel createMainContent() {
        tabbedPane = UiBuilder.segmentedTabs();

        // ==============================
        // USERS TAB (morsel_admin_dashboard)
        // ==============================
        userSearchField = new JTextField(20);
        userSearchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Search username or ID...");
        userSearchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyUsersFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyUsersFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyUsersFilter(); }
        });
        userRoleFilter = new JComboBox<>(new String[]{"All Roles", "ADMIN", "CUSTOMER", "MERCHANT", "RIDER"});
        userRoleFilter.addActionListener(e -> applyUsersFilter());
        refreshUsersButton = UiComponents.stylePrimaryButton(new JButton("Refresh Users", UiIcons.of(UiIcons.Kind.REFRESH)));
        refreshUsersButton.setIconTextGap(8);

        JPanel usersToolbar = UiBuilder.toolbarCard(
                UiBuilder.actionBar(FlowLayout.LEFT, new JLabel("Search:"), userSearchField, new JLabel("Role:"), userRoleFilter),
                UiBuilder.actionBar(FlowLayout.RIGHT, refreshUsersButton)
        );

        UiBuilder.TableBundle usersBundle = UiBuilder.table("User ID", "Username", "Role")
                .columnClass(0, Long.class)
                .statusColumn(2)
                .sortable()
                .build();
        usersTable = usersBundle.table();
        usersTableModel = usersBundle.model();
        usersSorter = usersBundle.sorter();
        usersSorter.setComparator(0, Comparator.comparingLong(a -> ((Number) a).longValue()));
        usersCountLabel = new JLabel("Showing 0 of 0 users");

        tabbedPane.addTab("Users", UiBuilder.tabSection(
                "System Users",
                null,
                usersToolbar,
                UiBuilder.tableCard(usersBundle, usersCountLabel, null),
                null
        ));

        // ==============================
        // ORDERS TAB (wireframe_orders_dashboard)
        // ==============================
        ordersTabTotalLabel = new JLabel("0");
        ordersTabActiveLabel = new JLabel("0");
        ordersTabRevenueLabel = new JLabel("$0.00");
        JPanel ordersKpiStrip = UiComponents.createKpiStrip(
                UiComponents.createKpiCard("Total Orders", ordersTabTotalLabel),
                UiComponents.createKpiCard("Active / In Transit", ordersTabActiveLabel),
                UiComponents.createKpiCard("Platform Revenue", ordersTabRevenueLabel)
        );

        orderStatusFilter = new JComboBox<>(new String[]{
                "All Statuses", "SENT", "PREPARING", "DRIVER_ASSIGNMENT", "DELIVERY", "DELIVERED", "RECEIVED", "CANCELLED"
        });
        orderStatusFilter.addActionListener(e -> applyOrdersFilter());
        viewOrderDetailsButton = new JButton("View Order Details");
        refreshOrdersButton = UiComponents.stylePrimaryButton(new JButton("Refresh Orders", UiIcons.of(UiIcons.Kind.REFRESH)));
        refreshOrdersButton.setIconTextGap(8);

        JPanel ordersToolbar = UiBuilder.toolbarCard(
                UiBuilder.actionBar(FlowLayout.LEFT, new JLabel("Status:"), orderStatusFilter),
                UiBuilder.actionBar(FlowLayout.RIGHT, viewOrderDetailsButton, refreshOrdersButton)
        );

        UiBuilder.TableBundle ordersBundle = UiBuilder.table("Order ID", "Customer", "Merchant", "Rider", "Status", "Total")
                .statusColumn(4)
                .sortable()
                .build();
        ordersTable = ordersBundle.table();
        ordersTableModel = ordersBundle.model();
        ordersTable.getColumnModel().getColumn(5).setMinWidth(115);
        ordersTable.getColumnModel().getColumn(5).setPreferredWidth(135);
        ordersSorter = ordersBundle.sorter();
        ordersSorter.setComparator(0, Comparator.comparingLong(AdminDashboardPanel::parsePrefixedLong));
        ordersSorter.setComparator(5, Comparator.comparing(AdminDashboardPanel::parseCurrencyDecimal));
        ordersCountLabel = new JLabel("Showing 0 of 0 orders");

        tabbedPane.addTab("Orders", UiBuilder.tabSection(
                "All Platform Orders",
                ordersKpiStrip,
                ordersToolbar,
                UiBuilder.tableCard(ordersBundle, ordersCountLabel, null),
                null
        ));

        // ==============================
        // SYSTEM TAB (wireframe_system_dashboard)
        // ==============================
        totalUsersLabel = new JLabel("0");
        totalOrdersLabel = new JLabel("0");
        activeRidersLabel = new JLabel("0");
        activeMerchantsLabel = new JLabel("0");
        JPanel systemKpiStrip = UiComponents.createKpiStrip(
                UiComponents.createKpiCard("Total Users", totalUsersLabel),
                UiComponents.createKpiCard("Total Orders", totalOrdersLabel),
                UiComponents.createKpiCard("Active Riders (Live)", activeRidersLabel),
                UiComponents.createKpiCard("Registered Merchants", activeMerchantsLabel)
        );

        systemHealthRowsPanel = new JPanel();
        systemHealthRowsPanel.setOpaque(false);
        systemHealthRowsPanel.setLayout(new BoxLayout(systemHealthRowsPanel, BoxLayout.Y_AXIS));

        systemActivityFeedPanel = new JPanel();
        systemActivityFeedPanel.setOpaque(false);
        systemActivityFeedPanel.setLayout(new BoxLayout(systemActivityFeedPanel, BoxLayout.Y_AXIS));

        JPanel systemSplit = UiComponents.createOverviewSplit(
                "Platform Health & Operations", systemHealthRowsPanel,
                "Recent Order Activity", systemActivityFeedPanel
        );

        tabbedPane.addTab("System", UiBuilder.tabSection(
                "System Overview",
                systemKpiStrip,
                null,
                systemSplit,
                null
        ));

        return tabbedPane;
    }

    public void selectTab(int index) {
        if (tabbedPane != null) {
            tabbedPane.setSelectedIndex(index);
        }
    }

    private void applyUsersFilter() {
        if (usersSorter == null) return;
        String query = userSearchField.getText().trim();
        String role = userRoleFilter.getSelectedItem() != null ? userRoleFilter.getSelectedItem().toString() : "All Roles";
        List<RowFilter<DefaultTableModel, Object>> filters = new ArrayList<>();
        if (!query.isEmpty()) {
            filters.add(RowFilter.regexFilter("(?i)" + Pattern.quote(query), 0, 1));
        }
        if (!"All Roles".equals(role)) {
            filters.add(RowFilter.regexFilter("^" + Pattern.quote(role) + "$", 2));
        }
        usersSorter.setRowFilter(filters.isEmpty() ? null : RowFilter.andFilter(filters));
        updateUsersCountFooter();
    }

    private void applyOrdersFilter() {
        if (ordersSorter == null) return;
        String status = orderStatusFilter.getSelectedItem() != null ? orderStatusFilter.getSelectedItem().toString() : "All Statuses";
        ordersSorter.setRowFilter("All Statuses".equals(status) ? null : RowFilter.regexFilter("^" + Pattern.quote(status) + "$", 4));
        updateOrdersCountFooter();
    }

    private void updateUsersCountFooter() {
        if (usersCountLabel != null && usersTable != null) {
            usersCountLabel.setText("Showing " + usersTable.getRowCount() + " of " + usersTableModel.getRowCount() + " users");
        }
    }

    private void updateOrdersCountFooter() {
        if (ordersCountLabel != null && ordersTable != null) {
            ordersCountLabel.setText("Showing " + ordersTable.getRowCount() + " of " + ordersTableModel.getRowCount() + " orders");
        }
    }

    @Override
    protected void onDashboard() {
        selectTab(0);
        refreshUsers();
        refreshOrders();
        refreshActiveRiders();
    }

    public void refreshUsers() {
        try {
            setUsers(new ArrayList<>(server.getAllUsers().values()));
        } catch (IOException e) {
            UiComponents.showError(this, "Failed to load users: " + e.getMessage());
        }
    }

    public void refreshOrders() {
        try {
            setOrders(server.getAllOrders(), UiComponents.buildUserDisplayMap(server.getAllUsers()));
        } catch (IOException e) {
            UiComponents.showError(this, "Failed to load orders: " + e.getMessage());
        }
    }

    public void setUsers(List<UserEntry> users) {
        List<Object[]> candidateRows = new ArrayList<>(users.size());
        int merchants = 0;
        for (UserEntry entry : users) {
            if (entry == null) continue;
            if (entry.role == Actor.Role.MERCHANT) merchants++;
            candidateRows.add(new Object[]{entry.uuid, entry.username, entry.role != null ? entry.role.name() : "UNKNOWN"});
        }

        if (!rowsEqual(usersTableModel, candidateRows)) {
            int viewRow = usersTable.getSelectedRow();
            Object selectedUserId = null;
            if (viewRow >= 0) {
                int modelRow = usersTable.convertRowIndexToModel(viewRow);
                if (modelRow >= 0 && modelRow < usersTableModel.getRowCount()) {
                    selectedUserId = usersTableModel.getValueAt(modelRow, 0);
                }
            }

            usersTableModel.setRowCount(0);
            for (Object[] row : candidateRows) {
                usersTableModel.addRow(row);
            }

            if (selectedUserId != null) {
                for (int r = 0; r < usersTableModel.getRowCount(); r++) {
                    if (Objects.equals(usersTableModel.getValueAt(r, 0), selectedUserId)) {
                        int restoredViewRow = usersTable.convertRowIndexToView(r);
                        if (restoredViewRow >= 0) {
                            usersTable.setRowSelectionInterval(restoredViewRow, restoredViewRow);
                        }
                        break;
                    }
                }
            }
        }

        this.cachedUsersCount = usersTableModel.getRowCount();
        this.cachedMerchantsCount = merchants;
        totalUsersLabel.setText(String.valueOf(cachedUsersCount));
        activeMerchantsLabel.setText(String.valueOf(cachedMerchantsCount));
        updateUsersCountFooter();
        rebuildSystemOverview();
    }

    public void setOrders(List<OrderEntry> orders, Map<Long, String> userNames) {
        this.loadedOrders = new ArrayList<>(orders);
        this.loadedUserNames = userNames != null ? userNames : Collections.emptyMap();

        List<Object[]> candidateRows = new ArrayList<>(loadedOrders.size());
        BigDecimal revenue = BigDecimal.ZERO;
        int active = 0;
        for (OrderEntry entry : loadedOrders) {
            BigDecimal total = orderTotalDecimal(entry);
            if (entry.status != Order.Status.CANCELLED) {
                revenue = revenue.add(total);
            }
            if (entry.status != Order.Status.DELIVERED && entry.status != Order.Status.RECEIVED && entry.status != Order.Status.CANCELLED) {
                active++;
            }
            candidateRows.add(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.customerId, loadedUserNames),
                    UiComponents.formatUserReference(entry.merchantId, loadedUserNames),
                    UiComponents.formatUserReference(entry.riderId, loadedUserNames),
                    entry.status != null ? entry.status.name() : "UNKNOWN",
                    UiComponents.formatCurrency(total)
            });
        }

        if (!rowsEqual(ordersTableModel, candidateRows)) {
            int viewRow = ordersTable.getSelectedRow();
            Object selectedOrderId = null;
            if (viewRow >= 0) {
                int modelRow = ordersTable.convertRowIndexToModel(viewRow);
                if (modelRow >= 0 && modelRow < ordersTableModel.getRowCount()) {
                    selectedOrderId = ordersTableModel.getValueAt(modelRow, 0);
                }
            }

            ordersTableModel.setRowCount(0);
            for (Object[] row : candidateRows) {
                ordersTableModel.addRow(row);
            }

            if (selectedOrderId != null) {
                for (int r = 0; r < ordersTableModel.getRowCount(); r++) {
                    if (Objects.equals(ordersTableModel.getValueAt(r, 0), selectedOrderId)) {
                        int restoredViewRow = ordersTable.convertRowIndexToView(r);
                        if (restoredViewRow >= 0) {
                            ordersTable.setRowSelectionInterval(restoredViewRow, restoredViewRow);
                        }
                        break;
                    }
                }
            }
        }

        ordersTabTotalLabel.setText(String.valueOf(loadedOrders.size()));
        ordersTabActiveLabel.setText(String.valueOf(active));
        ordersTabRevenueLabel.setText(UiComponents.formatCurrency(revenue));
        totalOrdersLabel.setText(String.valueOf(loadedOrders.size()));
        updateOrdersCountFooter();
        rebuildSystemOverview();
    }

    private void rebuildSystemOverview() {
        if (systemHealthRowsPanel == null || systemActivityFeedPanel == null) return;

        systemHealthRowsPanel.removeAll();
        long completed = loadedOrders.stream()
                .filter(o -> o.status == Order.Status.DELIVERED || o.status == Order.Status.RECEIVED).count();
        systemHealthRowsPanel.add(UiComponents.createStatusRow(
                "JSON Persistence Layer",
                cachedUsersCount + " user accounts · " + cachedMerchantsCount + " registered merchants",
                "HEALTHY",
                true
        ));
        systemHealthRowsPanel.add(Box.createVerticalStrut(10));
        systemHealthRowsPanel.add(UiComponents.createStatusRow(
                "Rider Dispatch Pool",
                cachedActiveRidersCount + " rider(s) currently online for assignment",
                cachedActiveRidersCount > 0 ? "ONLINE" : "STANDBY",
                cachedActiveRidersCount > 0
        ));
        systemHealthRowsPanel.add(Box.createVerticalStrut(10));
        systemHealthRowsPanel.add(UiComponents.createStatusRow(
                "Order Fulfillment Throughput",
                completed + " completed out of " + loadedOrders.size() + " platform order(s)",
                loadedOrders.isEmpty() ? "IDLE" : "ACTIVE",
                true
        ));

        systemActivityFeedPanel.removeAll();
        if (loadedOrders.isEmpty()) {
            systemActivityFeedPanel.add(UiComponents.createFeedItem("NO ACTIVITY", "No orders placed on the platform yet."));
        } else {
            int start = Math.max(0, loadedOrders.size() - 4);
            for (int i = loadedOrders.size() - 1; i >= start; i--) {
                OrderEntry entry = loadedOrders.get(i);
                BigDecimal total = orderTotalDecimal(entry);
                systemActivityFeedPanel.add(UiComponents.createFeedItem(
                        entry.status != null ? entry.status.name() : "UNKNOWN",
                        "Order #" + entry.orderId + " · " + UiComponents.formatCurrency(total)
                ));
                if (i > start) systemActivityFeedPanel.add(Box.createVerticalStrut(8));
            }
        }
        systemHealthRowsPanel.revalidate();
        systemHealthRowsPanel.repaint();
        systemActivityFeedPanel.revalidate();
        systemActivityFeedPanel.repaint();
    }

    public OrderEntry getSelectedOrder() {
        int viewRow = ordersTable.getSelectedRow();
        if (viewRow < 0) return null;
        int modelRow = ordersTable.convertRowIndexToModel(viewRow);
        return (modelRow >= 0 && modelRow < loadedOrders.size()) ? loadedOrders.get(modelRow) : null;
    }

    public Map<Long, String> getLoadedUserNames() { return loadedUserNames; }

    public void refreshActiveRiders() {
        try {
            this.cachedActiveRidersCount = server.getActiveRiders().size();
            activeRidersLabel.setText(String.valueOf(cachedActiveRidersCount));
            rebuildSystemOverview();
        } catch (IOException e) {
            System.err.println("Failed to retrieve active riders: " + e.getMessage());
        }
    }

    private void refreshAllSilently() {
        try {
            Map<String, UserEntry> usersMap = server.getAllUsers();
            setUsers(new ArrayList<>(usersMap.values()));
            setOrders(server.getAllOrders(), UiComponents.buildUserDisplayMap(usersMap));
        } catch (IOException e) {
            System.err.println("Failed to refresh admin users/orders: " + e.getMessage());
        }
        refreshActiveRiders();
    }

    public void startRiderRefreshTimer() {
        if (riderRefreshTimer == null) {
            riderRefreshTimer = new Timer(3000, e -> refreshAllSilently());
            riderRefreshTimer.setInitialDelay(3000);
        }
        if (!riderRefreshTimer.isRunning()) riderRefreshTimer.start();
    }

    public void stopRiderRefreshTimer() {
        if (riderRefreshTimer != null) riderRefreshTimer.stop();
    }

    public boolean isRiderRefreshTimerRunning() {
        return riderRefreshTimer != null && riderRefreshTimer.isRunning();
    }

    public JButton getRefreshUsersButton() { return refreshUsersButton; }
    public JButton getRefreshOrdersButton() { return refreshOrdersButton; }
    public JButton getViewOrderDetailsButton() { return viewOrderDetailsButton; }

    private static long parsePrefixedLong(Object value) {
        if (value == null) return 0L;
        String raw = value.toString().replace("#", "").trim();
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private static BigDecimal orderTotalDecimal(OrderEntry entry) {
        if (entry == null || entry.order == null) {
            return BigDecimal.ZERO;
        }
        if (entry.order.items != null && !entry.order.items.isEmpty()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (Order.LineItem item : entry.order.items) {
                if (item != null) {
                    sum = sum.add(item.subtotalDecimal());
                }
            }
            return sum.setScale(2, RoundingMode.HALF_UP);
        }
        return Double.isFinite(entry.order.totalPrice)
                ? BigDecimal.valueOf(entry.order.totalPrice)
                : BigDecimal.ZERO;
    }

    private static boolean rowsEqual(DefaultTableModel model, List<Object[]> candidateRows) {
        if (model.getRowCount() != candidateRows.size()) {
            return false;
        }
        for (int r = 0; r < candidateRows.size(); r++) {
            Object[] row = candidateRows.get(r);
            if (model.getColumnCount() != row.length) {
                return false;
            }
            for (int c = 0; c < row.length; c++) {
                if (!Objects.equals(model.getValueAt(r, c), row[c])) {
                    return false;
                }
            }
        }
        return true;
    }

    private static BigDecimal parseCurrencyDecimal(Object value) {
        if (value == null) return BigDecimal.ZERO;
        String raw = value.toString().replace("$", "").replace(",", "").trim();
        try {
            return new BigDecimal(raw);
        } catch (NumberFormatException e) {
            return BigDecimal.ZERO;
        }
    }
}

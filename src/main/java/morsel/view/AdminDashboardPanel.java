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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Admin dashboard panel built with UiBuilder featuring sortable/filterable tables and KPI cards.
 */
public class AdminDashboardPanel extends BaseDashboardPanel {

    private final Server server;

    private DefaultTableModel usersTableModel;
    private TableRowSorter<DefaultTableModel> usersSorter;
    private JTextField userSearchField;
    private JComboBox<String> userRoleFilter;

    private JTable ordersTable;
    private DefaultTableModel ordersTableModel;
    private TableRowSorter<DefaultTableModel> ordersSorter;
    private JComboBox<String> orderStatusFilter;
    private List<OrderEntry> loadedOrders = new ArrayList<>();
    private Map<Long, String> loadedUserNames = Collections.emptyMap();

    private JButton refreshUsersButton;
    private JButton refreshOrdersButton;
    private JButton viewOrderDetailsButton;

    private JLabel totalUsersLabel;
    private JLabel totalOrdersLabel;
    private JLabel activeRidersLabel;
    private JLabel activeMerchantsLabel;
    private JLabel platformRevenueLabel;
    private Timer riderRefreshTimer;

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
        JTabbedPane tabbedPane = new JTabbedPane();

        // Users Tab
        userSearchField = new JTextField(18);
        userSearchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Search username or ID...");
        userSearchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e) { applyUsersFilter(); }
            @Override public void removeUpdate(DocumentEvent e) { applyUsersFilter(); }
            @Override public void changedUpdate(DocumentEvent e) { applyUsersFilter(); }
        });
        userRoleFilter = new JComboBox<>(new String[]{"All Roles", "ADMIN", "CUSTOMER", "MERCHANT", "RIDER"});
        userRoleFilter.addActionListener(e -> applyUsersFilter());
        refreshUsersButton = new JButton("Refresh Users");

        UiBuilder.TableBundle usersBundle = UiBuilder.table("User ID", "Username", "Role")
                .columnClass(0, Long.class)
                .sortable()
                .build();
        usersTableModel = usersBundle.model();
        usersSorter = usersBundle.sorter();
        usersSorter.setComparator(0, Comparator.comparingLong(a -> ((Number) a).longValue()));

        tabbedPane.addTab("Users", UiBuilder.tabSection(
                "System Users",
                UiBuilder.actionBar(FlowLayout.LEFT, new JLabel("Search:"), userSearchField, new JLabel("Role:"), userRoleFilter, refreshUsersButton),
                usersBundle.scrollPane(),
                null
        ));

        // Orders Tab
        orderStatusFilter = new JComboBox<>(new String[]{
                "All Statuses", "SENT", "PREPARING", "DRIVER_ASSIGNMENT", "DELIVERY", "DELIVERED", "RECEIVED", "CANCELLED"
        });
        orderStatusFilter.addActionListener(e -> applyOrdersFilter());
        refreshOrdersButton = new JButton("Refresh Orders");
        viewOrderDetailsButton = new JButton("View Order Details");

        UiBuilder.TableBundle ordersBundle = UiBuilder.table("Order ID", "Customer", "Merchant", "Rider", "Status", "Total")
                .statusColumn(4)
                .sortable()
                .build();
        ordersTable = ordersBundle.table();
        ordersTableModel = ordersBundle.model();
        ordersSorter = ordersBundle.sorter();

        tabbedPane.addTab("Orders", UiBuilder.tabSection(
                "All Platform Orders",
                UiBuilder.actionBar(FlowLayout.LEFT, new JLabel("Status:"), orderStatusFilter, refreshOrdersButton, viewOrderDetailsButton),
                ordersBundle.scrollPane(),
                null
        ));

        // System Tab
        JPanel kpiGrid = new JPanel(new GridLayout(2, 3, 16, 16));
        kpiGrid.setOpaque(false);
        totalUsersLabel = new JLabel("0");
        totalOrdersLabel = new JLabel("0");
        activeRidersLabel = new JLabel("0");
        activeMerchantsLabel = new JLabel("0");
        platformRevenueLabel = new JLabel("$0.00");

        kpiGrid.add(UiComponents.createKpiCard("Total Users", totalUsersLabel));
        kpiGrid.add(UiComponents.createKpiCard("Total Orders", totalOrdersLabel));
        kpiGrid.add(UiComponents.createKpiCard("Active Riders (Live)", activeRidersLabel));
        kpiGrid.add(UiComponents.createKpiCard("Registered Merchants", activeMerchantsLabel));
        kpiGrid.add(UiComponents.createKpiCard("Platform Revenue", platformRevenueLabel));

        JPanel kpiWrapper = new JPanel(new BorderLayout());
        kpiWrapper.setOpaque(false);
        kpiWrapper.add(kpiGrid, BorderLayout.NORTH);
        tabbedPane.addTab("System", UiBuilder.tabSection("System Overview", null, kpiWrapper, null));

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        return mainPanel;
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
    }

    private void applyOrdersFilter() {
        if (ordersSorter == null) return;
        String status = orderStatusFilter.getSelectedItem() != null ? orderStatusFilter.getSelectedItem().toString() : "All Statuses";
        ordersSorter.setRowFilter("All Statuses".equals(status) ? null : RowFilter.regexFilter("^" + Pattern.quote(status) + "$", 4));
    }

    @Override
    protected void onDashboard() {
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
        usersTableModel.setRowCount(0);
        int merchants = 0;
        for (UserEntry entry : users) {
            if (entry == null) continue;
            if (entry.role == Actor.Role.MERCHANT) merchants++;
            usersTableModel.addRow(new Object[]{entry.uuid, entry.username, entry.role != null ? entry.role.name() : "UNKNOWN"});
        }
        totalUsersLabel.setText(String.valueOf(users.size()));
        activeMerchantsLabel.setText(String.valueOf(merchants));
    }

    public void setOrders(List<OrderEntry> orders, Map<Long, String> userNames) {
        this.loadedOrders = new ArrayList<>(orders);
        this.loadedUserNames = userNames != null ? userNames : Collections.emptyMap();
        ordersTableModel.setRowCount(0);
        double revenue = 0.0;
        for (OrderEntry entry : loadedOrders) {
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            if (entry.status != Order.Status.CANCELLED) revenue += total;
            ordersTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.customerId, loadedUserNames),
                    UiComponents.formatUserReference(entry.merchantId, loadedUserNames),
                    UiComponents.formatUserReference(entry.riderId, loadedUserNames),
                    entry.status != null ? entry.status.name() : "UNKNOWN",
                    String.format("$%.2f", total)
            });
        }
        totalOrdersLabel.setText(String.valueOf(loadedOrders.size()));
        platformRevenueLabel.setText(String.format("$%.2f", revenue));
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
            activeRidersLabel.setText(String.valueOf(server.getActiveRiders().size()));
        } catch (IOException e) {
            System.err.println("Failed to retrieve active riders: " + e.getMessage());
        }
    }

    public void startRiderRefreshTimer() {
        if (riderRefreshTimer == null) {
            riderRefreshTimer = new Timer(3000, e -> refreshActiveRiders());
            riderRefreshTimer.setInitialDelay(3000);
        }
        if (!riderRefreshTimer.isRunning()) riderRefreshTimer.start();
    }

    public void stopRiderRefreshTimer() {
        if (riderRefreshTimer != null) riderRefreshTimer.stop();
    }

    public JButton getRefreshUsersButton() { return refreshUsersButton; }
    public JButton getRefreshOrdersButton() { return refreshOrdersButton; }
    public JButton getViewOrderDetailsButton() { return viewOrderDetailsButton; }
}

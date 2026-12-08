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
 * Admin dashboard panel for system management with sortable/filterable tables and KPI cards.
 */
public class AdminDashboardPanel extends BaseDashboardPanel {

    private final Server server;

    private JTable usersTable;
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

    public AdminDashboardPanel(
            Actor admin,
            Runnable onLogout,
            Runnable onProfile,
            Server server) {

        super(admin, onLogout, onProfile);
        this.server = server;
    }

    @Override
    protected String getDashboardTitle() {
        return "Admin Dashboard";
    }

    @Override
    protected JPanel createMainContent() {
        JPanel mainPanel = new JPanel(new BorderLayout());
        JTabbedPane tabbedPane = new JTabbedPane();

        // ==============================
        // USERS TAB
        // ==============================
        JPanel usersPanel = new JPanel(new BorderLayout(0, 10));
        usersPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JPanel usersHeaderPanel = new JPanel(new BorderLayout(10, 8));
        JLabel usersLabel = new JLabel("System Users");
        usersLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        usersHeaderPanel.add(usersLabel, BorderLayout.NORTH);

        JPanel usersFilterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        userSearchField = new JTextField(18);
        userSearchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Search username or ID...");
        userSearchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                applyUsersFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyUsersFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyUsersFilter();
            }
        });

        userRoleFilter = new JComboBox<>(new String[]{"All Roles", "ADMIN", "CUSTOMER", "MERCHANT", "RIDER"});
        userRoleFilter.addActionListener(e -> applyUsersFilter());

        refreshUsersButton = new JButton("Refresh Users");

        usersFilterBar.add(new JLabel("Search:"));
        usersFilterBar.add(userSearchField);
        usersFilterBar.add(new JLabel("Role:"));
        usersFilterBar.add(userRoleFilter);
        usersFilterBar.add(refreshUsersButton);
        usersHeaderPanel.add(usersFilterBar, BorderLayout.CENTER);
        usersPanel.add(usersHeaderPanel, BorderLayout.NORTH);

        String[] userCols = {"User ID", "Username", "Role"};
        usersTableModel = new DefaultTableModel(userCols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int column) {
                return column == 0 ? Long.class : String.class;
            }
        };
        usersTable = new JTable(usersTableModel);
        usersTable.setRowHeight(30);
        usersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        usersSorter = new TableRowSorter<>(usersTableModel);
        usersSorter.setComparator(0, Comparator.comparingLong(a -> ((Number) a).longValue()));
        usersTable.setRowSorter(usersSorter);

        usersPanel.add(new JScrollPane(usersTable), BorderLayout.CENTER);
        tabbedPane.addTab("Users", usersPanel);

        // ==============================
        // ORDERS TAB
        // ==============================
        JPanel ordersPanel = new JPanel(new BorderLayout(0, 10));
        ordersPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JPanel ordersHeaderPanel = new JPanel(new BorderLayout(10, 8));
        JLabel ordersLabel = new JLabel("All Platform Orders");
        ordersLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        ordersHeaderPanel.add(ordersLabel, BorderLayout.NORTH);

        JPanel ordersFilterBar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        orderStatusFilter = new JComboBox<>(new String[]{
                "All Statuses", "SENT", "PREPARING", "DRIVER_ASSIGNMENT", "DELIVERY", "DELIVERED", "RECEIVED", "CANCELLED"
        });
        orderStatusFilter.addActionListener(e -> applyOrdersFilter());

        refreshOrdersButton = new JButton("Refresh Orders");
        viewOrderDetailsButton = new JButton("View Order Details");

        ordersFilterBar.add(new JLabel("Status:"));
        ordersFilterBar.add(orderStatusFilter);
        ordersFilterBar.add(refreshOrdersButton);
        ordersFilterBar.add(viewOrderDetailsButton);
        ordersHeaderPanel.add(ordersFilterBar, BorderLayout.CENTER);
        ordersPanel.add(ordersHeaderPanel, BorderLayout.NORTH);

        String[] orderCols = {"Order ID", "Customer", "Merchant", "Rider", "Status", "Total"};
        ordersTableModel = new DefaultTableModel(orderCols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        ordersTable = new JTable(ordersTableModel);
        ordersTable.setRowHeight(32);
        ordersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ordersTable.getColumnModel().getColumn(4).setCellRenderer(UiComponents.createStatusBadgeRenderer());
        ordersSorter = new TableRowSorter<>(ordersTableModel);
        ordersTable.setRowSorter(ordersSorter);

        ordersPanel.add(new JScrollPane(ordersTable), BorderLayout.CENTER);
        tabbedPane.addTab("Orders", ordersPanel);

        // ==============================
        // SYSTEM TAB (KPI CARDS)
        // ==============================
        JPanel systemPanel = new JPanel(new BorderLayout(0, 14));
        systemPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel systemLabel = new JLabel("System Overview");
        systemLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        systemPanel.add(systemLabel, BorderLayout.NORTH);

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
        systemPanel.add(kpiWrapper, BorderLayout.CENTER);

        tabbedPane.addTab("System", systemPanel);

        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        return mainPanel;
    }

    private void applyUsersFilter() {
        if (usersSorter == null) {
            return;
        }
        String query = userSearchField != null ? userSearchField.getText().trim() : "";
        String role = userRoleFilter != null && userRoleFilter.getSelectedItem() != null
                ? userRoleFilter.getSelectedItem().toString()
                : "All Roles";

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
        if (ordersSorter == null) {
            return;
        }
        String status = orderStatusFilter != null && orderStatusFilter.getSelectedItem() != null
                ? orderStatusFilter.getSelectedItem().toString()
                : "All Statuses";
        if ("All Statuses".equals(status)) {
            ordersSorter.setRowFilter(null);
        } else {
            ordersSorter.setRowFilter(RowFilter.regexFilter("^" + Pattern.quote(status) + "$", 4));
        }
    }

    @Override
    protected void onDashboard() {
        refreshUsers();
        refreshOrders();
        refreshActiveRiders();
    }

    public void refreshUsers() {
        try {
            Map<String, UserEntry> users = server.getAllUsers();
            setUsers(new ArrayList<>(users.values()));
        } catch (IOException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Failed to load users: " + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public void refreshOrders() {
        try {
            Map<String, UserEntry> users = server.getAllUsers();
            List<OrderEntry> orders = server.getAllOrders();
            setOrders(orders, UiComponents.buildUserDisplayMap(users));
        } catch (IOException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Failed to load orders: " + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public void setUsers(List<UserEntry> users) {
        usersTableModel.setRowCount(0);
        int merchants = 0;
        for (UserEntry entry : users) {
            if (entry == null) {
                continue;
            }
            if (entry.role == Actor.Role.MERCHANT) {
                merchants++;
            }
            usersTableModel.addRow(new Object[]{
                    entry.uuid,
                    entry.username,
                    entry.role != null ? entry.role.name() : "UNKNOWN"
            });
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
            if (entry.status != Order.Status.CANCELLED) {
                revenue += total;
            }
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
        if (viewRow < 0) {
            return null;
        }
        int modelRow = ordersTable.convertRowIndexToModel(viewRow);
        if (modelRow < 0 || modelRow >= loadedOrders.size()) {
            return null;
        }
        return loadedOrders.get(modelRow);
    }

    public Map<Long, String> getLoadedUserNames() {
        return loadedUserNames;
    }

    public void refreshActiveRiders() {
        try {
            int count = server.getActiveRiders().size();
            activeRidersLabel.setText(String.valueOf(count));
        } catch (IOException e) {
            System.err.println("Failed to retrieve active riders: " + e.getMessage());
        }
    }

    public void startRiderRefreshTimer() {
        if (riderRefreshTimer == null) {
            riderRefreshTimer = new Timer(3000, e -> refreshActiveRiders());
            riderRefreshTimer.setInitialDelay(3000);
        }
        if (!riderRefreshTimer.isRunning()) {
            riderRefreshTimer.start();
        }
    }

    public void stopRiderRefreshTimer() {
        if (riderRefreshTimer != null) {
            riderRefreshTimer.stop();
        }
    }

    public void setSystemStats(int totalUsers, int totalOrders, int activeMerchants) {
        totalUsersLabel.setText(String.valueOf(totalUsers));
        totalOrdersLabel.setText(String.valueOf(totalOrders));
        activeMerchantsLabel.setText(String.valueOf(activeMerchants));
    }

    public JButton getRefreshUsersButton() {
        return refreshUsersButton;
    }

    public JButton getRefreshOrdersButton() {
        return refreshOrdersButton;
    }

    public JButton getViewOrderDetailsButton() {
        return viewOrderDetailsButton;
    }
}

package morsel.view;

import morsel.model.actors.Merchant;
import morsel.model.data.MenuItem;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Merchant dashboard panel for managing restaurant operations.
 */
public class MerchantDashboardPanel extends BaseDashboardPanel {

    private JTable ordersTable;
    private DefaultTableModel ordersTableModel;
    private JButton viewOrderDetailsButton;
    private JButton markPreparingButton;
    private JButton readyForPickupButton;
    private JButton cancelOrderButton;

    private JTable menuTable;
    private DefaultTableModel menuTableModel;
    private JLabel totalOrdersKpiLabel;
    private JLabel activeOrdersKpiLabel;
    private JLabel completedOrdersKpiLabel;
    private JLabel cancelledOrdersKpiLabel;
    private JLabel revenueKpiLabel;

    private JButton refreshButton;
    private JButton addItemButton;
    private JButton editItemButton;
    private JButton removeItemButton;
    private final Merchant merchant;

    public MerchantDashboardPanel(Merchant merchant, Runnable onLogout, Runnable onProfile) {
        super(merchant, onLogout, onProfile);
        this.merchant = merchant;
    }

    @Override
    protected String getDashboardTitle() {
        return "Merchant Dashboard";
    }

    @Override
    protected JPanel createMainContent() {
        JPanel mainPanel = new JPanel(new BorderLayout());

        // Header with refresh button
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));

        refreshButton = new JButton("Refresh");
        headerPanel.add(refreshButton, BorderLayout.EAST);

        mainPanel.add(headerPanel, BorderLayout.NORTH);

        // Content tabs
        JTabbedPane tabbedPane = new JTabbedPane();

        // Orders tab
        JPanel ordersPanel = new JPanel(new BorderLayout(0, 10));
        ordersPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel ordersLabel = new JLabel("Incoming & Active Orders");
        ordersLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        ordersPanel.add(ordersLabel, BorderLayout.NORTH);

        String[] orderColumns = {"Order ID", "Customer", "Status", "Items", "Total"};
        ordersTableModel = new DefaultTableModel(orderColumns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        ordersTable = new JTable(ordersTableModel);
        ordersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ordersTable.setRowHeight(32);
        ordersTable.getColumnModel().getColumn(2).setCellRenderer(UiComponents.createStatusBadgeRenderer());
        ordersPanel.add(new JScrollPane(ordersTable), BorderLayout.CENTER);

        JPanel orderActionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        viewOrderDetailsButton = new JButton("View Order Items");
        markPreparingButton = new JButton("Mark Preparing");
        readyForPickupButton = new JButton("Ready (Assign Rider)");
        cancelOrderButton = new JButton("Cancel Order");
        orderActionPanel.add(viewOrderDetailsButton);
        orderActionPanel.add(markPreparingButton);
        orderActionPanel.add(readyForPickupButton);
        orderActionPanel.add(cancelOrderButton);
        ordersPanel.add(orderActionPanel, BorderLayout.SOUTH);

        tabbedPane.addTab("Orders", ordersPanel);

        // Menu tab
        JPanel menuPanel = new JPanel(new BorderLayout(0, 10));
        menuPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel menuLabel = new JLabel("Your Menu Items");
        menuLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        menuPanel.add(menuLabel, BorderLayout.NORTH);

        String[] columnNames = {"Image", "Name", "Description", "Price", "Category"};
        menuTableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }

            @Override
            public Class<?> getColumnClass(int column) {
                return column == 0 ? ImageIcon.class : Object.class;
            }
        };
        menuTable = new JTable(menuTableModel);
        menuTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        menuTable.setRowHeight(60);
        menuTable.getColumnModel().getColumn(0).setPreferredWidth(70);
        menuTable.getColumnModel().getColumn(0).setMaxWidth(84);
        menuPanel.add(new JScrollPane(menuTable), BorderLayout.CENTER);

        JPanel menuButtonPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addItemButton = new JButton("Add Menu Item");
        editItemButton = new JButton("Edit Menu Item");
        removeItemButton = new JButton("Remove Menu Item");

        menuButtonPanel.add(addItemButton);
        menuButtonPanel.add(editItemButton);
        menuButtonPanel.add(removeItemButton);
        menuPanel.add(menuButtonPanel, BorderLayout.SOUTH);

        tabbedPane.addTab("Menu Management", menuPanel);

        // Analytics tab (KPI summary cards)
        JPanel analyticsPanel = new JPanel(new BorderLayout(0, 14));
        analyticsPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel analyticsLabel = new JLabel("Sales Analytics");
        analyticsLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        analyticsPanel.add(analyticsLabel, BorderLayout.NORTH);

        JPanel kpiGrid = new JPanel(new GridLayout(2, 3, 16, 16));
        kpiGrid.setOpaque(false);

        totalOrdersKpiLabel = new JLabel("0");
        activeOrdersKpiLabel = new JLabel("0");
        completedOrdersKpiLabel = new JLabel("0");
        cancelledOrdersKpiLabel = new JLabel("0");
        revenueKpiLabel = new JLabel("$0.00");

        kpiGrid.add(UiComponents.createKpiCard("Total Orders", totalOrdersKpiLabel));
        kpiGrid.add(UiComponents.createKpiCard("Active Orders", activeOrdersKpiLabel));
        kpiGrid.add(UiComponents.createKpiCard("Completed Orders", completedOrdersKpiLabel));
        kpiGrid.add(UiComponents.createKpiCard("Cancelled Orders", cancelledOrdersKpiLabel));
        kpiGrid.add(UiComponents.createKpiCard("Total Revenue", revenueKpiLabel));

        JPanel kpiWrapper = new JPanel(new BorderLayout());
        kpiWrapper.setOpaque(false);
        kpiWrapper.add(kpiGrid, BorderLayout.NORTH);
        analyticsPanel.add(kpiWrapper, BorderLayout.CENTER);

        tabbedPane.addTab("Analytics", analyticsPanel);

        mainPanel.add(tabbedPane, BorderLayout.CENTER);

        return mainPanel;
    }

    @Override
    protected void onDashboard() {
        // Handled by controller refresh
    }

    public void setOrders(List<OrderEntry> orders) {
        setOrders(orders, Collections.emptyMap());
    }

    public void setOrders(List<OrderEntry> orders, Map<Long, String> userNames) {
        ordersTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            int itemCount = (entry.order != null && entry.order.items != null)
                    ? entry.order.items.stream().mapToInt(i -> i.quantity).sum()
                    : 0;
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            ordersTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.customerId, userNames),
                    entry.status != null ? entry.status.name() : "UNKNOWN",
                    itemCount + " item(s)",
                    String.format("$%.2f", total)
            });
        }
    }

    public void setAnalyticsMetrics(
            int totalOrders,
            long activeOrders,
            long completedOrders,
            long cancelledOrders,
            double totalRevenue
    ) {
        totalOrdersKpiLabel.setText(String.valueOf(totalOrders));
        activeOrdersKpiLabel.setText(String.valueOf(activeOrders));
        completedOrdersKpiLabel.setText(String.valueOf(completedOrders));
        cancelledOrdersKpiLabel.setText(String.valueOf(cancelledOrders));
        revenueKpiLabel.setText(String.format("$%.2f", totalRevenue));
    }

    public void setMenuItems(List<MenuItem> items) {
        menuTableModel.setRowCount(0);
        for (MenuItem item : items) {
            Object[] rowData = {
                    ImageUtils.loadThumbnail(item.getImagePath(), 48, 48),
                    item.getName(),
                    item.getDescription(),
                    String.format("$%.2f", item.getPrice()),
                    item.getCategory()
            };
            menuTableModel.addRow(rowData);
        }
    }

    public void addMenuItem(MenuItem item) {
        Object[] rowData = {
                ImageUtils.loadThumbnail(item.getImagePath(), 48, 48),
                item.getName(),
                item.getDescription(),
                String.format("$%.2f", item.getPrice()),
                item.getCategory()
        };
        menuTableModel.addRow(rowData);
    }

    public void removeMenuItem(int row) {
        if (row >= 0 && row < menuTableModel.getRowCount()) {
            menuTableModel.removeRow(row);
        }
    }

    public void updateMenuItem(int row, MenuItem item) {
        if (row >= 0 && row < menuTableModel.getRowCount()) {
            menuTableModel.setValueAt(ImageUtils.loadThumbnail(item.getImagePath(), 48, 48), row, 0);
            menuTableModel.setValueAt(item.getName(), row, 1);
            menuTableModel.setValueAt(item.getDescription(), row, 2);
            menuTableModel.setValueAt(String.format("$%.2f", item.getPrice()), row, 3);
            menuTableModel.setValueAt(item.getCategory(), row, 4);
        }
    }

    public int getSelectedOrderRow() {
        return ordersTable.getSelectedRow();
    }

    public int getSelectedMenuItemRow() {
        return menuTable.getSelectedRow();
    }

    public Merchant getMerchant() {
        return merchant;
    }

    public JButton getRefreshButton() {
        return refreshButton;
    }

    public JButton getViewOrderDetailsButton() {
        return viewOrderDetailsButton;
    }

    public JButton getAddItemButton() {
        return addItemButton;
    }

    public JButton getEditItemButton() {
        return editItemButton;
    }

    public JButton getRemoveItemButton() {
        return removeItemButton;
    }

    public JButton getMarkPreparingButton() {
        return markPreparingButton;
    }

    public JButton getReadyForPickupButton() {
        return readyForPickupButton;
    }

    public JButton getCancelOrderButton() {
        return cancelOrderButton;
    }
}

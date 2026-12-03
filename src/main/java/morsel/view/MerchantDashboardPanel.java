package morsel.view;

import morsel.model.actors.Merchant;
import morsel.model.data.MenuItem;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/**
 * Merchant dashboard panel for managing restaurant operations.
 */
public class MerchantDashboardPanel extends BaseDashboardPanel {

    private JTable ordersTable;
    private DefaultTableModel ordersTableModel;
    private JButton markPreparingButton;
    private JButton readyForPickupButton;
    private JButton cancelOrderButton;

    private JTable menuTable;
    private DefaultTableModel menuTableModel;
    private JTextArea analyticsTextArea;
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
        JPanel ordersPanel = new JPanel(new BorderLayout());
        ordersPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel ordersLabel = new JLabel("Incoming & Active Orders");
        ordersLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        ordersPanel.add(ordersLabel, BorderLayout.NORTH);

        String[] orderColumns = {"Order ID", "Customer ID", "Status", "Total"};
        ordersTableModel = new DefaultTableModel(orderColumns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        ordersTable = new JTable(ordersTableModel);
        ordersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ordersPanel.add(new JScrollPane(ordersTable), BorderLayout.CENTER);

        JPanel orderActionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        markPreparingButton = new JButton("Mark Preparing");
        readyForPickupButton = new JButton("Ready (Assign Rider)");
        cancelOrderButton = new JButton("Cancel Order");
        orderActionPanel.add(markPreparingButton);
        orderActionPanel.add(readyForPickupButton);
        orderActionPanel.add(cancelOrderButton);
        ordersPanel.add(orderActionPanel, BorderLayout.SOUTH);

        tabbedPane.addTab("Orders", ordersPanel);

        // Menu tab
        JPanel menuPanel = new JPanel(new BorderLayout());
        menuPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel menuLabel = new JLabel("Your Menu Items");
        menuLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        menuPanel.add(menuLabel, BorderLayout.NORTH);

        String[] columnNames = {"Name", "Description", "Price", "Category"};
        menuTableModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        menuTable = new JTable(menuTableModel);
        menuTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        menuTable.setFont(new Font("Segoe UI", Font.PLAIN, 12));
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

        // Analytics tab
        JPanel analyticsPanel = new JPanel(new BorderLayout());
        analyticsPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel analyticsLabel = new JLabel("Sales Analytics");
        analyticsLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        analyticsPanel.add(analyticsLabel, BorderLayout.NORTH);

        analyticsTextArea = new JTextArea();
        analyticsTextArea.setEditable(false);
        analyticsTextArea.setFont(new Font("Consolas", Font.PLAIN, 12));
        analyticsPanel.add(new JScrollPane(analyticsTextArea), BorderLayout.CENTER);

        tabbedPane.addTab("Analytics", analyticsPanel);

        mainPanel.add(tabbedPane, BorderLayout.CENTER);

        return mainPanel;
    }

    @Override
    protected void onDashboard() {
        // Handled by controller refresh
    }

    public void setOrders(List<OrderEntry> orders) {
        ordersTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            ordersTableModel.addRow(new Object[]{
                "#" + entry.orderId,
                entry.customerId,
                entry.status != null ? entry.status.name() : "UNKNOWN",
                String.format("$%.2f", total)
            });
        }
    }

    public void setAnalyticsText(String text) {
        analyticsTextArea.setText(text);
    }

    public void setMenuItems(List<MenuItem> items) {
        menuTableModel.setRowCount(0);
        for (MenuItem item : items) {
            Object[] rowData = {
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
            menuTableModel.setValueAt(item.getName(), row, 0);
            menuTableModel.setValueAt(item.getDescription(), row, 1);
            menuTableModel.setValueAt(String.format("$%.2f", item.getPrice()), row, 2);
            menuTableModel.setValueAt(item.getCategory(), row, 3);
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

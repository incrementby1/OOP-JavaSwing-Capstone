package morsel.view;

import morsel.model.actors.Customer;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.List;

/**
 * Customer dashboard panel for viewing and managing orders, browsing menus, and checkout.
 */
public class CustomerDashboardPanel extends BaseDashboardPanel {

    private JTabbedPane tabbedPane;
    private JTable ordersTable;
    private DefaultTableModel ordersTableModel;
    private JTable menuTable;
    private DefaultTableModel menuTableModel;
    private JTable cartTable;
    private DefaultTableModel cartTableModel;
    private JLabel cartTotalLabel;

    private JButton refreshButton;
    private JButton searchButton;
    private JTextField searchField;
    private JButton addToCartButton;
    private JButton removeFromCartButton;
    private JButton clearCartButton;
    private JButton checkoutButton;
    private JButton cancelOrderButton;
    private JButton confirmReceivedButton;

    public CustomerDashboardPanel(Customer customer, Runnable onLogout, Runnable onProfile) {
        super(customer, onLogout, onProfile);
    }

    @Override
    protected String getDashboardTitle() {
        return "Customer Dashboard";
    }

    @Override
    protected JPanel createMainContent() {
        JPanel mainPanel = new JPanel(new BorderLayout());

        // Search panel
        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        searchPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 15, 0));

        searchField = new JTextField(20);
        searchButton = new JButton("Search Menu");
        refreshButton = new JButton("Refresh");

        searchPanel.add(new JLabel("Search:"));
        searchPanel.add(searchField);
        searchPanel.add(searchButton);
        searchPanel.add(refreshButton);

        mainPanel.add(searchPanel, BorderLayout.NORTH);

        // Content tabs
        tabbedPane = new JTabbedPane();

        // Orders tab
        JPanel ordersPanel = new JPanel(new BorderLayout());
        ordersPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel ordersLabel = new JLabel("Your Orders");
        ordersLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        ordersPanel.add(ordersLabel, BorderLayout.NORTH);

        String[] orderCols = {"Order ID", "Status", "Items", "Total"};
        ordersTableModel = new DefaultTableModel(orderCols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        ordersTable = new JTable(ordersTableModel);
        ordersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        ordersPanel.add(new JScrollPane(ordersTable), BorderLayout.CENTER);

        JPanel orderActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        cancelOrderButton = new JButton("Cancel Order");
        confirmReceivedButton = new JButton("Confirm Received");
        orderActions.add(cancelOrderButton);
        orderActions.add(confirmReceivedButton);
        ordersPanel.add(orderActions, BorderLayout.SOUTH);

        tabbedPane.addTab("Orders", ordersPanel);

        // Menu tab
        JPanel menuPanel = new JPanel(new BorderLayout());
        menuPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel menuLabel = new JLabel("Available Menu Items");
        menuLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        menuPanel.add(menuLabel, BorderLayout.NORTH);

        String[] menuCols = {"Name", "Description", "Price", "Category"};
        menuTableModel = new DefaultTableModel(menuCols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        menuTable = new JTable(menuTableModel);
        menuTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        menuPanel.add(new JScrollPane(menuTable), BorderLayout.CENTER);

        JPanel menuActions = new JPanel(new FlowLayout(FlowLayout.LEFT));
        addToCartButton = new JButton("Add to Cart");
        menuActions.add(addToCartButton);
        menuPanel.add(menuActions, BorderLayout.SOUTH);

        tabbedPane.addTab("Menu", menuPanel);

        // Cart tab
        JPanel cartPanel = new JPanel(new BorderLayout());
        cartPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel cartLabel = new JLabel("Your Cart");
        cartLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        cartPanel.add(cartLabel, BorderLayout.NORTH);

        String[] cartCols = {"Item", "Unit Price", "Qty", "Subtotal"};
        cartTableModel = new DefaultTableModel(cartCols, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        cartTable = new JTable(cartTableModel);
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        cartPanel.add(new JScrollPane(cartTable), BorderLayout.CENTER);

        JPanel cartBottomPanel = new JPanel(new BorderLayout());
        cartTotalLabel = new JLabel("Total: $0.00");
        cartTotalLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        cartBottomPanel.add(cartTotalLabel, BorderLayout.WEST);

        JPanel cartButtonPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        removeFromCartButton = new JButton("Remove Selected");
        clearCartButton = new JButton("Clear Cart");
        checkoutButton = new JButton("Checkout");
        cartButtonPanel.add(removeFromCartButton);
        cartButtonPanel.add(clearCartButton);
        cartButtonPanel.add(checkoutButton);
        cartBottomPanel.add(cartButtonPanel, BorderLayout.EAST);

        cartPanel.add(cartBottomPanel, BorderLayout.SOUTH);

        tabbedPane.addTab("Cart", cartPanel);

        mainPanel.add(tabbedPane, BorderLayout.CENTER);

        return mainPanel;
    }

    @Override
    protected void onDashboard() {
        tabbedPane.setSelectedIndex(0);
    }

    public void setOrders(List<OrderEntry> orders) {
        ordersTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            int itemCount = (entry.order != null && entry.order.items != null)
                ? entry.order.items.stream().mapToInt(i -> i.quantity).sum()
                : 0;
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            ordersTableModel.addRow(new Object[]{
                "#" + entry.orderId,
                entry.status != null ? entry.status.name() : "UNKNOWN",
                itemCount + " item(s)",
                String.format("$%.2f", total)
            });
        }
    }

    public void setMenuItems(List<MenuItem> items) {
        menuTableModel.setRowCount(0);
        for (MenuItem item : items) {
            menuTableModel.addRow(new Object[]{
                item.getName(),
                item.getDescription(),
                String.format("$%.2f", item.getPrice()),
                item.getCategory()
            });
        }
    }

    public void setCartItems(List<Order.LineItem> items, double total) {
        cartTableModel.setRowCount(0);
        for (Order.LineItem item : items) {
            cartTableModel.addRow(new Object[]{
                item.name,
                String.format("$%.2f", item.unitPrice),
                item.quantity,
                String.format("$%.2f", item.subtotal())
            });
        }
        cartTotalLabel.setText(String.format("Total: $%.2f", total));
    }

    public void showMenuTab() {
        tabbedPane.setSelectedIndex(1);
    }

    public void showOrdersTab() {
        tabbedPane.setSelectedIndex(0);
    }

    public int getSelectedOrderRow() {
        return ordersTable.getSelectedRow();
    }

    public int getSelectedMenuRow() {
        return menuTable.getSelectedRow();
    }

    public int getSelectedCartRow() {
        return cartTable.getSelectedRow();
    }

    public JButton getRefreshButton() {
        return refreshButton;
    }

    public JButton getSearchButton() {
        return searchButton;
    }

    public JButton getAddToCartButton() {
        return addToCartButton;
    }

    public JButton getRemoveFromCartButton() {
        return removeFromCartButton;
    }

    public JButton getClearCartButton() {
        return clearCartButton;
    }

    public JButton getCheckoutButton() {
        return checkoutButton;
    }

    public JButton getCancelOrderButton() {
        return cancelOrderButton;
    }

    public JButton getConfirmReceivedButton() {
        return confirmReceivedButton;
    }

    public String getSearchQuery() {
        return searchField.getText().trim();
    }
}

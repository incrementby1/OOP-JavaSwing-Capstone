package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;
import morsel.model.actors.Customer;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Customer dashboard panel built with UiBuilder for orders, menu browsing, and cart checkout.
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
    private JButton clearSearchButton;
    private JTextField searchField;
    private JComboBox<String> categoryFilter;

    private JButton addToCartButton;
    private JButton removeFromCartButton;
    private JButton decreaseCartQuantityButton;
    private JButton increaseCartQuantityButton;
    private JButton clearCartButton;
    private JButton checkoutButton;
    private JButton cancelOrderButton;
    private JButton confirmReceivedButton;
    private JButton viewOrderDetailsButton;
    private JSpinner quantitySpinner;

    private List<MenuItem> displayedMenuItems = new ArrayList<>();

    public CustomerDashboardPanel(Customer customer, Runnable onLogout, Runnable onProfile) {
        super(customer, onLogout, onProfile);
    }

    @Override
    protected String getDashboardTitle() {
        return "Customer Dashboard";
    }

    @Override
    protected JPanel createMainContent() {
        tabbedPane = new JTabbedPane();

        // Orders Tab
        UiBuilder.TableBundle ordersBundle = UiBuilder.table("Order ID", "Status", "Items", "Total")
                .statusColumn(1)
                .build();
        ordersTable = ordersBundle.table();
        ordersTableModel = ordersBundle.model();

        viewOrderDetailsButton = new JButton("View Details");
        cancelOrderButton = new JButton("Cancel Order");
        confirmReceivedButton = new JButton("Confirm Received");
        tabbedPane.addTab("Orders", UiBuilder.tabSection(
                "Your Orders",
                null,
                ordersBundle.scrollPane(),
                UiBuilder.actionBar(FlowLayout.LEFT, viewOrderDetailsButton, cancelOrderButton, confirmReceivedButton)
        ));

        // Menu Tab
        searchField = new JTextField(16);
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Search dishes, descriptions, or categories");
        searchButton = new JButton("Search");
        clearSearchButton = new JButton("Clear");
        categoryFilter = new JComboBox<>(new String[]{"All Categories"});
        refreshButton = new JButton("Refresh");

        JPanel searchBar = UiBuilder.actionBar(FlowLayout.LEFT,
                new JLabel("Search:"), searchField, searchButton, clearSearchButton,
                new JLabel("Category:"), categoryFilter, refreshButton);

        UiBuilder.TableBundle menuBundle = UiBuilder.table("Image", "Name", "Merchant", "Description", "Price", "Category")
                .columnClass(0, ImageIcon.class)
                .columnWidth(0, 70, 84)
                .rowHeight(60)
                .build();
        menuTable = menuBundle.table();
        menuTableModel = menuBundle.model();

        quantitySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 99, 1));
        addToCartButton = new JButton("Add to Cart");
        tabbedPane.addTab("Menu", UiBuilder.tabSection(
                "Available Menu Items",
                searchBar,
                menuBundle.scrollPane(),
                UiBuilder.actionBar(FlowLayout.LEFT, new JLabel("Quantity:"), quantitySpinner, addToCartButton)
        ));

        // Cart Tab
        UiBuilder.TableBundle cartBundle = UiBuilder.table("Item", "Unit Price", "Qty", "Subtotal").build();
        cartTable = cartBundle.table();
        cartTableModel = cartBundle.model();

        cartTotalLabel = new JLabel("Total: $0.00");
        cartTotalLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        decreaseCartQuantityButton = new JButton("-");
        increaseCartQuantityButton = new JButton("+");
        removeFromCartButton = new JButton("Remove");
        clearCartButton = new JButton("Clear Cart");
        checkoutButton = new JButton("Checkout");

        JPanel cartFooter = new JPanel(new BorderLayout());
        cartFooter.setOpaque(false);
        cartFooter.add(cartTotalLabel, BorderLayout.WEST);
        cartFooter.add(UiBuilder.actionBar(FlowLayout.RIGHT,
                decreaseCartQuantityButton, increaseCartQuantityButton, removeFromCartButton, clearCartButton, checkoutButton),
                BorderLayout.EAST);

        tabbedPane.addTab("Cart (0)", UiBuilder.tabSection("Your Cart", null, cartBundle.scrollPane(), cartFooter));

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        return mainPanel;
    }

    public void setOrders(List<OrderEntry> orders) {
        ordersTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            int itemCount = (entry.order != null && entry.order.items != null)
                    ? entry.order.items.stream().mapToInt(item -> item.quantity).sum()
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
        setMenuItems(items, Collections.emptyMap());
    }

    public void setMenuItems(List<MenuItem> items, Map<Long, String> merchantNames) {
        menuTableModel.setRowCount(0);
        displayedMenuItems = new ArrayList<>(items);
        for (MenuItem item : displayedMenuItems) {
            menuTableModel.addRow(new Object[]{
                    ImageUtils.loadThumbnail(item.getImagePath(), 48, 48),
                    item.getName(),
                    UiComponents.formatUserReference(item.getMerchantId(), merchantNames),
                    item.getDescription(),
                    String.format("$%.2f", item.getPrice()),
                    item.getCategory()
            });
        }
    }

    public void setCartItems(List<Order.LineItem> items, double total) {
        cartTableModel.setRowCount(0);
        int totalQty = 0;
        for (Order.LineItem item : items) {
            totalQty += item.quantity;
            cartTableModel.addRow(new Object[]{
                    item.name,
                    String.format("$%.2f", item.unitPrice),
                    item.quantity,
                    String.format("$%.2f", item.subtotal())
            });
        }
        cartTotalLabel.setText(String.format("Total: $%.2f", total));
        for (int i = 0; i < tabbedPane.getTabCount(); i++) {
            if (tabbedPane.getTitleAt(i).startsWith("Cart")) {
                tabbedPane.setTitleAt(i, "Cart (" + totalQty + ")");
                break;
            }
        }
    }

    public void setCategoryOptions(List<String> categories) {
        String selected = getSelectedCategory();
        categoryFilter.removeAllItems();
        categoryFilter.addItem("All Categories");
        for (String category : categories) {
            if (category != null && !category.isBlank()) {
                categoryFilter.addItem(category);
            }
        }
        categoryFilter.setSelectedItem(selected);
        if (categoryFilter.getSelectedIndex() < 0) {
            categoryFilter.setSelectedIndex(0);
        }
    }

    public String getSelectedCategory() {
        Object selected = categoryFilter.getSelectedItem();
        return selected == null ? "All Categories" : selected.toString();
    }

    public void showMenuTab() { tabbedPane.setSelectedIndex(1); }
    public void showOrdersTab() { tabbedPane.setSelectedIndex(0); }
    public int getSelectedOrderRow() { return ordersTable.getSelectedRow(); }
    public int getSelectedMenuRow() { return menuTable.getSelectedRow(); }
    public int getSelectedCartRow() { return cartTable.getSelectedRow(); }

    public MenuItem getSelectedMenuItem() {
        int row = menuTable.getSelectedRow();
        return (row >= 0 && row < displayedMenuItems.size()) ? displayedMenuItems.get(row) : null;
    }

    public int getSelectedQuantity() { return (Integer) quantitySpinner.getValue(); }
    public void clearSearchField() { searchField.setText(""); }
    public void showOrderDetails(OrderEntry entry, Map<Long, String> userNames) {
        UiComponents.showOrderDetailsDialog(this, entry, userNames);
    }

    public JTextField getSearchField() { return searchField; }
    public JButton getRefreshButton() { return refreshButton; }
    public JButton getSearchButton() { return searchButton; }
    public JButton getClearSearchButton() { return clearSearchButton; }
    public JComboBox<String> getCategoryFilter() { return categoryFilter; }
    public JButton getAddToCartButton() { return addToCartButton; }
    public JButton getRemoveFromCartButton() { return removeFromCartButton; }
    public JButton getDecreaseCartQuantityButton() { return decreaseCartQuantityButton; }
    public JButton getIncreaseCartQuantityButton() { return increaseCartQuantityButton; }
    public JButton getClearCartButton() { return clearCartButton; }
    public JButton getCheckoutButton() { return checkoutButton; }
    public JButton getCancelOrderButton() { return cancelOrderButton; }
    public JButton getConfirmReceivedButton() { return confirmReceivedButton; }
    public JButton getViewOrderDetailsButton() { return viewOrderDetailsButton; }
    public String getSearchQuery() { return searchField.getText().trim(); }

    @Override
    protected void onDashboard() {
        tabbedPane.setSelectedIndex(0);
    }
}

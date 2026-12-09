package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;
import morsel.model.actors.Customer;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.service.InputValidator;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Customer dashboard panel aligned to Stitch wireframes for orders, menu browsing, and cart checkout.
 */
public class CustomerDashboardPanel extends BaseDashboardPanel {

    private UiBuilder.SegmentedTabs tabbedPane;
    private JTable ordersTable;
    private DefaultTableModel ordersTableModel;
    private JLabel ordersCountLabel;
    private JLabel ordersTotalKpiLabel;
    private JLabel ordersInProgressKpiLabel;
    private JLabel ordersCompletedKpiLabel;

    private JTable menuTable;
    private DefaultTableModel menuTableModel;
    private JLabel menuCountLabel;
    private JTable cartTable;
    private DefaultTableModel cartTableModel;
    private JLabel cartTotalLabel;
    private JLabel cartCountLabel;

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
    private JFormattedTextField quantityField;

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
        tabbedPane = UiBuilder.segmentedTabs();

        // Orders Tab
        ordersTotalKpiLabel = new JLabel("0");
        ordersInProgressKpiLabel = new JLabel("0");
        ordersCompletedKpiLabel = new JLabel("0");
        JPanel ordersKpiStrip = UiComponents.createKpiStrip(
                UiComponents.createKpiCard("My Orders", ordersTotalKpiLabel),
                UiComponents.createKpiCard("In Progress", ordersInProgressKpiLabel),
                UiComponents.createKpiCard("Delivered / Received", ordersCompletedKpiLabel)
        );

        viewOrderDetailsButton = new JButton("View Details");
        cancelOrderButton = new JButton("Cancel Order");
        confirmReceivedButton = UiComponents.stylePrimaryButton(new JButton("Confirm Received"));
        JPanel ordersToolbar = UiBuilder.toolbarCard(
                UiBuilder.actionBar(FlowLayout.LEFT, viewOrderDetailsButton, cancelOrderButton, confirmReceivedButton),
                null
        );

        UiBuilder.TableBundle ordersBundle = UiBuilder.table("Order ID", "Status", "Items", "Total")
                .statusColumn(1)
                .build();
        ordersTable = ordersBundle.table();
        ordersTableModel = ordersBundle.model();
        ordersTable.getColumnModel().getColumn(3).setMinWidth(115);
        ordersTable.getColumnModel().getColumn(3).setPreferredWidth(135);
        ordersCountLabel = new JLabel("Showing 0 orders");

        tabbedPane.addTab("Orders", UiBuilder.tabSection(
                "Your Orders",
                ordersKpiStrip,
                ordersToolbar,
                UiBuilder.tableCard(ordersBundle, ordersCountLabel, null),
                null
        ));

        // Menu Tab
        searchField = new JTextField(18);
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Search dishes, descriptions, or categories");
        searchButton = UiComponents.stylePrimaryButton(new JButton("Search", UiIcons.of(UiIcons.Kind.SEARCH)));
        searchButton.setIconTextGap(8);
        clearSearchButton = new JButton("Clear");
        categoryFilter = new JComboBox<>(new String[]{"All Categories"});
        refreshButton = new JButton("Refresh", UiIcons.of(UiIcons.Kind.REFRESH));
        refreshButton.setIconTextGap(8);

        JPanel menuToolbar = UiBuilder.toolbarCard(
                UiBuilder.actionBar(FlowLayout.LEFT, new JLabel("Search:"), searchField, searchButton, clearSearchButton,
                        new JLabel("Category:"), categoryFilter),
                UiBuilder.actionBar(FlowLayout.RIGHT, refreshButton)
        );

        UiBuilder.TableBundle menuBundle = UiBuilder.table("Image", "Name", "Merchant", "Description", "Price", "Category")
                .columnClass(0, ImageIcon.class)
                .columnWidth(0, 70, 84)
                .rowHeight(60)
                .build();
        menuTable = menuBundle.table();
        menuTableModel = menuBundle.model();
        menuTable.getColumnModel().getColumn(4).setMinWidth(110);
        menuTable.getColumnModel().getColumn(4).setPreferredWidth(130);
        menuCountLabel = new JLabel("Showing 0 dishes");

        quantitySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 99, 1));
        quantityField = ((JSpinner.DefaultEditor) quantitySpinner.getEditor()).getTextField();
        quantityField.setFocusLostBehavior(JFormattedTextField.PERSIST);
        quantityField.setFormatterFactory(new JFormattedTextField.AbstractFormatterFactory() {
            @Override
            public JFormattedTextField.AbstractFormatter getFormatter(JFormattedTextField tf) {
                return new JFormattedTextField.AbstractFormatter() {
                    @Override
                    public Object stringToValue(String text) throws ParseException {
                        try {
                            return InputValidator.parseAndValidateQuantity(text);
                        } catch (IllegalArgumentException ex) {
                            throw new ParseException(ex.getMessage(), 0);
                        }
                    }

                    @Override
                    public String valueToString(Object value) {
                        return value == null ? "1" : value.toString();
                    }
                };
            }
        });
        addToCartButton = UiComponents.stylePrimaryButton(new JButton("Add to Cart"));
        JPanel menuFooterBar = UiBuilder.actionBar(FlowLayout.RIGHT, new JLabel("Quantity:"), quantitySpinner, addToCartButton);

        tabbedPane.addTab("Menu", UiBuilder.tabSection(
                "Available Menu Items",
                null,
                menuToolbar,
                UiBuilder.tableCard(menuBundle, menuCountLabel, menuFooterBar),
                null
        ));

        // Cart Tab
        UiBuilder.TableBundle cartBundle = UiBuilder.table("Item", "Unit Price", "Qty", "Subtotal").build();
        cartTable = cartBundle.table();
        cartTableModel = cartBundle.model();
        cartTable.getColumnModel().getColumn(1).setMinWidth(115);
        cartTable.getColumnModel().getColumn(1).setPreferredWidth(135);
        cartTable.getColumnModel().getColumn(3).setMinWidth(115);
        cartTable.getColumnModel().getColumn(3).setPreferredWidth(135);
        cartCountLabel = new JLabel("0 item(s) in cart");

        cartTotalLabel = new JLabel("Total: $0.00");
        cartTotalLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        decreaseCartQuantityButton = new JButton("-");
        increaseCartQuantityButton = new JButton("+");
        removeFromCartButton = new JButton("Remove");
        clearCartButton = new JButton("Clear Cart");
        checkoutButton = UiComponents.stylePrimaryButton(new JButton("Checkout"));

        JPanel cartToolbar = UiBuilder.toolbarCard(
                UiBuilder.actionBar(FlowLayout.LEFT, cartTotalLabel),
                UiBuilder.actionBar(FlowLayout.RIGHT,
                        decreaseCartQuantityButton, increaseCartQuantityButton, removeFromCartButton, clearCartButton, checkoutButton)
        );

        tabbedPane.addTab("Cart (0)", UiBuilder.tabSection(
                "Your Cart",
                null,
                null,
                UiBuilder.tableCard(cartBundle, cartCountLabel, null),
                cartToolbar
        ));

        return tabbedPane;
    }

    public void setOrders(List<OrderEntry> orders) {
        List<Object[]> candidateRows = new ArrayList<>(orders.size());
        int inProgress = 0;
        int completed = 0;
        for (OrderEntry entry : orders) {
            int itemCount = (entry.order != null && entry.order.items != null)
                    ? entry.order.items.stream().mapToInt(item -> item.quantity).sum()
                    : 0;
            BigDecimal total = orderTotalDecimal(entry);
            if (entry.status == Order.Status.DELIVERED || entry.status == Order.Status.RECEIVED) completed++;
            else if (entry.status != Order.Status.CANCELLED) inProgress++;

            candidateRows.add(new Object[]{
                    "#" + entry.orderId,
                    entry.status != null ? entry.status.name() : "UNKNOWN",
                    itemCount + " item(s)",
                    UiComponents.formatCurrency(total)
            });
        }

        if (!rowsEqual(ordersTableModel, candidateRows)) {
            int selectedRow = ordersTable.getSelectedRow();
            Object selectedOrderId = (selectedRow >= 0 && selectedRow < ordersTableModel.getRowCount())
                    ? ordersTableModel.getValueAt(selectedRow, 0)
                    : null;

            ordersTableModel.setRowCount(0);
            for (Object[] row : candidateRows) {
                ordersTableModel.addRow(row);
            }

            if (selectedOrderId != null) {
                for (int r = 0; r < ordersTableModel.getRowCount(); r++) {
                    if (Objects.equals(ordersTableModel.getValueAt(r, 0), selectedOrderId)) {
                        ordersTable.setRowSelectionInterval(r, r);
                        break;
                    }
                }
            }
        }

        ordersTotalKpiLabel.setText(String.valueOf(orders.size()));
        ordersInProgressKpiLabel.setText(String.valueOf(inProgress));
        ordersCompletedKpiLabel.setText(String.valueOf(completed));
        ordersCountLabel.setText("Showing " + orders.size() + " order(s)");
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
                    UiComponents.formatCurrency(item.getPrice()),
                    item.getCategory()
            });
        }
        menuCountLabel.setText("Showing " + displayedMenuItems.size() + " dish(es)");
    }

    public void setCartItems(List<Order.LineItem> items, double total) {
        setCartItems(items, BigDecimal.valueOf(Double.isFinite(total) ? total : 0.0));
    }

    public void setCartItems(List<Order.LineItem> items, BigDecimal total) {
        cartTableModel.setRowCount(0);
        int totalQty = 0;
        for (Order.LineItem item : items) {
            totalQty += item.quantity;
            cartTableModel.addRow(new Object[]{
                    item.name,
                    UiComponents.formatCurrency(item.unitPrice),
                    item.quantity,
                    UiComponents.formatCurrency(item.subtotalDecimal())
            });
        }
        cartTotalLabel.setText("Total: " + UiComponents.formatCurrency(total));
        cartCountLabel.setText(totalQty + " unit(s) across " + items.size() + " line item(s)");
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

    public void selectCartRow(int row) {
        if (row >= 0 && row < cartTableModel.getRowCount()) {
            cartTable.setRowSelectionInterval(row, row);
        }
    }

    public MenuItem getSelectedMenuItem() {
        int row = menuTable.getSelectedRow();
        return (row >= 0 && row < displayedMenuItems.size()) ? displayedMenuItems.get(row) : null;
    }

    public int getSelectedQuantity() {
        String raw = quantityField.getText();
        int qty = InputValidator.parseAndValidateQuantity(raw);
        quantitySpinner.setValue(qty);
        quantityField.setText(String.valueOf(qty));
        return qty;
    }

    public void resetQuantitySpinner() {
        quantitySpinner.setValue(1);
        quantityField.setText("1");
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

    public JTable getOrdersTable() { return ordersTable; }
    public JTable getMenuTable() { return menuTable; }
    public JTable getCartTable() { return cartTable; }
    public JLabel getCartTotalLabel() { return cartTotalLabel; }
    public JSpinner getQuantitySpinner() { return quantitySpinner; }
    public JFormattedTextField getQuantityField() { return quantityField; }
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

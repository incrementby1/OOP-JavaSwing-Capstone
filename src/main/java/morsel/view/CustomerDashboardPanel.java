package morsel.view;

import morsel.model.actors.Customer;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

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

    public CustomerDashboardPanel(
            Customer customer,
            Runnable onLogout,
            Runnable onProfile
    ) {
        super(customer, onLogout, onProfile);
    }

    @Override
    protected String getDashboardTitle() {
        return "Customer Dashboard";
    }

    @Override
    protected JPanel createMainContent() {
        JPanel mainPanel = new JPanel(new BorderLayout());

        tabbedPane = new JTabbedPane();

        // ORDERS TAB
        JPanel ordersPanel = new JPanel(new BorderLayout(10, 10));
        ordersPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel ordersLabel = new JLabel("Your Orders");
        ordersLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        ordersPanel.add(ordersLabel, BorderLayout.NORTH);

        String[] orderColumns = {
                "Order ID", "Status", "Items", "Total"
        };

        ordersTableModel = new DefaultTableModel(orderColumns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        ordersTable = new JTable(ordersTableModel);
        ordersTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        ordersPanel.add(
                new JScrollPane(ordersTable),
                BorderLayout.CENTER
        );

        JPanel orderActions = new JPanel(
                new FlowLayout(FlowLayout.LEFT)
        );

        viewOrderDetailsButton = new JButton("View Details");
        cancelOrderButton = new JButton("Cancel Order");
        confirmReceivedButton = new JButton("Confirm Received");

        orderActions.add(viewOrderDetailsButton);
        orderActions.add(cancelOrderButton);
        orderActions.add(confirmReceivedButton);

        ordersPanel.add(orderActions, BorderLayout.SOUTH);

        tabbedPane.addTab("Orders", ordersPanel);

        // MENU TAB
        JPanel menuPanel = new JPanel(new BorderLayout(10, 10));
        menuPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JPanel menuTopPanel = new JPanel(new BorderLayout(5, 5));

        JLabel menuLabel = new JLabel("Available Menu Items");
        menuLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        menuTopPanel.add(menuLabel, BorderLayout.NORTH);

        JPanel searchPanel = new JPanel(
                new FlowLayout(FlowLayout.LEFT)
        );

        searchField = new JTextField(16);
        searchButton = new JButton("Search");
        clearSearchButton = new JButton("Clear");
        refreshButton = new JButton("Refresh");

        categoryFilter = new JComboBox<>();
        categoryFilter.addItem("All Categories");

        searchPanel.add(new JLabel("Search:"));
        searchPanel.add(searchField);
        searchPanel.add(searchButton);
        searchPanel.add(clearSearchButton);
        searchPanel.add(new JLabel("Category:"));
        searchPanel.add(categoryFilter);
        searchPanel.add(refreshButton);

        menuTopPanel.add(searchPanel, BorderLayout.SOUTH);
        menuPanel.add(menuTopPanel, BorderLayout.NORTH);

        String[] menuColumns = {
                "Image", "Name", "Description", "Price", "Category"
        };

        menuTableModel = new DefaultTableModel(menuColumns, 0) {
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
        menuTable.setRowHeight(75);

        menuTable.getColumnModel()
                .getColumn(0)
                .setPreferredWidth(85);

        menuTable.getColumnModel()
                .getColumn(0)
                .setMaxWidth(100);

        menuTable.getColumnModel()
                .getColumn(0)
                .setCellRenderer(new DefaultTableCellRenderer() {
                    @Override
                    public Component getTableCellRendererComponent(
                            JTable table,
                            Object value,
                            boolean isSelected,
                            boolean hasFocus,
                            int row,
                            int column
                    ) {
                        JLabel label = (JLabel) super
                                .getTableCellRendererComponent(
                                        table,
                                        "",
                                        isSelected,
                                        hasFocus,
                                        row,
                                        column
                                );

                        label.setHorizontalAlignment(SwingConstants.CENTER);
                        label.setVerticalAlignment(SwingConstants.CENTER);
                        label.setIcon(
                                value instanceof ImageIcon
                                        ? (ImageIcon) value
                                        : null
                        );

                        return label;
                    }
                });

        menuPanel.add(
                new JScrollPane(menuTable),
                BorderLayout.CENTER
        );

        JPanel menuActions = new JPanel(
                new FlowLayout(FlowLayout.LEFT)
        );

        quantitySpinner = new JSpinner(
                new SpinnerNumberModel(1, 1, 99, 1)
        );

        addToCartButton = new JButton("Add to Cart");

        menuActions.add(new JLabel("Quantity:"));
        menuActions.add(quantitySpinner);
        menuActions.add(addToCartButton);

        menuPanel.add(menuActions, BorderLayout.SOUTH);

        tabbedPane.addTab("Menu", menuPanel);

        // CART TAB
        JPanel cartPanel = new JPanel(new BorderLayout(10, 10));
        cartPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JLabel cartLabel = new JLabel("Your Cart");
        cartLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        cartPanel.add(cartLabel, BorderLayout.NORTH);

        String[] cartColumns = {
                "Item", "Unit Price", "Qty", "Subtotal"
        };

        cartTableModel = new DefaultTableModel(cartColumns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        cartTable = new JTable(cartTableModel);
        cartTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        cartPanel.add(
                new JScrollPane(cartTable),
                BorderLayout.CENTER
        );

        JPanel cartBottomPanel = new JPanel(new BorderLayout());

        cartTotalLabel = new JLabel("Total: $0.00");
        cartTotalLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));

        cartBottomPanel.add(cartTotalLabel, BorderLayout.WEST);

        JPanel cartButtons = new JPanel(
                new FlowLayout(FlowLayout.RIGHT)
        );

        decreaseCartQuantityButton = new JButton("-");
        increaseCartQuantityButton = new JButton("+");
        removeFromCartButton = new JButton("Remove");
        clearCartButton = new JButton("Clear Cart");
        checkoutButton = new JButton("Checkout");

        cartButtons.add(decreaseCartQuantityButton);
        cartButtons.add(increaseCartQuantityButton);
        cartButtons.add(removeFromCartButton);
        cartButtons.add(clearCartButton);
        cartButtons.add(checkoutButton);

        cartBottomPanel.add(cartButtons, BorderLayout.EAST);
        cartPanel.add(cartBottomPanel, BorderLayout.SOUTH);

        tabbedPane.addTab("Cart (0)", cartPanel);

        mainPanel.add(tabbedPane, BorderLayout.CENTER);

        return mainPanel;
    }

    /**
     * Loads menu images from src/main/resources/menu-images.
     */
    private ImageIcon loadMenuImage(String imagePath) {
        if (imagePath == null || imagePath.isBlank()) {
            return null;
        }

        try {
            String cleanPath = imagePath.replace("\\", "/");

            if (cleanPath.startsWith("resources/")) {
                cleanPath = cleanPath.substring("resources/".length());
            }

            if (cleanPath.startsWith("src/main/resources/")) {
                cleanPath = cleanPath.substring(
                        "src/main/resources/".length()
                );
            }

            while (cleanPath.startsWith("/")) {
                cleanPath = cleanPath.substring(1);
            }

            Path resourcesDirectory = Path.of(
                    "src", "main", "resources"
            ).toAbsolutePath().normalize();

            Path imageFile = resourcesDirectory
                    .resolve(cleanPath)
                    .normalize();

            if (!imageFile.startsWith(resourcesDirectory)
                    || !Files.isRegularFile(imageFile)) {
                return null;
            }

            ImageIcon originalIcon = new ImageIcon(imageFile.toString());

            if (originalIcon.getIconWidth() <= 0) {
                return null;
            }

            Image scaledImage = originalIcon.getImage()
                    .getScaledInstance(
                            65,
                            65,
                            Image.SCALE_SMOOTH
                    );

            return new ImageIcon(scaledImage);

        } catch (Exception ex) {
            System.err.println(
                    "Could not load menu image " + imagePath
                            + ": " + ex.getMessage()
            );
            return null;
        }
    }

    public void setOrders(List<OrderEntry> orders) {
        ordersTableModel.setRowCount(0);

        for (OrderEntry entry : orders) {
            int itemCount = 0;
            double total = 0.0;

            if (entry.order != null) {
                total = entry.order.totalPrice;

                if (entry.order.items != null) {
                    itemCount = entry.order.items.stream()
                            .mapToInt(item -> item.quantity)
                            .sum();
                }
            }

            ordersTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    entry.status != null
                            ? entry.status.name()
                            : "UNKNOWN",
                    itemCount + " item(s)",
                    String.format("$%.2f", total)
            });
        }
    }

    public void setMenuItems(List<MenuItem> items) {
        menuTableModel.setRowCount(0);
        displayedMenuItems = new ArrayList<>(items);

        for (MenuItem item : displayedMenuItems) {
            menuTableModel.addRow(new Object[]{
                    loadMenuImage(item.getImagePath()),
                    item.getName(),
                    item.getDescription(),
                    String.format("$%.2f", item.getPrice()),
                    item.getCategory()
            });
        }
    }

    /**
     * Updates the cart table, total, and live Cart (N) tab badge.
     * N represents total units, not distinct product rows.
     */
    public void setCartItems(
            List<Order.LineItem> items,
            double total
    ) {
        cartTableModel.setRowCount(0);

        int totalQuantity = 0;

        for (Order.LineItem item : items) {
            totalQuantity += item.quantity;

            cartTableModel.addRow(new Object[]{
                    item.name,
                    String.format("$%.2f", item.unitPrice),
                    item.quantity,
                    String.format("$%.2f", item.subtotal())
            });
        }

        cartTotalLabel.setText(
                String.format("Total: $%.2f", total)
        );

        int cartTabIndex = tabbedPane.indexOfTab("Cart (0)");

        if (cartTabIndex < 0) {
            for (int i = 0; i < tabbedPane.getTabCount(); i++) {
                String title = tabbedPane.getTitleAt(i);

                if (title.startsWith("Cart")) {
                    cartTabIndex = i;
                    break;
                }
            }
        }

        if (cartTabIndex >= 0) {
            tabbedPane.setTitleAt(
                    cartTabIndex,
                    "Cart (" + totalQuantity + ")"
            );
        }
    }

    public void setCategoryOptions(List<String> categories) {
        String selectedCategory = getSelectedCategory();

        categoryFilter.removeAllItems();
        categoryFilter.addItem("All Categories");

        for (String category : categories) {
            if (category != null && !category.isBlank()) {
                categoryFilter.addItem(category);
            }
        }

        if (selectedCategory != null) {
            categoryFilter.setSelectedItem(selectedCategory);

            if (categoryFilter.getSelectedIndex() < 0) {
                categoryFilter.setSelectedIndex(0);
            }
        }
    }

    public String getSelectedCategory() {
        Object selected = categoryFilter.getSelectedItem();

        return selected == null ? "All Categories" : selected.toString();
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

    public MenuItem getSelectedMenuItem() {
        int row = menuTable.getSelectedRow();

        if (row < 0 || row >= displayedMenuItems.size()) {
            return null;
        }

        return displayedMenuItems.get(row);
    }

    public int getSelectedQuantity() {
        return (Integer) quantitySpinner.getValue();
    }

    public void clearSearchField() {
        searchField.setText("");
    }

    public void showOrderDetails(OrderEntry entry) {
        if (entry == null) {
            return;
        }

        StringBuilder details = new StringBuilder();

        details.append("Order ID: #")
                .append(entry.orderId)
                .append("\n");

        details.append("Status: ")
                .append(entry.status != null
                        ? entry.status.name()
                        : "UNKNOWN")
                .append("\n");

        if (entry.order != null) {
            details.append("Total: $")
                    .append(String.format("%.2f", entry.order.totalPrice))
                    .append("\n\n");

            details.append("Items:\n");

            if (entry.order.items != null) {
                for (Order.LineItem item : entry.order.items) {
                    details.append(item.name)
                            .append(" x ")
                            .append(item.quantity)
                            .append(" — $")
                            .append(String.format("%.2f", item.subtotal()))
                            .append("\n");
                }
            }
        }

        JTextArea detailsArea = new JTextArea(details.toString());
        detailsArea.setEditable(false);
        detailsArea.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        detailsArea.setCaretPosition(0);
        detailsArea.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        JScrollPane scrollPane = new JScrollPane(detailsArea);
        scrollPane.setPreferredSize(new Dimension(380, 280));

        JOptionPane.showMessageDialog(
                this,
                scrollPane,
                "Order Details",
                JOptionPane.INFORMATION_MESSAGE
        );
    }

    public JButton getRefreshButton() {
        return refreshButton;
    }

    public JButton getSearchButton() {
        return searchButton;
    }

    public JButton getClearSearchButton() {
        return clearSearchButton;
    }

    public JComboBox<String> getCategoryFilter() {
        return categoryFilter;
    }

    public JButton getAddToCartButton() {
        return addToCartButton;
    }

    public JButton getRemoveFromCartButton() {
        return removeFromCartButton;
    }

    public JButton getDecreaseCartQuantityButton() {
        return decreaseCartQuantityButton;
    }

    public JButton getIncreaseCartQuantityButton() {
        return increaseCartQuantityButton;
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

    public JButton getViewOrderDetailsButton() {
        return viewOrderDetailsButton;
    }

    public String getSearchQuery() {
        return searchField.getText().trim();
    }

    @Override
    protected void onDashboard() {
        tabbedPane.setSelectedIndex(0);
    }
}
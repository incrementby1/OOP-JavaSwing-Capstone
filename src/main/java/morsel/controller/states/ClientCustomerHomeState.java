package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Customer;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.EmptyCartException;
import morsel.model.exceptions.OrderAlreadyCancelledException;
import morsel.view.CustomerDashboardPanel;
import morsel.view.UiComponents;

import javax.swing.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

public class ClientCustomerHomeState extends ClientState {

    private static class CartEntry {
        final MenuItem item;
        int quantity;

        CartEntry(MenuItem item, int quantity) {
            this.item = item;
            this.quantity = quantity;
        }
    }

    private final CustomerDashboardPanel dashboardPanel;
    private final Client client;

    private List<OrderEntry> currentOrders = new ArrayList<>();
    private List<MenuItem> displayedMenuItems = new ArrayList<>();
    private final List<CartEntry> cart = new ArrayList<>();

    private boolean updatingCategoryOptions = false;

    public ClientCustomerHomeState(Client client) {
        super(client, Client.State.CUSTOMER_HOME);

        this.client = client;

        Customer customer = (Customer) client.getContext().actor;

        this.dashboardPanel = new CustomerDashboardPanel(
                customer,
                this::logout,
                this::navigateToProfile
        );

        setupEventListeners();
    }

    private void setupEventListeners() {
        dashboardPanel.getRefreshButton().addActionListener(e -> {
            refreshOrders(true);
            refreshMenu(dashboardPanel.getSearchQuery());
        });

        dashboardPanel.getSearchButton().addActionListener(e -> {
            refreshMenu(dashboardPanel.getSearchQuery());
            dashboardPanel.showMenuTab();
        });

        dashboardPanel.getSearchField().addActionListener(e -> {
            refreshMenu(dashboardPanel.getSearchQuery());
            dashboardPanel.showMenuTab();
        });

        dashboardPanel.getClearSearchButton().addActionListener(e -> {
            dashboardPanel.clearSearchField();
            refreshMenu(null);
            dashboardPanel.showMenuTab();
        });

        dashboardPanel.getCategoryFilter().addActionListener(e -> {
            if (!updatingCategoryOptions) {
                refreshMenu(dashboardPanel.getSearchQuery());
                dashboardPanel.showMenuTab();
            }
        });

        dashboardPanel.getAddToCartButton()
                .addActionListener(e -> addSelectedToCart());

        dashboardPanel.getRemoveFromCartButton()
                .addActionListener(e -> removeSelectedFromCart());

        dashboardPanel.getDecreaseCartQuantityButton()
                .addActionListener(e -> adjustSelectedCartQuantity(-1));

        dashboardPanel.getIncreaseCartQuantityButton()
                .addActionListener(e -> adjustSelectedCartQuantity(1));

        dashboardPanel.getClearCartButton()
                .addActionListener(e -> clearCart());

        dashboardPanel.getCheckoutButton()
                .addActionListener(e -> checkout());

        dashboardPanel.getCancelOrderButton()
                .addActionListener(e -> cancelSelectedOrder());

        dashboardPanel.getConfirmReceivedButton()
                .addActionListener(e -> confirmSelectedOrderReceived());

        dashboardPanel.getViewOrderDetailsButton()
                .addActionListener(e -> viewSelectedOrderDetails());
    }

    private void addSelectedToCart() {
        MenuItem selected = dashboardPanel.getSelectedMenuItem();

        if (selected == null) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Please select a menu item to add to cart.",
                    "Cart",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        int quantityToAdd = dashboardPanel.getSelectedQuantity();

        for (CartEntry entry : cart) {
            if (entry.item.getItemId() == selected.getItemId()
                    && entry.item.getMerchantId() == selected.getMerchantId()
                    && entry.item.getName().equals(selected.getName())) {

                entry.quantity = Math.min(
                        99,
                        entry.quantity + quantityToAdd
                );

                updateCartView();
                return;
            }
        }

        cart.add(new CartEntry(
                selected,
                Math.min(99, quantityToAdd)
        ));

        updateCartView();
    }

    private void adjustSelectedCartQuantity(int change) {
        int row = dashboardPanel.getSelectedCartRow();

        if (row < 0 || row >= cart.size()) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Please select a cart item first.",
                    "Cart",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        CartEntry entry = cart.get(row);

        entry.quantity = Math.max(
                1,
                Math.min(99, entry.quantity + change)
        );

        updateCartView();
    }

    private void removeSelectedFromCart() {
        int row = dashboardPanel.getSelectedCartRow();

        if (row < 0 || row >= cart.size()) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Please select a cart item to remove.",
                    "Cart",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        cart.remove(row);
        updateCartView();
    }

    private void clearCart() {
        if (cart.isEmpty()) {
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                dashboardPanel,
                "Are you sure you want to clear your cart?",
                "Clear Cart",
                JOptionPane.YES_NO_OPTION
        );

        if (confirm == JOptionPane.YES_OPTION) {
            cart.clear();
            updateCartView();
        }
    }

    private void updateCartView() {
        List<Order.LineItem> lineItems = new ArrayList<>();
        double total = 0.0;

        for (CartEntry entry : cart) {
            Order.LineItem lineItem = new Order.LineItem(
                    entry.item.getItemId(),
                    entry.item.getName(),
                    entry.item.getPrice(),
                    entry.quantity
            );

            lineItems.add(lineItem);
            total += lineItem.subtotal();
        }

        dashboardPanel.setCartItems(lineItems, total);
    }

    private void viewSelectedOrderDetails() {
        int row = dashboardPanel.getSelectedOrderRow();

        if (row < 0 || row >= currentOrders.size()) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Please select an order to view.",
                    "Orders",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        dashboardPanel.showOrderDetails(currentOrders.get(row), loadUserDisplayMap());
    }

    private Map<Long, String> loadUserDisplayMap() {
        try {
            return UiComponents.buildUserDisplayMap(client.server.getAllUsers());
        } catch (IOException ex) {
            return Collections.emptyMap();
        }
    }

    private void checkout() {
        try {
            if (cart.isEmpty()) {
                throw new EmptyCartException("Your cart is empty.");
            }

            long customerId = client.getContext().actor.getUuid();

            Map<Long, Order> ordersByMerchant = new LinkedHashMap<>();

            for (CartEntry entry : cart) {
                long merchantId = entry.item.getMerchantId();

                Order order = ordersByMerchant.computeIfAbsent(
                        merchantId,
                        k -> new Order()
                );

                order.addItem(entry.item, entry.quantity);
            }

            for (Map.Entry<Long, Order> mapEntry
                    : ordersByMerchant.entrySet()) {

                client.server.createOrder(
                        mapEntry.getValue(),
                        mapEntry.getKey(),
                        customerId
                );
            }

            cart.clear();
            updateCartView();

            refreshOrders(false);
            dashboardPanel.showOrdersTab();

            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Order placed successfully!",
                    "Checkout",
                    JOptionPane.INFORMATION_MESSAGE
            );

        } catch (EmptyCartException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Your cart is empty. Add items from the Menu tab first.",
                    "Empty Cart",
                    JOptionPane.WARNING_MESSAGE
            );

        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Checkout failed: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void cancelSelectedOrder() {
        int row = dashboardPanel.getSelectedOrderRow();

        if (row < 0 || row >= currentOrders.size()) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Please select an order to cancel.",
                    "Orders",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        OrderEntry entry = currentOrders.get(row);

        if (entry.status == Order.Status.DELIVERED
                || entry.status == Order.Status.RECEIVED
                || entry.status == Order.Status.CANCELLED) {

            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Orders with status " + entry.status + " cannot be cancelled.",
                    "Orders",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        int confirm = JOptionPane.showConfirmDialog(
                dashboardPanel,
                "Are you sure you want to cancel Order #" + entry.orderId + "?",
                "Cancel Order",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );
        if (confirm != JOptionPane.YES_OPTION) {
            return;
        }

        try {
            long userId = client.getContext().actor.getUuid();

            client.server.updateOrderStatus(
                    userId,
                    entry.orderId,
                    Order.Status.CANCELLED
            );

            refreshOrders(false);

        } catch (OrderAlreadyCancelledException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Order is already cancelled.",
                    "Orders",
                    JOptionPane.INFORMATION_MESSAGE
            );

        } catch (IOException | IllegalStateException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Failed to cancel order: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void confirmSelectedOrderReceived() {
        int row = dashboardPanel.getSelectedOrderRow();

        if (row < 0 || row >= currentOrders.size()) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Please select an order to confirm receipt.",
                    "Orders",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        OrderEntry entry = currentOrders.get(row);

        if (entry.status != Order.Status.DELIVERED) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Only DELIVERED orders can be marked as received.",
                    "Orders",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        try {
            long userId = client.getContext().actor.getUuid();

            client.server.updateOrderStatus(
                    userId,
                    entry.orderId,
                    Order.Status.RECEIVED
            );

            refreshOrders(false);

        } catch (IOException
                 | OrderAlreadyCancelledException
                 | IllegalStateException ex) {

            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Failed to update order: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void refreshOrders(boolean showFeedback) {
        try {
            long userId = client.getContext().actor.getUuid();

            currentOrders = new ArrayList<>(
                    client.server.getManagedOrders(userId)
            );

            dashboardPanel.setOrders(currentOrders);

            if (showFeedback) {
                JOptionPane.showMessageDialog(
                        dashboardPanel,
                        "Orders refreshed successfully.",
                        "Success",
                        JOptionPane.INFORMATION_MESSAGE
                );
            }

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Failed to refresh orders: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void refreshMenu(String query) {
        try {
            // Load the full catalog for category options.
            List<MenuItem> allMenuItems = new ArrayList<>(
                    client.server.getCatalog()
            );

            TreeSet<String> categories = new TreeSet<>(
                    String.CASE_INSENSITIVE_ORDER
            );

            for (MenuItem item : allMenuItems) {
                if (item.getCategory() != null
                        && !item.getCategory().isBlank()) {
                    categories.add(item.getCategory().trim());
                }
            }

            updatingCategoryOptions = true;

            try {
                dashboardPanel.setCategoryOptions(
                        new ArrayList<>(categories)
                );
            } finally {
                updatingCategoryOptions = false;
            }

            // Apply text search.
            List<MenuItem> searchResults;

            if (query == null || query.isBlank()) {
                searchResults = allMenuItems;
            } else {
                searchResults = new ArrayList<>(
                        client.server.searchCatalog(query)
                );
            }

            // Apply category filter to the search results.
            String selectedCategory =
                    dashboardPanel.getSelectedCategory();

            if (selectedCategory == null
                    || selectedCategory.equals("All Categories")) {

                displayedMenuItems = new ArrayList<>(searchResults);

            } else {
                displayedMenuItems = new ArrayList<>();

                for (MenuItem item : searchResults) {
                    if (item.getCategory() != null
                            && item.getCategory().equalsIgnoreCase(
                            selectedCategory
                    )) {
                        displayedMenuItems.add(item);
                    }
                }
            }

            dashboardPanel.setMenuItems(displayedMenuItems, loadUserDisplayMap());

        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Failed to load menu: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void navigateToProfile() {
        client.transitionTo(new ClientProfileState(client));
    }

    private void logout() {
        client.backtrack(-1);
    }

    @Override
    public JPanel getView() {
        return dashboardPanel;
    }

    @Override
    public void onEntry() {
        refreshOrders(false);
        refreshMenu(null);
        updateCartView();
    }

    @Override
    public void onExit() {
    }

    @Override
    public void onSuspend() {
    }

    @Override
    public void onResume() {
        dashboardPanel.refreshUserDisplay();
        refreshOrders(false);
        refreshMenu(dashboardPanel.getSearchQuery());
        updateCartView();
    }
}
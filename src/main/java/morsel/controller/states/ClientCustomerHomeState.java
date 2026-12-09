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
import java.util.Objects;
import java.util.TreeSet;

/**
 * Customer home state managing orders, menu search/filtering, and shopping cart checkout.
 */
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
    private final List<CartEntry> cart = new ArrayList<>();
    private boolean updatingCategoryOptions = false;

    public ClientCustomerHomeState(Client client) {
        super(client, Client.State.CUSTOMER_HOME);
        this.client = client;

        Customer customer = (Customer) client.getContext().actor;
        this.dashboardPanel = new CustomerDashboardPanel(customer, this::logout, this::navigateToProfile);
        setupEventListeners();
    }

    private void setupEventListeners() {
        dashboardPanel.getRefreshButton().addActionListener(e -> {
            refreshOrders(true);
            refreshMenu(dashboardPanel.getSearchQuery());
        });
        dashboardPanel.getSearchButton().addActionListener(e -> runSearch());
        dashboardPanel.getSearchField().addActionListener(e -> runSearch());
        dashboardPanel.getClearSearchButton().addActionListener(e -> {
            dashboardPanel.clearSearchField();
            refreshMenu(null);
            dashboardPanel.showMenuTab();
        });
        dashboardPanel.getCategoryFilter().addActionListener(e -> {
            if (!updatingCategoryOptions) {
                runSearch();
            }
        });
        dashboardPanel.getAddToCartButton().addActionListener(e -> addSelectedToCart());
        dashboardPanel.getRemoveFromCartButton().addActionListener(e -> removeSelectedFromCart());
        dashboardPanel.getDecreaseCartQuantityButton().addActionListener(e -> adjustSelectedCartQuantity(-1));
        dashboardPanel.getIncreaseCartQuantityButton().addActionListener(e -> adjustSelectedCartQuantity(1));
        dashboardPanel.getClearCartButton().addActionListener(e -> clearCart());
        dashboardPanel.getCheckoutButton().addActionListener(e -> checkout());
        dashboardPanel.getCancelOrderButton().addActionListener(e -> cancelSelectedOrder());
        dashboardPanel.getConfirmReceivedButton().addActionListener(e -> confirmSelectedOrderReceived());
        dashboardPanel.getViewOrderDetailsButton().addActionListener(e -> viewSelectedOrderDetails());
    }

    private void runSearch() {
        refreshMenu(dashboardPanel.getSearchQuery());
        dashboardPanel.showMenuTab();
    }

    private void addSelectedToCart() {
        MenuItem selected = dashboardPanel.getSelectedMenuItem();
        if (selected == null) {
            UiComponents.showWarning(dashboardPanel, "Cart", "Please select a menu item to add to cart.");
            return;
        }
        int qty = dashboardPanel.getSelectedQuantity();
        for (CartEntry entry : cart) {
            if (entry.item.getItemId() == selected.getItemId()
                    && entry.item.getMerchantId() == selected.getMerchantId()
                    && Objects.equals(entry.item.getName(), selected.getName())) {
                entry.quantity = Math.min(99, entry.quantity + qty);
                updateCartView();
                return;
            }
        }
        cart.add(new CartEntry(selected, Math.min(99, qty)));
        updateCartView();
    }

    private void adjustSelectedCartQuantity(int delta) {
        int row = dashboardPanel.getSelectedCartRow();
        if (row < 0 || row >= cart.size()) {
            UiComponents.showWarning(dashboardPanel, "Cart", "Please select a cart item first.");
            return;
        }
        CartEntry entry = cart.get(row);
        entry.quantity = Math.max(1, Math.min(99, entry.quantity + delta));
        updateCartView();
        dashboardPanel.selectCartRow(row);
    }

    private void removeSelectedFromCart() {
        int row = dashboardPanel.getSelectedCartRow();
        if (row < 0 || row >= cart.size()) {
            UiComponents.showWarning(dashboardPanel, "Cart", "Please select a cart item to remove.");
            return;
        }
        cart.remove(row);
        updateCartView();
        if (!cart.isEmpty()) {
            dashboardPanel.selectCartRow(Math.min(row, cart.size() - 1));
        }
    }

    private void clearCart() {
        if (!cart.isEmpty() && UiComponents.confirm(dashboardPanel, "Clear Cart", "Are you sure you want to clear your cart?")) {
            cart.clear();
            updateCartView();
        }
    }

    private void updateCartView() {
        List<Order.LineItem> lineItems = new ArrayList<>();
        double total = 0.0;
        for (CartEntry entry : cart) {
            Order.LineItem li = new Order.LineItem(entry.item.getItemId(), entry.item.getName(), entry.item.getPrice(), entry.quantity);
            lineItems.add(li);
            total += li.subtotal();
        }
        dashboardPanel.setCartItems(lineItems, total);
    }

    private void viewSelectedOrderDetails() {
        int row = dashboardPanel.getSelectedOrderRow();
        if (row < 0 || row >= currentOrders.size()) {
            UiComponents.showWarning(dashboardPanel, "Orders", "Please select an order to view.");
            return;
        }
        dashboardPanel.showOrderDetails(currentOrders.get(row), loadUserDisplayMap());
    }

    private void checkout() {
        try {
            if (cart.isEmpty()) {
                throw new EmptyCartException("Your cart is empty.");
            }
            long customerId = client.getContext().actor.getUuid();
            Map<Long, Order> ordersByMerchant = new LinkedHashMap<>();
            for (CartEntry entry : cart) {
                ordersByMerchant.computeIfAbsent(entry.item.getMerchantId(), k -> new Order())
                        .addItem(entry.item, entry.quantity);
            }
            for (Map.Entry<Long, Order> e : ordersByMerchant.entrySet()) {
                long merchantId = e.getKey();
                client.server.createOrder(e.getValue(), merchantId, customerId);
                cart.removeIf(entry -> entry.item.getMerchantId() == merchantId);
            }
            updateCartView();
            refreshOrders(false);
            dashboardPanel.showOrdersTab();
            UiComponents.showInfo(dashboardPanel, "Checkout", "Order placed successfully!");
        } catch (EmptyCartException ex) {
            UiComponents.showWarning(dashboardPanel, "Empty Cart", "Your cart is empty. Add items from the Menu tab first.");
        } catch (IOException ex) {
            updateCartView();
            refreshOrders(false);
            UiComponents.showError(dashboardPanel, "Checkout failed: " + ex.getMessage());
        }
    }

    private void cancelSelectedOrder() {
        int row = dashboardPanel.getSelectedOrderRow();
        if (row < 0 || row >= currentOrders.size()) {
            UiComponents.showWarning(dashboardPanel, "Orders", "Please select an order to cancel.");
            return;
        }
        OrderEntry entry = currentOrders.get(row);
        if (entry.status == Order.Status.DELIVERED || entry.status == Order.Status.RECEIVED || entry.status == Order.Status.CANCELLED) {
            UiComponents.showWarning(dashboardPanel, "Orders", "Orders with status " + entry.status + " cannot be cancelled.");
            return;
        }
        if (!UiComponents.confirm(dashboardPanel, "Cancel Order", "Are you sure you want to cancel Order #" + entry.orderId + "?")) {
            return;
        }
        try {
            client.server.updateOrderStatus(client.getContext().actor.getUuid(), entry.orderId, Order.Status.CANCELLED);
            refreshOrders(false);
        } catch (OrderAlreadyCancelledException ex) {
            UiComponents.showInfo(dashboardPanel, "Orders", "Order is already cancelled.");
            refreshOrders(false);
        } catch (IOException | IllegalStateException ex) {
            UiComponents.showError(dashboardPanel, "Failed to cancel order: " + ex.getMessage());
            refreshOrders(false);
        }
    }

    private void confirmSelectedOrderReceived() {
        int row = dashboardPanel.getSelectedOrderRow();
        if (row < 0 || row >= currentOrders.size()) {
            UiComponents.showWarning(dashboardPanel, "Orders", "Please select an order to confirm receipt.");
            return;
        }
        OrderEntry entry = currentOrders.get(row);
        if (entry.status != Order.Status.DELIVERED) {
            UiComponents.showWarning(dashboardPanel, "Orders", "Only DELIVERED orders can be marked as received.");
            return;
        }
        try {
            client.server.updateOrderStatus(client.getContext().actor.getUuid(), entry.orderId, Order.Status.RECEIVED);
            refreshOrders(false);
        } catch (IOException | OrderAlreadyCancelledException | IllegalStateException ex) {
            UiComponents.showError(dashboardPanel, "Failed to update order: " + ex.getMessage());
            refreshOrders(false);
        }
    }

    private void refreshOrders(boolean showFeedback) {
        try {
            currentOrders = new ArrayList<>(client.server.getManagedOrders(client.getContext().actor.getUuid()));
            dashboardPanel.setOrders(currentOrders);
            if (showFeedback) {
                UiComponents.showInfo(dashboardPanel, "Success", "Orders refreshed successfully.");
            }
        } catch (Exception ex) {
            UiComponents.showError(dashboardPanel, "Failed to refresh orders: " + ex.getMessage());
        }
    }

    private void refreshMenu(String query) {
        try {
            List<MenuItem> allMenuItems = new ArrayList<>(client.server.getCatalog());
            TreeSet<String> categories = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
            for (MenuItem item : allMenuItems) {
                if (item.getCategory() != null && !item.getCategory().isBlank()) {
                    categories.add(item.getCategory().trim());
                }
            }
            updatingCategoryOptions = true;
            try {
                dashboardPanel.setCategoryOptions(new ArrayList<>(categories));
            } finally {
                updatingCategoryOptions = false;
            }

            List<MenuItem> searchResults = (query == null || query.isBlank())
                    ? allMenuItems
                    : new ArrayList<>(client.server.searchCatalog(query));

            String selectedCategory = dashboardPanel.getSelectedCategory();
            List<MenuItem> filtered = (selectedCategory == null || "All Categories".equals(selectedCategory))
                    ? searchResults
                    : searchResults.stream()
                    .filter(i -> i.getCategory() != null && i.getCategory().trim().equalsIgnoreCase(selectedCategory))
                    .toList();

            dashboardPanel.setMenuItems(filtered, loadUserDisplayMap());
        } catch (IOException ex) {
            UiComponents.showError(dashboardPanel, "Failed to load menu: " + ex.getMessage());
        }
    }

    private Map<Long, String> loadUserDisplayMap() {
        try {
            return UiComponents.buildUserDisplayMap(client.server.getAllUsers());
        } catch (IOException ex) {
            return Collections.emptyMap();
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
    public void onExit() {}

    @Override
    public void onSuspend() {}

    @Override
    public void onResume() {
        dashboardPanel.refreshUserDisplay();
        refreshOrders(false);
        refreshMenu(dashboardPanel.getSearchQuery());
        updateCartView();
    }
}

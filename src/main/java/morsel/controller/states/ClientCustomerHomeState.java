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
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/**
 * Customer home state managing orders, menu search/filtering, and shopping cart checkout.
 */
public class ClientCustomerHomeState extends ClientState {

    private static final int ORDERS_POLL_INTERVAL_MS = 2000;

    private static class CartEntry {
        MenuItem item;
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
    private Timer ordersPollTimer;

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
        int qty;
        try {
            qty = dashboardPanel.getSelectedQuantity();
        } catch (IllegalArgumentException ex) {
            UiComponents.showError(dashboardPanel, ex.getMessage());
            return;
        }
        for (CartEntry entry : cart) {
            if (entry.item.getItemId() == selected.getItemId()
                    && entry.item.getMerchantId() == selected.getMerchantId()
                    && Objects.equals(entry.item.getName(), selected.getName())) {
                if (entry.quantity >= 99) {
                    UiComponents.showWarning(dashboardPanel, "Cart",
                            "Maximum quantity (99) for " + selected.getName() + " is already in your cart.");
                    return;
                }
                if (entry.quantity + qty > 99) {
                    int added = 99 - entry.quantity;
                    entry.quantity = 99;
                    entry.item = selected;
                    updateCartView();
                    dashboardPanel.resetQuantitySpinner();
                    UiComponents.showInfo(dashboardPanel, "Added to Cart",
                            "Added " + added + " x " + selected.getName() + " to your cart (capped at maximum 99).");
                    return;
                }
                entry.quantity += qty;
                entry.item = selected;
                int finalQty = entry.quantity;
                updateCartView();
                dashboardPanel.resetQuantitySpinner();
                UiComponents.showInfo(dashboardPanel, "Added to Cart",
                        "Added " + qty + " x " + selected.getName() + " to your cart (cart item qty: " + finalQty + ").");
                return;
            }
        }
        int addedQty = Math.min(99, qty);
        cart.add(new CartEntry(selected, addedQty));
        updateCartView();
        dashboardPanel.resetQuantitySpinner();
        UiComponents.showInfo(dashboardPanel, "Added to Cart",
                "Added " + addedQty + " x " + selected.getName() + " to your cart (cart item qty: " + addedQty + ").");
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
        BigDecimal total = BigDecimal.ZERO;
        for (CartEntry entry : cart) {
            Order.LineItem li = new Order.LineItem(entry.item.getItemId(), entry.item.getName(), entry.item.getPrice(), entry.quantity);
            lineItems.add(li);
            BigDecimal lineSubtotal = BigDecimal.valueOf(entry.item.getPrice())
                    .multiply(BigDecimal.valueOf(entry.quantity))
                    .setScale(2, RoundingMode.HALF_UP);
            total = total.add(lineSubtotal);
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
            List<MenuItem> catalog = client.server.getCatalog();
            Map<Long, MenuItem> catalogById = new HashMap<>();
            for (MenuItem item : catalog) {
                if (item != null) {
                    catalogById.put(item.getItemId(), item);
                }
            }
            for (CartEntry entry : cart) {
                MenuItem currentItem = catalogById.get(entry.item.getItemId());
                if (currentItem == null || currentItem.getMerchantId() != entry.item.getMerchantId()) {
                    UiComponents.showError(dashboardPanel,
                            "Item \"" + entry.item.getName() + "\" is no longer available in the menu catalog. Please remove it from your cart.");
                    refreshMenu(dashboardPanel.getSearchQuery());
                    return;
                }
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
        } catch (IllegalArgumentException ex) {
            UiComponents.showError(dashboardPanel, "Checkout failed: " + ex.getMessage());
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
        refreshOrders(showFeedback, false);
    }

    private void refreshOrders(boolean showFeedback, boolean silentOnError) {
        if (client.getContext().actor == null) {
            return;
        }
        try {
            currentOrders = new ArrayList<>(client.server.getManagedOrders(client.getContext().actor.getUuid()));
            dashboardPanel.setOrders(currentOrders);
            if (showFeedback) {
                UiComponents.showInfo(dashboardPanel, "Success", "Orders refreshed successfully.");
            }
        } catch (Exception ex) {
            if (silentOnError) {
                System.err.println("Background order refresh failed: " + ex.getMessage());
            } else {
                UiComponents.showError(dashboardPanel, "Failed to refresh orders: " + ex.getMessage());
            }
        }
    }

    private void startOrderPolling() {
        if (ordersPollTimer == null) {
            ordersPollTimer = new Timer(ORDERS_POLL_INTERVAL_MS, e -> {
                if (!enabled || client.getContext().actor == null) {
                    return;
                }
                refreshOrders(false, true);
            });
            ordersPollTimer.setInitialDelay(ORDERS_POLL_INTERVAL_MS);
            ordersPollTimer.setRepeats(true);
        }
        if (!ordersPollTimer.isRunning()) {
            ordersPollTimer.start();
        }
    }

    private void stopOrderPolling() {
        if (ordersPollTimer != null && ordersPollTimer.isRunning()) {
            ordersPollTimer.stop();
        }
    }

    public boolean isOrderPollingRunning() {
        return ordersPollTimer != null && ordersPollTimer.isRunning();
    }

    public void pollOrdersNow() {
        if (!enabled || client.getContext().actor == null) {
            return;
        }
        refreshOrders(false, true);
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
        startOrderPolling();
    }

    @Override
    public void onExit() {
        stopOrderPolling();
    }

    @Override
    public void onSuspend() {
        stopOrderPolling();
    }

    @Override
    public void onResume() {
        dashboardPanel.refreshUserDisplay();
        refreshOrders(false);
        refreshMenu(dashboardPanel.getSearchQuery());
        updateCartView();
        startOrderPolling();
    }
}

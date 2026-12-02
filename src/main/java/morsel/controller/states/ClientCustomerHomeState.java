package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Customer;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.EmptyCartException;
import morsel.model.exceptions.OrderAlreadyCancelledException;
import morsel.view.CustomerDashboardPanel;

import javax.swing.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Customer home state for the client application.
 * Manages the customer dashboard with order, menu, and cart functionality.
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
    private List<MenuItem> displayedMenuItems = new ArrayList<>();
    private final List<CartEntry> cart = new ArrayList<>();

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
            refreshMenu(null);
        });

        dashboardPanel.getSearchButton().addActionListener(e -> {
            String query = dashboardPanel.getSearchQuery();
            refreshMenu(query);
            dashboardPanel.showMenuTab();
        });

        dashboardPanel.getAddToCartButton().addActionListener(e -> addSelectedToCart());
        dashboardPanel.getRemoveFromCartButton().addActionListener(e -> removeSelectedFromCart());
        dashboardPanel.getClearCartButton().addActionListener(e -> clearCart());
        dashboardPanel.getCheckoutButton().addActionListener(e -> checkout());
        dashboardPanel.getCancelOrderButton().addActionListener(e -> cancelSelectedOrder());
        dashboardPanel.getConfirmReceivedButton().addActionListener(e -> confirmSelectedOrderReceived());
    }

    private void addSelectedToCart() {
        int row = dashboardPanel.getSelectedMenuRow();
        if (row < 0 || row >= displayedMenuItems.size()) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Please select a menu item to add to cart.",
                "Cart",
                JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        MenuItem selected = displayedMenuItems.get(row);
        for (CartEntry entry : cart) {
            if (entry.item.getItemId() == selected.getItemId()
                    && entry.item.getMerchantId() == selected.getMerchantId()
                    && entry.item.getName().equals(selected.getName())) {
                entry.quantity++;
                updateCartView();
                return;
            }
        }
        cart.add(new CartEntry(selected, 1));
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
        cart.clear();
        updateCartView();
    }

    private void updateCartView() {
        List<Order.LineItem> lineItems = new ArrayList<>();
        double total = 0.0;
        for (CartEntry entry : cart) {
            Order.LineItem li = new Order.LineItem(
                entry.item.getItemId(),
                entry.item.getName(),
                entry.item.getPrice(),
                entry.quantity
            );
            lineItems.add(li);
            total += li.subtotal();
        }
        dashboardPanel.setCartItems(lineItems, total);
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
                Order order = ordersByMerchant.computeIfAbsent(merchantId, k -> new Order());
                order.addItem(entry.item, entry.quantity);
            }

            for (Map.Entry<Long, Order> mapEntry : ordersByMerchant.entrySet()) {
                client.server.createOrder(mapEntry.getValue(), mapEntry.getKey(), customerId);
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
        if (entry.status == Order.Status.DELIVERED || entry.status == Order.Status.RECEIVED) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Delivered or received orders cannot be cancelled.",
                "Orders",
                JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        try {
            long userId = client.getContext().actor.getUuid();
            client.server.updateOrderStatus(userId, entry.orderId, Order.Status.CANCELLED);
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
            client.server.updateOrderStatus(userId, entry.orderId, Order.Status.RECEIVED);
            refreshOrders(false);
        } catch (IOException | OrderAlreadyCancelledException | IllegalStateException ex) {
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
            currentOrders = new ArrayList<>(client.server.getManagedOrders(userId));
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
            displayedMenuItems = new ArrayList<>(
                (query == null || query.isBlank())
                    ? client.server.getCatalog()
                    : client.server.searchCatalog(query)
            );
            dashboardPanel.setMenuItems(displayedMenuItems);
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
    public void onExit() {}

    @Override
    public void onSuspend() {}

    @Override
    public void onResume() {
        refreshOrders(false);
        refreshMenu(null);
    }
}

package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Merchant;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.NoSuchOrderException;
import morsel.model.exceptions.OrderAlreadyCancelledException;
import morsel.view.MenuItemDialog;
import morsel.view.MerchantDashboardPanel;
import morsel.view.UiComponents;

import javax.swing.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Merchant dashboard state managing incoming orders, menu CRUD, and sales KPIs.
 */
public class ClientMerchantDashboardState extends ClientState {

    private final MerchantDashboardPanel dashboardPanel;
    private final Client client;
    private List<OrderEntry> currentOrders = new ArrayList<>();
    private List<MenuItem> currentMenuItems = new ArrayList<>();

    public ClientMerchantDashboardState(Client client) {
        super(client, Client.State.MERCHANT_DASHBOARD);
        this.client = client;

        Merchant merchant = (Merchant) client.getContext().actor;
        this.dashboardPanel = new MerchantDashboardPanel(merchant, this::logout, this::navigateToProfile);
        setupEventListeners();
    }

    private void setupEventListeners() {
        dashboardPanel.getRefreshButton().addActionListener(e -> {
            refreshOrders();
            refreshMenu();
        });
        dashboardPanel.getViewOrderDetailsButton().addActionListener(e -> viewSelectedOrderDetails());
        dashboardPanel.getMarkPreparingButton().addActionListener(e -> updateSelectedOrderStatus(Order.Status.PREPARING, false));
        dashboardPanel.getReadyForPickupButton().addActionListener(e -> updateSelectedOrderStatus(Order.Status.DRIVER_ASSIGNMENT, true));
        dashboardPanel.getCancelOrderButton().addActionListener(e -> updateSelectedOrderStatus(Order.Status.CANCELLED, false));

        dashboardPanel.getAddItemButton().addActionListener(e -> openMenuItemDialog(null));
        dashboardPanel.getEditItemButton().addActionListener(e -> {
            int row = dashboardPanel.getSelectedMenuItemRow();
            if (row >= 0 && row < currentMenuItems.size()) {
                openMenuItemDialog(currentMenuItems.get(row));
            } else {
                UiComponents.showWarning(dashboardPanel, "Menu", "Please select a menu item to edit.");
            }
        });
        dashboardPanel.getRemoveItemButton().addActionListener(e -> {
            int row = dashboardPanel.getSelectedMenuItemRow();
            if (row >= 0 && row < currentMenuItems.size()) {
                removeMenuItem(currentMenuItems.get(row));
            } else {
                UiComponents.showWarning(dashboardPanel, "Menu", "Please select a menu item to remove.");
            }
        });
    }

    private void updateSelectedOrderStatus(Order.Status newStatus, boolean assignRider) {
        int row = dashboardPanel.getSelectedOrderRow();
        if (row < 0 || row >= currentOrders.size()) {
            UiComponents.showWarning(dashboardPanel, "Orders", "Please select an order first.");
            return;
        }
        OrderEntry entry = currentOrders.get(row);
        if (!Order.isValidTransition(entry.status, newStatus)) {
            UiComponents.showWarning(dashboardPanel, "Invalid Transition",
                    "Cannot move order #" + entry.orderId + " from " + entry.status + " to " + newStatus + ".");
            return;
        }
        if (newStatus == Order.Status.CANCELLED
                && !UiComponents.confirm(dashboardPanel, "Cancel Order", "Are you sure you want to cancel Order #" + entry.orderId + "?")) {
            return;
        }

        try {
            long merchantId = dashboardPanel.getMerchant().getUuid();
            client.server.updateOrderStatus(merchantId, entry.orderId, newStatus);
            if (assignRider) {
                boolean assigned = client.server.assignActiveRider(entry.orderId);
                UiComponents.showInfo(dashboardPanel, "Order Updated", assigned
                        ? "Order #" + entry.orderId + " is ready and assigned to an active rider."
                        : "Order #" + entry.orderId + " is ready and waiting for an available rider.");
            }
        } catch (OrderAlreadyCancelledException ex) {
            UiComponents.showWarning(dashboardPanel, "Orders", "This order is already cancelled.");
        } catch (NoSuchOrderException | IOException | IllegalStateException ex) {
            UiComponents.showError(dashboardPanel, "Failed to update order: " + ex.getMessage());
        } finally {
            refreshOrders();
        }
    }

    private void openMenuItemDialog(MenuItem existing) {
        MenuItemDialog.show(dashboardPanel, existing).ifPresent(result -> {
            try {
                long merchantId = dashboardPanel.getMerchant().getUuid();
                MenuItem item = new MenuItem(result.name(), result.description(), result.price(), merchantId, result.category());
                String imagePath = result.selectedImageFile() != null
                        ? saveSelectedImage(result.selectedImageFile())
                        : result.existingImagePath();
                item.setImagePath(imagePath);

                if (existing == null) {
                    client.server.addMenuItem(item);
                    refreshMenu();
                    UiComponents.showInfo(dashboardPanel, "Success", "Menu item added successfully!");
                } else {
                    item.setItemId(existing.getItemId());
                    client.server.updateMenuItemById(existing.getItemId(), item);
                    refreshMenu();
                    UiComponents.showInfo(dashboardPanel, "Success", "Menu item updated successfully!");
                }
            } catch (IOException ex) {
                UiComponents.showError(dashboardPanel, "Failed to save menu item: " + ex.getMessage());
            }
        });
    }

    private String saveSelectedImage(File imageFile) throws IOException {
        return client.server.saveMenuItemImage(Files.readAllBytes(imageFile.toPath()), imageFile.getName());
    }

    private void removeMenuItem(MenuItem item) {
        if (!UiComponents.confirm(dashboardPanel, "Remove Menu Item",
                "Are you sure you want to remove \"" + item.getName() + "\"?")) {
            return;
        }
        try {
            client.server.removeMenuItemById(item.getItemId());
            refreshMenu();
            UiComponents.showInfo(dashboardPanel, "Success", "Menu item removed successfully!");
        } catch (IOException ex) {
            UiComponents.showError(dashboardPanel, "Failed to remove menu item: " + ex.getMessage());
        }
    }

    private void refreshOrders() {
        try {
            long userId = client.getContext().actor.getUuid();
            currentOrders = new ArrayList<>(client.server.getManagedOrders(userId));
            dashboardPanel.setOrders(currentOrders, loadUserDisplayMap());
            updateAnalytics();
        } catch (IOException ex) {
            UiComponents.showError(dashboardPanel, "Failed to refresh orders: " + ex.getMessage());
        }
    }

    private void updateAnalytics() {
        int totalOrders = currentOrders.size();
        long completed = currentOrders.stream()
                .filter(o -> o.status == Order.Status.DELIVERED || o.status == Order.Status.RECEIVED)
                .count();
        long cancelled = currentOrders.stream()
                .filter(o -> o.status == Order.Status.CANCELLED)
                .count();
        long active = totalOrders - completed - cancelled;
        double revenue = currentOrders.stream()
                .filter(o -> o.status != Order.Status.CANCELLED && o.order != null)
                .mapToDouble(o -> o.order.totalPrice)
                .sum();
        dashboardPanel.setAnalyticsMetrics(totalOrders, active, completed, cancelled, revenue);
    }

    private void viewSelectedOrderDetails() {
        int row = dashboardPanel.getSelectedOrderRow();
        if (row < 0 || row >= currentOrders.size()) {
            UiComponents.showWarning(dashboardPanel, "Orders", "Please select an order to view.");
            return;
        }
        UiComponents.showOrderDetailsDialog(dashboardPanel, currentOrders.get(row), loadUserDisplayMap());
    }

    private Map<Long, String> loadUserDisplayMap() {
        try {
            return UiComponents.buildUserDisplayMap(client.server.getAllUsers());
        } catch (IOException ex) {
            return Collections.emptyMap();
        }
    }

    private void refreshMenu() {
        try {
            currentMenuItems = new ArrayList<>(client.server.getMerchantMenu(dashboardPanel.getMerchant().getUuid()));
            dashboardPanel.setMenuItems(currentMenuItems);
        } catch (IOException ex) {
            UiComponents.showError(dashboardPanel, "Failed to load menu items: " + ex.getMessage());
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
        refreshOrders();
        refreshMenu();
    }

    @Override
    public void onExit() {}

    @Override
    public void onSuspend() {}

    @Override
    public void onResume() {
        dashboardPanel.refreshUserDisplay();
        refreshOrders();
        refreshMenu();
    }
}

package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Rider;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.OrderAlreadyCancelledException;
import morsel.view.RiderDashboardPanel;
import morsel.view.UiComponents;

import javax.swing.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Rider dashboard state managing delivery acceptance, tracking, and history.
 */
public class ClientRiderDashboardState extends ClientState {

    private static final int DELIVERIES_POLL_INTERVAL_MS = 3000;

    private final RiderDashboardPanel dashboardPanel;
    private final Client client;
    private List<OrderEntry> availableDeliveries = new ArrayList<>();
    private List<OrderEntry> currentDeliveries = new ArrayList<>();
    private Timer deliveriesPollTimer;

    public ClientRiderDashboardState(Client client) {
        super(client, Client.State.RIDER_DASHBOARD);
        this.client = client;

        Rider rider = (Rider) client.getContext().actor;
        this.dashboardPanel = new RiderDashboardPanel(rider, this::logout, this::navigateToProfile, client.server);
        setupEventListeners();
    }

    private void setupEventListeners() {
        dashboardPanel.setOnAvailabilityChanged(() -> refreshDeliveries(false));
        dashboardPanel.getRefreshButton().addActionListener(e -> refreshDeliveries(true));
        dashboardPanel.getViewAvailableDetailsButton().addActionListener(e -> viewDetails(dashboardPanel.getSelectedAvailableRow(), availableDeliveries));
        dashboardPanel.getAcceptButton().addActionListener(e -> acceptSelectedDelivery());
        dashboardPanel.getRejectButton().addActionListener(e -> rejectSelectedDelivery());
        dashboardPanel.getViewCurrentDetailsButton().addActionListener(e -> viewDetails(dashboardPanel.getSelectedCurrentRow(), currentDeliveries));
        dashboardPanel.getMarkDeliveredButton().addActionListener(e -> markSelectedDelivered());
    }

    private void acceptSelectedDelivery() {
        if (!dashboardPanel.isAvailable()) {
            UiComponents.showWarning(dashboardPanel, "Rider Offline", "Please go Online before accepting a delivery.");
            return;
        }
        int row = dashboardPanel.getSelectedAvailableRow();
        if (row < 0 || row >= availableDeliveries.size()) {
            UiComponents.showWarning(dashboardPanel, "Deliveries", "Please select an available delivery to accept.");
            return;
        }
        OrderEntry entry = availableDeliveries.get(row);
        try {
            if (client.server.acceptDelivery(client.getContext().actor.getUuid(), entry.orderId)) {
                refreshDeliveries(false);
                UiComponents.showInfo(dashboardPanel, "Delivery Accepted", "Accepted delivery for Order #" + entry.orderId + ".");
            } else {
                refreshDeliveries(false);
                UiComponents.showWarning(dashboardPanel, "Deliveries", "Order #" + entry.orderId + " is no longer available.");
            }
        } catch (OrderAlreadyCancelledException ex) {
            UiComponents.showWarning(dashboardPanel, "Deliveries", "Order was already cancelled.");
            refreshDeliveries(false);
        } catch (IOException ex) {
            UiComponents.showError(dashboardPanel, "Failed to accept delivery: " + ex.getMessage());
            refreshDeliveries(false);
        }
    }

    private void rejectSelectedDelivery() {
        int row = dashboardPanel.getSelectedAvailableRow();
        if (row < 0 || row >= availableDeliveries.size()) {
            UiComponents.showWarning(dashboardPanel, "Deliveries", "Please select an available delivery to reject.");
            return;
        }
        OrderEntry entry = availableDeliveries.get(row);
        try {
            if (!client.server.rejectDelivery(client.getContext().actor.getUuid(), entry.orderId)) {
                UiComponents.showWarning(dashboardPanel, "Deliveries", "Order #" + entry.orderId + " could not be rejected or is no longer available.");
            }
            refreshDeliveries(false);
        } catch (IOException ex) {
            UiComponents.showError(dashboardPanel, "Failed to reject delivery: " + ex.getMessage());
            refreshDeliveries(false);
        }
    }

    private void markSelectedDelivered() {
        int row = dashboardPanel.getSelectedCurrentRow();
        if (row < 0 || row >= currentDeliveries.size()) {
            UiComponents.showWarning(dashboardPanel, "Deliveries", "Please select a current delivery to mark as delivered.");
            return;
        }
        OrderEntry entry = currentDeliveries.get(row);
        try {
            client.server.updateOrderStatus(client.getContext().actor.getUuid(), entry.orderId, Order.Status.DELIVERED);
            refreshDeliveries(false);
            UiComponents.showInfo(dashboardPanel, "Delivered", "Order #" + entry.orderId + " marked as delivered!");
        } catch (IOException | OrderAlreadyCancelledException | IllegalStateException ex) {
            UiComponents.showError(dashboardPanel, "Failed to update delivery: " + ex.getMessage());
            refreshDeliveries(false);
        }
    }

    private void refreshDeliveries(boolean showFeedback) {
        refreshDeliveries(showFeedback, false);
    }

    private void refreshDeliveries(boolean showFeedback, boolean silentOnError) {
        if (client.getContext().actor == null) {
            return;
        }
        try {
            long riderId = client.getContext().actor.getUuid();
            availableDeliveries = new ArrayList<>(client.server.getAvailableDeliveriesForRider(riderId));
            List<OrderEntry> managed = client.server.getManagedOrders(riderId);
            currentDeliveries = managed.stream().filter(o -> o.status == Order.Status.DELIVERY).toList();
            List<OrderEntry> history = managed.stream()
                    .filter(o -> o.status == Order.Status.DELIVERED || o.status == Order.Status.RECEIVED || o.status == Order.Status.CANCELLED)
                    .toList();

            Map<Long, String> userNames = loadUserDisplayMap();
            dashboardPanel.setAvailableDeliveries(availableDeliveries, userNames);
            dashboardPanel.setCurrentDeliveries(currentDeliveries, userNames);
            dashboardPanel.setDeliveryHistory(history);

            if (showFeedback) {
                UiComponents.showInfo(dashboardPanel, "Success", "Deliveries refreshed successfully.");
            }
        } catch (Exception ex) {
            if (silentOnError) {
                System.err.println("Background delivery refresh failed: " + ex.getMessage());
            } else {
                UiComponents.showError(dashboardPanel, "Failed to refresh deliveries: " + ex.getMessage());
            }
        }
    }

    private void startDeliveryPolling() {
        if (deliveriesPollTimer == null) {
            deliveriesPollTimer = new Timer(DELIVERIES_POLL_INTERVAL_MS, e -> {
                if (!enabled || client.getContext().actor == null) {
                    return;
                }
                refreshDeliveries(false, true);
            });
            deliveriesPollTimer.setInitialDelay(DELIVERIES_POLL_INTERVAL_MS);
            deliveriesPollTimer.setRepeats(true);
        }
        if (!deliveriesPollTimer.isRunning()) {
            deliveriesPollTimer.start();
        }
    }

    private void stopDeliveryPolling() {
        if (deliveriesPollTimer != null && deliveriesPollTimer.isRunning()) {
            deliveriesPollTimer.stop();
        }
    }

    public boolean isDeliveryPollingRunning() {
        return deliveriesPollTimer != null && deliveriesPollTimer.isRunning();
    }

    public void pollDeliveriesNow() {
        if (!enabled || client.getContext().actor == null) {
            return;
        }
        refreshDeliveries(false, true);
    }

    private void viewDetails(int row, List<OrderEntry> source) {
        if (row < 0 || row >= source.size()) {
            UiComponents.showWarning(dashboardPanel, "Deliveries", "Please select a delivery to view.");
            return;
        }
        UiComponents.showOrderDetailsDialog(dashboardPanel, source.get(row), loadUserDisplayMap());
    }

    private Map<Long, String> loadUserDisplayMap() {
        try {
            return UiComponents.buildUserDisplayMap(client.server.getAllUsers());
        } catch (IOException ex) {
            return Collections.emptyMap();
        }
    }

    private void syncAvailability() {
        try {
            dashboardPanel.loadAvailability();
        } catch (IOException ignored) {}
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
        syncAvailability();
        refreshDeliveries(false);
        startDeliveryPolling();
    }

    @Override
    public void onExit() {
        stopDeliveryPolling();
    }

    @Override
    public void onSuspend() {
        stopDeliveryPolling();
    }

    @Override
    public void onResume() {
        dashboardPanel.refreshUserDisplay();
        syncAvailability();
        refreshDeliveries(false);
        startDeliveryPolling();
    }
}

package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Rider;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.OrderAlreadyCancelledException;
import morsel.view.RiderDashboardPanel;

import javax.swing.*;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * Rider dashboard state for the client application.
 * Manages delivery operations for riders.
 */
public class ClientRiderDashboardState extends ClientState {

    private final RiderDashboardPanel dashboardPanel;
    private final Client client;
    private List<OrderEntry> availableDeliveries = new ArrayList<>();
    private List<OrderEntry> currentDeliveries = new ArrayList<>();
    private List<OrderEntry> deliveryHistory = new ArrayList<>();

    public ClientRiderDashboardState(Client client) {
        super(client, Client.State.RIDER_DASHBOARD);
        this.client = client;

        Rider rider = (Rider) client.getContext().actor;
        this.dashboardPanel = new RiderDashboardPanel(
            rider,
            this::logout,
            this::navigateToProfile,
            client.server
        );

        setupEventListeners();
    }

    private void setupEventListeners() {
        dashboardPanel.getRefreshButton().addActionListener(e -> refreshDeliveries(true));
        dashboardPanel.getAcceptButton().addActionListener(e -> acceptSelectedDelivery());
        dashboardPanel.getRejectButton().addActionListener(e -> rejectSelectedDelivery());
        dashboardPanel.getMarkDeliveredButton().addActionListener(e -> markSelectedDelivered());
    }

    private void acceptSelectedDelivery() {
        int row = dashboardPanel.getSelectedAvailableRow();
        if (row < 0 || row >= availableDeliveries.size()) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Please select an available delivery to accept.",
                "Deliveries",
                JOptionPane.WARNING_MESSAGE
            );
            return;
        }
        OrderEntry entry = availableDeliveries.get(row);
        long riderId = client.getContext().actor.getUuid();
        try {
            boolean accepted = client.server.acceptDelivery(riderId, entry.orderId);
            if (accepted) {
                refreshDeliveries(false);
                JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Accepted delivery for Order #" + entry.orderId + ".",
                    "Delivery Accepted",
                    JOptionPane.INFORMATION_MESSAGE
                );
            }
        } catch (OrderAlreadyCancelledException ex) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Order was already cancelled.",
                "Deliveries",
                JOptionPane.WARNING_MESSAGE
            );
            refreshDeliveries(false);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Failed to accept delivery: " + ex.getMessage(),
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void rejectSelectedDelivery() {
        int row = dashboardPanel.getSelectedAvailableRow();
        if (row < 0 || row >= availableDeliveries.size()) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Please select an available delivery to reject.",
                "Deliveries",
                JOptionPane.WARNING_MESSAGE
            );
            return;
        }
        OrderEntry entry = availableDeliveries.get(row);
        long riderId = client.getContext().actor.getUuid();
        try {
            client.server.rejectDelivery(riderId, entry.orderId);
            refreshDeliveries(false);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Failed to reject delivery: " + ex.getMessage(),
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void markSelectedDelivered() {
        int row = dashboardPanel.getSelectedCurrentRow();
        if (row < 0 || row >= currentDeliveries.size()) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Please select a current delivery to mark as delivered.",
                "Deliveries",
                JOptionPane.WARNING_MESSAGE
            );
            return;
        }
        OrderEntry entry = currentDeliveries.get(row);
        long riderId = client.getContext().actor.getUuid();
        try {
            client.server.updateOrderStatus(riderId, entry.orderId, Order.Status.DELIVERED);
            refreshDeliveries(false);
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Order #" + entry.orderId + " marked as delivered!",
                "Delivered",
                JOptionPane.INFORMATION_MESSAGE
            );
        } catch (IOException | OrderAlreadyCancelledException | IllegalStateException ex) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Failed to update delivery: " + ex.getMessage(),
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void refreshDeliveries(boolean showFeedback) {
        try {
            long riderId = client.getContext().actor.getUuid();
            availableDeliveries = new ArrayList<>(client.server.getAvailableDeliveriesForRider(riderId));

            List<OrderEntry> managed = client.server.getManagedOrders(riderId);
            currentDeliveries = managed.stream()
                .filter(o -> o.status == Order.Status.DELIVERY)
                .toList();
            deliveryHistory = managed.stream()
                .filter(o -> o.status == Order.Status.DELIVERED
                    || o.status == Order.Status.RECEIVED
                    || o.status == Order.Status.CANCELLED)
                .toList();

            dashboardPanel.setAvailableDeliveries(availableDeliveries);
            dashboardPanel.setCurrentDeliveries(currentDeliveries);
            dashboardPanel.setDeliveryHistory(deliveryHistory);

            if (showFeedback) {
                JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Deliveries refreshed successfully.",
                    "Success",
                    JOptionPane.INFORMATION_MESSAGE
                );
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Failed to refresh deliveries: " + ex.getMessage(),
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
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
    }

    @Override
    public void onExit() {}

    @Override
    public void onSuspend() {}

    @Override
    public void onResume() {
        syncAvailability();
        refreshDeliveries(false);
    }
}

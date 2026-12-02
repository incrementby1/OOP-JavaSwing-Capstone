package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Actor;
import morsel.model.data.OrderEntry;
import morsel.model.data.UserEntry;
import morsel.view.AdminDashboardPanel;

import javax.swing.*;
import java.util.HashMap;
import java.util.List;

/**
 * Admin dashboard state for the client application.
 * Provides system management capabilities.
 */
public class ClientAdminDashboardState extends ClientState {

    private final AdminDashboardPanel dashboardPanel;
    private final Client client;

    public ClientAdminDashboardState(Client client) {
        super(client, Client.State.ADMIN_DASHBOARD);
        this.client = client;

        Actor admin = client.getContext().actor;
        this.dashboardPanel = new AdminDashboardPanel(
            admin,
            this::logout,
            this::navigateToProfile,
            client.server
        );

        setupEventListeners();
    }

    private void setupEventListeners() {
        dashboardPanel.getRefreshUsersButton().addActionListener(e -> refreshUsers(true));
        dashboardPanel.getRefreshOrdersButton().addActionListener(e -> refreshOrders(true));
        dashboardPanel.getRefreshRidersButton().addActionListener(e -> dashboardPanel.refreshActiveRiders());
    }

    private void refreshUsers(boolean showFeedback) {
        try {
            HashMap<String, UserEntry> users = client.server.getAllUsers();
            StringBuilder sb = new StringBuilder();
            for (UserEntry entry : users.values()) {
                sb.append(String.format("ID: %-4d | User: %-20s | Role: %s\n",
                    entry.uuid, entry.username, entry.role));
            }
            if (sb.length() == 0) {
                sb.append("No users found.");
            }
            dashboardPanel.setUsersText(sb.toString());
            refreshSystemStats();

            if (showFeedback) {
                JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Users refreshed successfully.",
                    "Success",
                    JOptionPane.INFORMATION_MESSAGE
                );
            }
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                dashboardPanel,
                "Failed to refresh users: " + ex.getMessage(),
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void refreshOrders(boolean showFeedback) {
        try {
            List<OrderEntry> orders = client.server.getAllOrders();
            StringBuilder sb = new StringBuilder();
            for (OrderEntry entry : orders) {
                double total = entry.order != null ? entry.order.totalPrice : 0.0;
                sb.append(String.format("Order #%-4d | Status: %-18s | Customer: %-4d | Merchant: %-4d | Rider: %-4d | Total: $%.2f\n",
                    entry.orderId, entry.status, entry.customerId, entry.merchantId, entry.riderId, total));
            }
            if (sb.length() == 0) {
                sb.append("No orders found.");
            }
            dashboardPanel.setOrdersText(sb.toString());
            refreshSystemStats();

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

    private void refreshSystemStats() {
        try {
            HashMap<String, UserEntry> users = client.server.getAllUsers();
            List<OrderEntry> orders = client.server.getAllOrders();
            long merchants = users.values().stream()
                .filter(u -> u.role == Actor.Role.MERCHANT)
                .count();
            dashboardPanel.setSystemStats(users.size(), orders.size(), (int) merchants);
        } catch (Exception ignored) {}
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
        refreshUsers(false);
        refreshOrders(false);
        dashboardPanel.refreshActiveRiders();
    }

    @Override
    public void onExit() {}

    @Override
    public void onSuspend() {}

    @Override
    public void onResume() {
        refreshUsers(false);
        refreshOrders(false);
        dashboardPanel.refreshActiveRiders();
    }
}

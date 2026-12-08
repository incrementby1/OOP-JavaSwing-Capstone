package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Actor;
import morsel.model.data.OrderEntry;
import morsel.view.AdminDashboardPanel;
import morsel.view.UiComponents;

import javax.swing.*;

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
        dashboardPanel.getRefreshUsersButton()
                .addActionListener(e -> refreshUsers(true));

        dashboardPanel.getRefreshOrdersButton()
                .addActionListener(e -> refreshOrders(true));

        dashboardPanel.getViewOrderDetailsButton()
                .addActionListener(e -> viewSelectedOrderDetails());
    }

    private void viewSelectedOrderDetails() {
        OrderEntry selected = dashboardPanel.getSelectedOrder();
        if (selected == null) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Please select an order to view.",
                    "Orders",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }
        UiComponents.showOrderDetailsDialog(dashboardPanel, selected, dashboardPanel.getLoadedUserNames());
    }

    private void refreshUsers(boolean showFeedback) {
        try {
            dashboardPanel.refreshUsers();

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
            dashboardPanel.refreshOrders();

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
        dashboardPanel.startRiderRefreshTimer();
    }

    @Override
    public void onExit() {
        dashboardPanel.stopRiderRefreshTimer();
    }

    @Override
    public void onSuspend() {
        dashboardPanel.stopRiderRefreshTimer();
    }

    @Override
    public void onResume() {
        dashboardPanel.refreshUserDisplay();
        refreshUsers(false);
        refreshOrders(false);
        dashboardPanel.refreshActiveRiders();
        dashboardPanel.startRiderRefreshTimer();
    }
}

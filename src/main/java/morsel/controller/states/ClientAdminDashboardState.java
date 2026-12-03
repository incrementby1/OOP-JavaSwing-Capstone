package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Actor;
import morsel.view.AdminDashboardPanel;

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
                .addActionListener(e -> refreshUsers());

        dashboardPanel.getRefreshOrdersButton()
                .addActionListener(e -> refreshOrders());
    }

    private void refreshUsers() {
        try {
            dashboardPanel.refreshUsers();

            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Users refreshed successfully.",
                    "Success",
                    JOptionPane.INFORMATION_MESSAGE
            );

        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Failed to refresh users: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void refreshOrders() {
        try {
            dashboardPanel.refreshOrders();

            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Orders refreshed successfully.",
                    "Success",
                    JOptionPane.INFORMATION_MESSAGE
            );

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
        refreshUsers();
        refreshOrders();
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
        refreshUsers();
        refreshOrders();
        dashboardPanel.refreshActiveRiders();
        dashboardPanel.startRiderRefreshTimer();
    }
}

package morsel.view;

import morsel.controller.Server;
import morsel.model.actors.Actor;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;

/**
 * Admin dashboard panel for system management.
 */
public class AdminDashboardPanel extends BaseDashboardPanel {

    private final Server server;

    private JTextArea usersTextArea;
    private JTextArea ordersTextArea;

    private JButton refreshUsersButton;
    private JButton refreshOrdersButton;

    private JLabel totalUsersLabel;
    private JLabel totalOrdersLabel;
    private JLabel activeRidersLabel;
    private JLabel activeMerchantsLabel;

    private Timer riderRefreshTimer;

    public AdminDashboardPanel(
            Actor admin,
            Runnable onLogout,
            Runnable onProfile,
            Server server) {

        super(admin, onLogout, onProfile);
        this.server = server;
    }

    @Override
    protected String getDashboardTitle() {
        return "Admin Dashboard";
    }

    @Override
    protected String getActorDisplayName() {
        return "Admin";
    }

    @Override
    protected JPanel createMainContent() {

        JPanel mainPanel = new JPanel(new BorderLayout());

        JTabbedPane tabbedPane = new JTabbedPane();

        // ==============================
        // USERS TAB
        // ==============================

        JPanel usersPanel = new JPanel(new BorderLayout());
        usersPanel.setBorder(
                BorderFactory.createEmptyBorder(10, 0, 0, 0)
        );

        JPanel usersHeaderPanel = new JPanel(new BorderLayout());

        JLabel usersLabel = new JLabel("System Users");
        usersLabel.setFont(
                new Font("Segoe UI", Font.BOLD, 16)
        );

        usersHeaderPanel.add(usersLabel, BorderLayout.WEST);

        refreshUsersButton = new JButton("Refresh Users");
        usersHeaderPanel.add(refreshUsersButton, BorderLayout.EAST);

        usersPanel.add(usersHeaderPanel, BorderLayout.NORTH);

        usersTextArea = new JTextArea();
        usersTextArea.setEditable(false);
        usersTextArea.setFont(
                new Font("Consolas", Font.PLAIN, 12)
        );

        usersPanel.add(
                new JScrollPane(usersTextArea),
                BorderLayout.CENTER
        );

        tabbedPane.addTab("Users", usersPanel);


        // ==============================
        // ORDERS TAB
        // ==============================

        JPanel ordersPanel = new JPanel(new BorderLayout());
        ordersPanel.setBorder(
                BorderFactory.createEmptyBorder(10, 0, 0, 0)
        );

        JPanel ordersHeaderPanel = new JPanel(new BorderLayout());

        JLabel ordersLabel = new JLabel("All Orders");
        ordersLabel.setFont(
                new Font("Segoe UI", Font.BOLD, 16)
        );

        ordersHeaderPanel.add(ordersLabel, BorderLayout.WEST);

        refreshOrdersButton = new JButton("Refresh Orders");
        ordersHeaderPanel.add(refreshOrdersButton, BorderLayout.EAST);

        ordersPanel.add(ordersHeaderPanel, BorderLayout.NORTH);

        ordersTextArea = new JTextArea();
        ordersTextArea.setEditable(false);
        ordersTextArea.setFont(
                new Font("Consolas", Font.PLAIN, 12)
        );

        ordersPanel.add(
                new JScrollPane(ordersTextArea),
                BorderLayout.CENTER
        );

        tabbedPane.addTab("Orders", ordersPanel);


        // ==============================
        // SYSTEM TAB
        // ==============================

        JPanel systemPanel = new JPanel(new BorderLayout());
        systemPanel.setBorder(
                BorderFactory.createEmptyBorder(10, 0, 0, 0)
        );

        JLabel systemLabel = new JLabel("System Information");
        systemPanel.add(systemLabel, BorderLayout.NORTH);

        JPanel systemInfoPanel = new JPanel(new GridBagLayout());
        systemInfoPanel.setBorder(
                BorderFactory.createEmptyBorder(20, 0, 0, 0)
        );

        GridBagConstraints gbc = new GridBagConstraints();

        gbc.insets = new Insets(10, 20, 10, 20);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.gridx = 0;
        gbc.gridy = 0;

        totalUsersLabel = new JLabel("Total Users: 0");
        systemInfoPanel.add(totalUsersLabel, gbc);

        gbc.gridy++;

        totalOrdersLabel = new JLabel("Total Orders: 0");
        systemInfoPanel.add(totalOrdersLabel, gbc);

        gbc.gridy++;

        activeRidersLabel = new JLabel("Active Riders: 0");
        systemInfoPanel.add(activeRidersLabel, gbc);

        gbc.gridy++;

        activeMerchantsLabel = new JLabel("Active Merchants: 0");
        systemInfoPanel.add(activeMerchantsLabel, gbc);

        systemPanel.add(
                systemInfoPanel,
                BorderLayout.CENTER
        );

        tabbedPane.addTab("System", systemPanel);

        mainPanel.add(tabbedPane, BorderLayout.CENTER);

        return mainPanel;
    }


    // ==============================
    // DASHBOARD REFRESH
    // ==============================

    @Override
    protected void onDashboard() {
        refreshUsers();
        refreshOrders();
        refreshActiveRiders();
    }


    public void refreshUsers() {
        try {
            var users = server.getAllUsers();

            StringBuilder sb = new StringBuilder();

            sb.append("===== SYSTEM USERS =====\n\n");

            for (var entry : users.values()) {
                sb.append("Username: ")
                        .append(entry.username)
                        .append("\n");

                sb.append("Role: ")
                        .append(entry.role)
                        .append("\n");

                sb.append("UUID: ")
                        .append(entry.uuid)
                        .append("\n");

                sb.append("-------------------------\n");
            }

            if (users.isEmpty()) {
                sb.append("No registered users found.");
            }

            usersTextArea.setText(sb.toString());

            totalUsersLabel.setText("Total Users: " + users.size());

        } catch (IOException e) {
            usersTextArea.setText(
                    "Error loading users: " + e.getMessage()
            );
            e.printStackTrace();
        }
    }


    public void refreshOrders() {

        ordersTextArea.setText("Loading orders...");

        // Existing placeholder implementation.
        ordersTextArea.setText(
                "No orders loaded.\n\n" +
                        "Click 'Refresh Orders' to load order data."
        );
    }


    /**
     * Refreshes the active rider count using the server.
     */
    public void refreshActiveRiders() {

        try {

            int count = server.getActiveRiders().size();

            activeRidersLabel.setText(
                    "Active Riders: " + count
            );

        } catch (IOException e) {

            System.err.println(
                    "Failed to retrieve active riders: "
                            + e.getMessage()
            );
        }
    }


    /**
     * Starts automatic rider count refresh every 3 seconds.
     */
    public void startRiderRefreshTimer() {

        if (riderRefreshTimer == null) {

            riderRefreshTimer = new Timer(
                    3000,
                    e -> refreshActiveRiders()
            );

            riderRefreshTimer.setInitialDelay(3000);
        }

        if (!riderRefreshTimer.isRunning()) {
            riderRefreshTimer.start();
        }
    }


    /**
     * Stops the automatic rider count refresh.
     */
    public void stopRiderRefreshTimer() {

        if (riderRefreshTimer != null) {

            riderRefreshTimer.stop();
        }
    }


    // ==============================
    // SYSTEM STATISTICS
    // ==============================

    public void setSystemStats(
            int totalUsers,
            int totalOrders,
            int activeMerchants) {

        totalUsersLabel.setText(
                "Total Users: " + totalUsers
        );

        totalOrdersLabel.setText(
                "Total Orders: " + totalOrders
        );

        activeMerchantsLabel.setText(
                "Active Merchants: " + activeMerchants
        );
    }


    // ==============================
    // TEXT CONTENT
    // ==============================

    public void setUsersText(String text) {
        usersTextArea.setText(text);
    }

    public void setOrdersText(String text) {
        ordersTextArea.setText(text);
    }


    // ==============================
    // BUTTON GETTERS
    // ==============================

    public JButton getRefreshUsersButton() {
        return refreshUsersButton;
    }

    public JButton getRefreshOrdersButton() {
        return refreshOrdersButton;
    }
}

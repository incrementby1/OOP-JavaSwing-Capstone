
package morsel.view;

import morsel.model.actors.Actor;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.FlatDarkLaf;
import morsel.view.RiderDashboardPanel;
import java.awt.*;
import javax.swing.*;

/**
 * Base dashboard panel with common navigation sidebar.
 * All dashboard panels should extend this for consistent navigation.
 */
public abstract class BaseDashboardPanel extends JPanel {

    protected final Actor actor;
    protected final Runnable onLogout;
    protected final Runnable onProfile;

    private JPanel navigationPanel;
    private JPanel contentPanel;

    // THEME SETTINGS
    private boolean darkMode = false;

    public BaseDashboardPanel(Actor actor, Runnable onLogout, Runnable onProfile) {
        this.actor = actor;
        this.onLogout = onLogout;
        this.onProfile = onProfile;

        setLayout(new BorderLayout());
        createNavigationPanel();
        createContentPanel();
    }

    private void createNavigationPanel() {
        navigationPanel = new JPanel();
        navigationPanel.setLayout(new BoxLayout(navigationPanel, BoxLayout.Y_AXIS));
        navigationPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        navigationPanel.setPreferredSize(new Dimension(200, 0));
        navigationPanel.setBackground(UIManager.getColor("Panel.background"));

        // Welcome label
        JLabel welcomeLabel = new JLabel("Welcome, " + getActorDisplayName());
        welcomeLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        welcomeLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        navigationPanel.add(welcomeLabel);
        navigationPanel.add(Box.createVerticalStrut(30));

        // Role label
        JLabel roleLabel = new JLabel("Role: " + actor.getRole().toString());
        roleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 14));
        roleLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
        navigationPanel.add(roleLabel);
        navigationPanel.add(Box.createVerticalStrut(40));

        // Dashboard button
        JButton dashboardButton = new JButton("Dashboard");
        dashboardButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        dashboardButton.setMaximumSize(new Dimension(180, 40));
        dashboardButton.addActionListener(e -> onDashboard());
        navigationPanel.add(dashboardButton);
        navigationPanel.add(Box.createVerticalStrut(10));

        // Profile button
        JButton profileButton = new JButton("Profile");
        profileButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        profileButton.setMaximumSize(new Dimension(180, 40));
        profileButton.addActionListener(e -> onProfile.run());
        navigationPanel.add(profileButton);
        navigationPanel.add(Box.createVerticalStrut(10));

        // Logout button
        JButton logoutButton = new JButton("Logout");
        logoutButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        logoutButton.setMaximumSize(new Dimension(180, 40));
        logoutButton.addActionListener(e -> {
            int confirm = JOptionPane.showConfirmDialog(
                    this,
                    "Are you sure you want to logout?",
                    "Logout",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.QUESTION_MESSAGE
            );

            if (confirm == JOptionPane.YES_OPTION) {
                onLogout.run();
            }
        });
        navigationPanel.add(logoutButton);

        // THEME TOGGLE BUTTON
        navigationPanel.add(Box.createVerticalStrut(10));

        JButton themeButton = createThemeToggle();
        themeButton.setAlignmentX(Component.CENTER_ALIGNMENT);
        themeButton.setMaximumSize(new Dimension(180, 40));

        navigationPanel.add(themeButton);

        add(navigationPanel, BorderLayout.WEST);
    }

    private void createContentPanel() {
        contentPanel = new JPanel(new BorderLayout());
        contentPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // Add header
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));

        JLabel titleLabel = new JLabel(getDashboardTitle());
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 24));
        headerPanel.add(titleLabel, BorderLayout.WEST);

        contentPanel.add(headerPanel, BorderLayout.NORTH);
        contentPanel.add(createMainContent(), BorderLayout.CENTER);

        add(contentPanel, BorderLayout.CENTER);
    }

    /**
     * Override to provide dashboard-specific main content.
     */
    protected abstract JPanel createMainContent();

    /**
     * Override to provide dashboard title.
     */
    protected abstract String getDashboardTitle();

    /**
     * Get display name for the actor.
     */
    protected String getActorDisplayName() {
        if (actor != null && actor.getUsername() != null
                && !actor.getUsername().isBlank()) {
            return actor.getUsername();
        }
        return "User";
    }

    /**
     * Called when dashboard button is clicked.
     */
    protected abstract void onDashboard();


    // ==========================================
    // THEME SETTINGS
    // ==========================================

    /**
     * Toggle between light and dark themes.
     */

    private void toggleTheme() {

        boolean newDarkMode = !darkMode;

        try {

            boolean success;

            if (newDarkMode) {
                success = FlatDarkLaf.setup();
            } else {
                success = FlatLightLaf.setup();
            }

            if (success) {

                darkMode = newDarkMode;

                // Refresh all open Swing windows
                for (Window window : Window.getWindows()) {

                    SwingUtilities.updateComponentTreeUI(window);

                    window.revalidate();
                    window.repaint();
                }

                // Refresh Rider Dashboard custom components
                if (this instanceof RiderDashboardPanel) {

                    RiderDashboardPanel riderPanel =
                            (RiderDashboardPanel) this;

                    riderPanel.refreshTableTheme();
                    riderPanel.refreshAvailabilityTheme();
                }

                // Refresh this dashboard
                revalidate();
                repaint();
            }

        } catch (Exception e) {

            e.printStackTrace();

            JOptionPane.showMessageDialog(
                    this,
                    "Unable to change theme: " + e.getMessage(),
                    "Theme Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }


    /**
     * Create the theme toggle button.
     */

    private JButton createThemeToggle() {

        JButton themeButton = new JButton("🌙 Dark Mode");

        // Keep the button consistent with the Morsel theme
        themeButton.setFocusPainted(false);
        themeButton.setFocusable(false);

        themeButton.putClientProperty(
                "FlatLaf.style",
                "background: #F4A989;"
                        + "foreground: #342824;"
                        + "focusedBackground: #F4A989;"
                        + "hoverBackground: #E99070;"
                        + "pressedBackground: #E99070;"
        );

        themeButton.addActionListener(e -> {

            toggleTheme();

            themeButton.setText(
                    darkMode ? "☀ Light Mode" : "🌙 Dark Mode"
            );

            // Remove any lingering focus highlight
            themeButton.setFocusable(false);
            themeButton.repaint();
        });

        return themeButton;
    }


}

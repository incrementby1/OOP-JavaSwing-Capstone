package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;
import morsel.model.actors.Actor;

import javax.swing.*;
import java.awt.*;

/**
 * Base dashboard panel with Stitch-aligned persistent sidebar rail and header shell.
 */
public abstract class BaseDashboardPanel extends JPanel {

    protected final Actor actor;
    protected final Runnable onLogout;
    protected final Runnable onProfile;

    private JLabel welcomeLabel;
    private JButton themeButton;

    public BaseDashboardPanel(Actor actor, Runnable onLogout, Runnable onProfile) {
        this.actor = actor;
        this.onLogout = onLogout;
        this.onProfile = onProfile;

        setLayout(new BorderLayout());
        createNavigationPanel();
        createContentPanel();
    }

    private void createNavigationPanel() {
        JPanel navigationPanel = new JPanel(new BorderLayout(0, 16));
        navigationPanel.setBorder(BorderFactory.createEmptyBorder(20, 16, 20, 16));
        navigationPanel.setPreferredSize(new Dimension(212, 0));
        navigationPanel.putClientProperty(
                FlatClientProperties.STYLE,
                "background: $Morsel.sidebarBackground; border: 0,0,0,1, $Component.borderColor"
        );

        // Top section: Brand + Identity + Primary Nav
        JPanel topStack = new JPanel();
        topStack.setOpaque(false);
        topStack.setLayout(new BoxLayout(topStack, BoxLayout.Y_AXIS));

        JPanel brandRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandRow.setOpaque(false);
        brandRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel logoIcon = new JLabel(ImageUtils.loadThumbnail("icons/icon-192.png", 28, 28));
        JLabel brandName = new JLabel("Morsel");
        brandName.setFont(new Font("Segoe UI", Font.BOLD, 17));
        brandRow.add(logoIcon);
        brandRow.add(brandName);
        topStack.add(brandRow);
        topStack.add(Box.createVerticalStrut(14));

        welcomeLabel = new JLabel("Welcome, " + getActorDisplayName());
        welcomeLabel.setFont(new Font("Segoe UI", Font.BOLD, 15));
        welcomeLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        topStack.add(welcomeLabel);
        topStack.add(Box.createVerticalStrut(3));

        JLabel roleLabel = new JLabel("Role: " + actor.getRole().toString());
        roleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        roleLabel.putClientProperty(FlatClientProperties.STYLE, "foreground: $Morsel.secondaryForeground");
        roleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        topStack.add(roleLabel);
        topStack.add(Box.createVerticalStrut(14));

        JSeparator topSep = new JSeparator();
        topSep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        topSep.setAlignmentX(Component.LEFT_ALIGNMENT);
        topStack.add(topSep);
        topStack.add(Box.createVerticalStrut(14));

        JButton dashboardButton = createSidebarButton("Dashboard", true);
        dashboardButton.addActionListener(e -> onDashboard());
        topStack.add(dashboardButton);
        topStack.add(Box.createVerticalStrut(8));

        JButton profileButton = createSidebarButton("Profile", false);
        profileButton.addActionListener(e -> onProfile.run());
        topStack.add(profileButton);
        topStack.add(Box.createVerticalStrut(8));

        JButton logoutButton = createSidebarButton("Logout", false);
        logoutButton.addActionListener(e -> {
            if (UiComponents.confirm(this, "Logout", "Are you sure you want to logout?")) {
                onLogout.run();
            }
        });
        topStack.add(logoutButton);
        navigationPanel.add(topStack, BorderLayout.NORTH);

        // Bottom utility: divider + theme toggle
        JPanel bottomUtility = new JPanel();
        bottomUtility.setOpaque(false);
        bottomUtility.setLayout(new BoxLayout(bottomUtility, BoxLayout.Y_AXIS));

        JSeparator bottomSep = new JSeparator();
        bottomSep.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        bottomSep.setAlignmentX(Component.LEFT_ALIGNMENT);
        bottomUtility.add(bottomSep);
        bottomUtility.add(Box.createVerticalStrut(12));

        themeButton = ThemeManager.createThemeToggleButton(this, () -> {
            onThemeChanged();
            revalidate();
            repaint();
        });
        themeButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        themeButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        bottomUtility.add(themeButton);

        navigationPanel.add(bottomUtility, BorderLayout.SOUTH);
        add(navigationPanel, BorderLayout.WEST);
    }

    private JButton createSidebarButton(String text, boolean active) {
        JButton btn = new JButton(text);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        btn.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        if (active) {
            btn.putClientProperty(
                    FlatClientProperties.STYLE,
                    "background: $Morsel.navActiveBackground; foreground: $Morsel.navActiveForeground; font: bold"
            );
        } else {
            btn.putClientProperty(
                    FlatClientProperties.STYLE,
                    "background: $Morsel.navItemBackground; border: 1,1,1,1, $Component.borderColor"
            );
        }
        return btn;
    }

    private void createContentPanel() {
        JPanel contentPanel = new JPanel(new BorderLayout());
        contentPanel.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));

        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setOpaque(false);
        headerPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 14, 0));

        JLabel titleLabel = new JLabel(getDashboardTitle());
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 26));
        headerPanel.add(titleLabel, BorderLayout.WEST);

        JLabel roleBadge = new JLabel(actor.getRole().name() + " WORKSPACE");
        roleBadge.setFont(new Font("Segoe UI", Font.BOLD, 11));
        roleBadge.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        roleBadge.putClientProperty(
                FlatClientProperties.STYLE,
                "background: $Morsel.toolbarBackground; foreground: $Morsel.secondaryForeground"
        );
        headerPanel.add(roleBadge, BorderLayout.EAST);

        contentPanel.add(headerPanel, BorderLayout.NORTH);
        contentPanel.add(createMainContent(), BorderLayout.CENTER);
        add(contentPanel, BorderLayout.CENTER);
    }

    public void refreshUserDisplay() {
        if (welcomeLabel != null) {
            welcomeLabel.setText("Welcome, " + getActorDisplayName());
        }
        ThemeManager.syncToggleButtonLabel(themeButton);
    }

    protected void onThemeChanged() {}

    protected abstract JPanel createMainContent();

    protected abstract String getDashboardTitle();

    protected String getActorDisplayName() {
        if (actor != null && actor.getUsername() != null && !actor.getUsername().isBlank()) {
            return actor.getUsername();
        }
        return "User";
    }

    protected abstract void onDashboard();
}

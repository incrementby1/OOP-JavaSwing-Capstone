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
        navigationPanel.setPreferredSize(new Dimension(198, 0));
        navigationPanel.putClientProperty(
                FlatClientProperties.STYLE,
                "background: $Morsel.sidebarBackground; border: 0,0,0,1, $Component.borderColor"
        );

        JPanel innerRail = new JPanel(new BorderLayout(0, 16));
        innerRail.setOpaque(false);
        innerRail.setBorder(BorderFactory.createEmptyBorder(18, 14, 18, 14));

        JPanel topStack = new JPanel();
        topStack.setOpaque(false);
        topStack.setLayout(new BoxLayout(topStack, BoxLayout.Y_AXIS));

        JPanel brandRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        brandRow.setOpaque(false);
        brandRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel logoIcon = new JLabel(ImageUtils.loadThumbnail("icons/icon-192.png", 30, 30));
        JLabel brandName = new JLabel("Morsel");
        brandName.setFont(new Font("Segoe UI", Font.BOLD, 17));
        brandRow.add(logoIcon);
        brandRow.add(brandName);
        topStack.add(brandRow);
        topStack.add(Box.createVerticalStrut(14));

        welcomeLabel = new JLabel("Welcome, " + getActorDisplayName());
        welcomeLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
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

        JButton dashboardButton = createSidebarButton("Dashboard", UiIcons.of(UiIcons.Kind.DASHBOARD), true);
        dashboardButton.addActionListener(e -> onDashboard());
        topStack.add(dashboardButton);
        topStack.add(Box.createVerticalStrut(8));

        JButton profileButton = createSidebarButton("Profile", UiIcons.of(UiIcons.Kind.PROFILE), false);
        profileButton.addActionListener(e -> onProfile.run());
        topStack.add(profileButton);
        topStack.add(Box.createVerticalStrut(8));

        JButton logoutButton = createSidebarButton("Logout", UiIcons.of(UiIcons.Kind.LOGOUT), false);
        logoutButton.addActionListener(e -> {
            if (UiComponents.confirm(this, "Logout", "Are you sure you want to logout?")) {
                onLogout.run();
            }
        });
        topStack.add(logoutButton);
        innerRail.add(topStack, BorderLayout.NORTH);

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
        themeButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        bottomUtility.add(themeButton);

        innerRail.add(bottomUtility, BorderLayout.SOUTH);
        navigationPanel.add(innerRail, BorderLayout.CENTER);
        add(navigationPanel, BorderLayout.WEST);
    }

    private JButton createSidebarButton(String text, Icon icon, boolean active) {
        JButton btn = new JButton(text, icon);
        btn.setIconTextGap(10);
        btn.setHorizontalAlignment(SwingConstants.LEFT);
        btn.setAlignmentX(Component.LEFT_ALIGNMENT);
        btn.setMaximumSize(new Dimension(Integer.MAX_VALUE, 36));
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        if (active) {
            btn.putClientProperty(
                    FlatClientProperties.STYLE,
                    "background: $Morsel.navActiveBackground; hoverBackground: $Morsel.navActiveHoverBg; pressedBackground: $Morsel.navActivePressedBg; foreground: $Morsel.navActiveForeground; margin: 7,12,7,12; font: bold"
            );
        } else {
            btn.putClientProperty(
                    FlatClientProperties.STYLE,
                    "background: $Morsel.navItemBackground; hoverBackground: $Button.hoverBackground; pressedBackground: $Button.pressedBackground; foreground: $Label.foreground; margin: 7,12,7,12"
            );
        }
        return btn;
    }

    private void createContentPanel() {
        JPanel contentPanel = new JPanel(new BorderLayout());
        contentPanel.setBorder(BorderFactory.createEmptyBorder(26, 32, 26, 32));

        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setOpaque(false);
        headerPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 16, 0));

        JLabel titleLabel = new JLabel(getDashboardTitle());
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 26));
        headerPanel.add(titleLabel, BorderLayout.WEST);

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

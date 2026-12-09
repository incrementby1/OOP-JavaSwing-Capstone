package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;
import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import javax.swing.*;
import java.awt.*;
import java.util.prefs.Preferences;

/**
 * Centralizes FlatLaf Light/Dark theme setup, persistence, and live UI updates.
 */
public final class ThemeManager {

    private static final String PREF_DARK_MODE = "morsel.darkMode";
    private static final Preferences PREFS = Preferences.userNodeForPackage(ThemeManager.class);

    private ThemeManager() {
    }

    /**
     * Registers Morsel's custom FlatLaf defaults and applies the persisted Light or Dark theme.
     */
    public static void initializeTheme() {
        FlatLaf.registerCustomDefaultsSource("themes");
        boolean dark = PREFS.getBoolean(PREF_DARK_MODE, false);
        applyTheme(dark, false);
    }

    /**
     * Returns whether the active Look and Feel is dark.
     */
    public static boolean isDarkMode() {
        return FlatLaf.isLafDark();
    }

    /**
     * Toggles between Peach Light and Espresso Dark themes and persists the selection.
     */
    public static boolean toggleTheme(Component parent) {
        boolean nextDark = !isDarkMode();
        try {
            if (!applyTheme(nextDark, true)) {
                return false;
            }
            PREFS.putBoolean(PREF_DARK_MODE, nextDark);
            return true;
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(
                    parent,
                    "Unable to change theme: " + ex.getMessage(),
                    "Theme Error",
                    JOptionPane.ERROR_MESSAGE
            );
            return false;
        }
    }

    /**
     * Applies either FlatDarkLaf or FlatLightLaf and updates all Swing windows.
     */
    public static boolean applyTheme(boolean dark, boolean refreshWindows) {
        boolean success = dark ? FlatDarkLaf.setup() : FlatLightLaf.setup();
        if (success && refreshWindows) {
            FlatLaf.updateUI();
            syncAllThemeToggleButtons();
        }
        return success;
    }

    /**
     * Re-applies the active Look and Feel and toggle button labels to a component hierarchy
     * (such as a previously detached panel restored from the navigation stack).
     */
    public static void refreshHierarchy(Component root) {
        if (root == null) {
            return;
        }
        SwingUtilities.updateComponentTreeUI(root);
        syncButtonsInHierarchy(root);
        if (root instanceof BaseDashboardPanel dashboard) {
            dashboard.onThemeChanged();
        }
        root.revalidate();
        root.repaint();
    }

    /**
     * Creates a theme toggle button whose label stays synced with FlatLaf.isLafDark().
     */
    public static JButton createThemeToggleButton(Component parent, Runnable afterToggle) {
        JButton button = new JButton();
        button.setFocusPainted(false);
        button.setIconTextGap(8);
        button.putClientProperty(
                FlatClientProperties.STYLE,
                "background: $Morsel.accentButtonBg; hoverBackground: $Morsel.accentButtonHoverBg; pressedBackground: $Morsel.accentButtonPressedBg; foreground: $Morsel.accentButtonFg; font: bold"
        );
        syncToggleButtonLabel(button);

        button.addActionListener(e -> {
            if (toggleTheme(parent)) {
                syncAllThemeToggleButtons();
                if (afterToggle != null) {
                    afterToggle.run();
                }
            }
        });
        return button;
    }

    /**
     * Updates the label and vector icon of a theme toggle button to match the active theme.
     */
    public static void syncToggleButtonLabel(JButton button) {
        if (button != null) {
            boolean dark = isDarkMode();
            button.setText(dark ? "Light Mode" : "Dark Mode");
            button.setIcon(UiIcons.of(dark ? UiIcons.Kind.SUN : UiIcons.Kind.MOON));
        }
    }

    private static void syncAllThemeToggleButtons() {
        for (Window window : Window.getWindows()) {
            syncButtonsInHierarchy(window);
        }
    }

    private static void syncButtonsInHierarchy(Component component) {
        if (component instanceof JButton btn) {
            String text = btn.getText();
            if ("Light Mode".equals(text) || "Dark Mode".equals(text)) {
                syncToggleButtonLabel(btn);
            }
        }
        if (component instanceof Container container) {
            for (Component child : container.getComponents()) {
                syncButtonsInHierarchy(child);
            }
        }
    }
}

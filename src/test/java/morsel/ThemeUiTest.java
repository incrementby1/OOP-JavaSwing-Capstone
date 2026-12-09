package morsel;

import morsel.controller.Client;
import morsel.controller.Server;
import morsel.controller.states.ClientCustomerHomeState;
import morsel.controller.states.ClientProfileState;
import morsel.model.actors.Customer;
import morsel.view.AuthPanel;
import morsel.view.CustomerDashboardPanel;
import morsel.view.ProfilePanel;
import morsel.view.ThemeManager;
import morsel.view.UiBuilder;
import morsel.view.UiComponents;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.nio.file.Path;
import java.util.prefs.Preferences;

import static org.junit.jupiter.api.Assertions.*;

class ThemeUiTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void restoreLightTheme() throws Exception {
        SwingUtilities.invokeAndWait(() -> ThemeManager.applyTheme(false, false));
    }

    @Test
    void lightAndDarkThemesHaveDistinctSelectionAndTabTokens() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ThemeManager.initializeTheme();

            assertTrue(ThemeManager.applyTheme(false, false));
            assertEquals(new Color(0x3B, 0x1B, 0x08), UIManager.getColor("ComboBox.selectionForeground"));
            assertEquals(new Color(0x3B, 0x1B, 0x08), UIManager.getColor("TextField.selectionForeground"));
            assertEquals(new Color(0x3B, 0x1B, 0x08), UIManager.getColor("PasswordField.selectionForeground"));
            assertEquals(new Color(0x3B, 0x1B, 0x08), UIManager.getColor("MenuItem.selectionForeground"));
            assertTrue(contrastRatio(
                    UIManager.getColor("TextField.background"),
                    UIManager.getColor("TextField.placeholderForeground")
            ) >= 4.5);
            assertNotEquals(UIManager.getColor("Table.background"), UIManager.getColor("Table.selectionBackground"));
            assertNotNull(UIManager.getColor("Morsel.tabActiveBackground"));

            assertTrue(ThemeManager.applyTheme(true, false));
            assertEquals(new Color(0x3B, 0x1B, 0x08), UIManager.getColor("ComboBox.selectionForeground"));
            assertNotEquals(UIManager.getColor("Table.background"), UIManager.getColor("Table.selectionBackground"));
            assertNotEquals(
                    UIManager.getColor("Morsel.tabContainerBackground"),
                    UIManager.getColor("Morsel.tabActiveBackground")
            );
        });
    }

    @Test
    void tableHeaderAndFooterPreserveThemeAndPaddingAcrossToggles() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ThemeManager.initializeTheme();
            ThemeManager.applyTheme(false, false);

            UiBuilder.TableBundle bundle = UiBuilder.table("Order ID", "Status").statusColumn(1).build();
            JLabel footerCount = new JLabel("Showing 0 orders");
            JPanel card = UiBuilder.tableCard(bundle, footerCount, null);

            JFrame frame = new JFrame();
            try {
                frame.setContentPane(card);
                frame.pack();

                // Footer count label should reside inside an inner container with non-zero insets
                Container innerFooter = footerCount.getParent();
                assertNotNull(innerFooter);
                Insets innerInsets = ((JComponent) innerFooter).getInsets();
                assertTrue(innerInsets.left >= 16 && innerInsets.top >= 8,
                        "Expected preserved footer padding, got " + innerInsets);

                var header = bundle.table().getTableHeader();
                Component lightComp = header.getDefaultRenderer()
                        .getTableCellRendererComponent(bundle.table(), "Order ID", false, false, -1, 0);
                Color lightBg = lightComp.getBackground();

                assertTrue(ThemeManager.applyTheme(true, true));
                Component darkComp = header.getDefaultRenderer()
                        .getTableCellRendererComponent(bundle.table(), "Order ID", false, false, -1, 0);
                Color darkBg = darkComp.getBackground();
                assertNotEquals(lightBg, darkBg);

                assertTrue(ThemeManager.applyTheme(false, true));
                Component restoredComp = header.getDefaultRenderer()
                        .getTableCellRendererComponent(bundle.table(), "Order ID", false, false, -1, 0);
                assertEquals(lightBg, restoredComp.getBackground());
            } finally {
                frame.dispose();
            }
        });
    }

    @Test
    void customStyledButtonsKeepReadableContrastOnHoverAndPressInBothThemes() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            ThemeManager.initializeTheme();
            for (boolean dark : new boolean[]{false, true}) {
                ThemeManager.applyTheme(dark, false);

                JButton primary = UiComponents.stylePrimaryButton(new JButton("Primary"));
                JButton toggle = ThemeManager.createThemeToggleButton(null, null);
                ProfilePanel profile = new ProfilePanel(new Customer(1L), () -> {}, () -> {});
                JButton logout = findButtonByText(profile, "Logout");
                assertNotNull(logout);

                JPanel holder = new JPanel(new FlowLayout());
                holder.add(primary);
                holder.add(toggle);
                holder.add(logout);

                JFrame frame = new JFrame();
                try {
                    frame.setContentPane(holder);
                    frame.pack();

                    for (JButton btn : new JButton[]{primary, toggle, logout}) {
                        btn.getModel().setRollover(true);
                        Color hoverBg = sampleButtonBackground(btn);
                        assertTrue(contrastRatio(hoverBg, btn.getForeground()) >= 4.5,
                                "Low hover contrast for " + btn.getText() + " in dark=" + dark);

                        btn.getModel().setRollover(false);
                        btn.getModel().setPressed(true);
                        btn.getModel().setArmed(true);
                        Color pressedBg = sampleButtonBackground(btn);
                        assertTrue(contrastRatio(pressedBg, btn.getForeground()) >= 4.5,
                                "Low pressed contrast for " + btn.getText() + " in dark=" + dark);
                    }
                } finally {
                    frame.dispose();
                }
            }
        });
    }

    private static Color sampleButtonBackground(JButton btn) {
        BufferedImage img = new BufferedImage(btn.getWidth(), btn.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2 = img.createGraphics();
        btn.paint(g2);
        g2.dispose();
        return new Color(img.getRGB(4, 4), true);
    }

    private static double contrastRatio(Color c1, Color c2) {
        double l1 = relativeLuminance(c1);
        double l2 = relativeLuminance(c2);
        return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05);
    }

    private static double relativeLuminance(Color c) {
        double r = linearizeChannel(c.getRed() / 255.0);
        double g = linearizeChannel(c.getGreen() / 255.0);
        double b = linearizeChannel(c.getBlue() / 255.0);
        return 0.2126 * r + 0.7152 * g + 0.0722 * b;
    }

    private static double linearizeChannel(double v) {
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    private static JButton findButtonByText(Component root, String text) {
        if (root instanceof JButton btn && text.equals(btn.getText())) {
            return btn;
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                JButton found = findButtonByText(child, text);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    @Test
    void detachedPanelsUpdateThemeWhenReturningViaClientBacktrack() throws Exception {
        Preferences prefs = Preferences.userNodeForPackage(ThemeManager.class);
        boolean hadPref = prefs.get("morsel.darkMode", null) != null;
        boolean origPref = prefs.getBoolean("morsel.darkMode", false);

        Server server = new Server(tempDir.toString());
        server.run();

        SwingUtilities.invokeAndWait(() -> {
            ThemeManager.initializeTheme();
            ThemeManager.applyTheme(false, false);

            Client client = new Client(server);
            try {
                client.run();
                Customer customer = new Customer(2L);
                customer.setUsername("alice");
                client.getContext().actor = customer;

                ClientCustomerHomeState homeState = new ClientCustomerHomeState(client);
                client.transitionTo(homeState);
                client.transitionTo(new ClientProfileState(client));

                // Toggle to Dark Mode while ProfilePanel is active (CustomerDashboardPanel & AuthPanel are detached)
                JButton profileToggle = findThemeToggleButton(client.getMainFrame().getContentPane());
                assertNotNull(profileToggle);
                profileToggle.doClick();
                assertTrue(ThemeManager.isDarkMode());

                // Backtrack to CustomerDashboardPanel and verify its background & toggle button updated to Dark Mode
                client.backtrack(1);
                CustomerDashboardPanel dashboard = (CustomerDashboardPanel) homeState.getView();
                assertEquals(UIManager.getColor("Panel.background"), dashboard.getBackground());
                JButton dashToggle = findThemeToggleButton(dashboard);
                assertNotNull(dashToggle);
                assertEquals("Light Mode", dashToggle.getText());

                // Backtrack to AuthPanel and verify it also updated to Dark Mode
                client.backtrack(-1);
                AuthPanel authPanel = (AuthPanel) client.getMainFrame().getContentPane();
                assertEquals(UIManager.getColor("Panel.background"), authPanel.getBackground());
                JButton authToggle = findThemeToggleButton(authPanel);
                assertNotNull(authToggle);
                assertEquals("Light Mode", authToggle.getText());
            } finally {
                client.getMainFrame().setVisible(false);
                client.getMainFrame().dispose();
                if (hadPref) {
                    prefs.putBoolean("morsel.darkMode", origPref);
                } else {
                    prefs.remove("morsel.darkMode");
                }
            }
        });
    }

    private static JButton findThemeToggleButton(Component root) {
        if (root instanceof JButton btn
                && ("Dark Mode".equals(btn.getText()) || "Light Mode".equals(btn.getText()))) {
            return btn;
        }
        if (root instanceof Container container) {
            for (Component child : container.getComponents()) {
                JButton found = findThemeToggleButton(child);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }
}

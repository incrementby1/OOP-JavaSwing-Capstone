package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;

/**
 * Authentication panel for user login and registration, constructed with UiBuilder.
 */
public class AuthPanel extends JPanel {

    private final CardLayout cardLayout;
    private final JPanel cardPanel;

    private JTextField loginUsernameField;
    private JPasswordField loginPasswordField;
    private JButton loginButton;
    private JButton showRegisterButton;

    private JTextField registerUsernameField;
    private JPasswordField registerPasswordField;
    private JPasswordField registerConfirmPasswordField;
    private JComboBox<String> registerRoleComboBox;
    private JButton registerButton;
    private JButton showLoginButton;
    private JButton themeButton;

    public AuthPanel() {
        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(20, 24, 24, 24));

        themeButton = ThemeManager.createThemeToggleButton(this, null);
        add(UiBuilder.actionBar(FlowLayout.RIGHT, themeButton), BorderLayout.NORTH);

        JPanel centerWrapper = new JPanel(new GridBagLayout());
        centerWrapper.setOpaque(false);

        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);
        cardPanel.putClientProperty(FlatClientProperties.STYLE,
                "arc: 20; background: $Morsel.cardBackground; border: 1,1,1,1, $Component.borderColor, 1, 20");

        cardPanel.add(createLoginPanel(), "LOGIN");
        cardPanel.add(createRegisterPanel(), "REGISTER");

        centerWrapper.add(cardPanel);
        add(centerWrapper, BorderLayout.CENTER);
        cardLayout.show(cardPanel, "LOGIN");
    }

    private JPanel createLoginPanel() {
        loginUsernameField = createTextField("Enter your username");
        loginPasswordField = createPasswordField("Enter your password");
        loginButton = createAccentButton("Login");
        showRegisterButton = createLinkButton("Don't have an account? Register");

        ActionListener submitLogin = e -> loginButton.doClick();
        loginUsernameField.addActionListener(submitLogin);
        loginPasswordField.addActionListener(submitLogin);

        JLabel brandBadge = new JLabel("Morsel · Local kitchens. Fast dispatch.",
                ImageUtils.loadThumbnail("icons/icon-192.png", 26, 26), SwingConstants.LEFT);
        brandBadge.setIconTextGap(10);
        brandBadge.setFont(new Font("Segoe UI", Font.BOLD, 14));
        brandBadge.putClientProperty(FlatClientProperties.STYLE, "foreground: $Morsel.secondaryForeground");

        return UiBuilder.form()
                .padding(30, 35, 30, 35)
                .fullRow(brandBadge)
                .title("Login to Morsel", 24)
                .row("Username:", loginUsernameField)
                .row("Password:", loginPasswordField)
                .centerRow(loginButton)
                .centerRow(showRegisterButton)
                .build();
    }

    private JPanel createRegisterPanel() {
        registerUsernameField = createTextField("Choose a username");
        registerPasswordField = createPasswordField("Create a password");
        registerConfirmPasswordField = createPasswordField("Re-enter your password");
        registerRoleComboBox = new JComboBox<>(new String[]{"CUSTOMER", "MERCHANT", "RIDER"});
        registerButton = createAccentButton("Register");
        showLoginButton = createLinkButton("Already have an account? Login");

        ActionListener submitRegister = e -> registerButton.doClick();
        registerUsernameField.addActionListener(submitRegister);
        registerPasswordField.addActionListener(submitRegister);
        registerConfirmPasswordField.addActionListener(submitRegister);

        JLabel brandBadge = new JLabel("Morsel · Local kitchens. Fast dispatch.",
                ImageUtils.loadThumbnail("icons/icon-192.png", 26, 26), SwingConstants.LEFT);
        brandBadge.setIconTextGap(10);
        brandBadge.setFont(new Font("Segoe UI", Font.BOLD, 14));
        brandBadge.putClientProperty(FlatClientProperties.STYLE, "foreground: $Morsel.secondaryForeground");

        return UiBuilder.form()
                .padding(30, 35, 30, 35)
                .fullRow(brandBadge)
                .title("Create Account", 24)
                .row("Username:", registerUsernameField)
                .row("Password:", registerPasswordField)
                .row("Confirm Password:", registerConfirmPasswordField)
                .row("Role:", registerRoleComboBox)
                .centerRow(registerButton)
                .centerRow(showLoginButton)
                .build();
    }

    private JTextField createTextField(String placeholder) {
        JTextField field = new JTextField(20);
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        return field;
    }

    private JPasswordField createPasswordField(String placeholder) {
        JPasswordField field = new JPasswordField(20);
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        field.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true");
        return field;
    }

    private JButton createAccentButton(String label) {
        JButton btn = new JButton(label);
        btn.setPreferredSize(new Dimension(160, 40));
        btn.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_ROUND_RECT);
        btn.putClientProperty(FlatClientProperties.STYLE,
                "background: $Component.accentColor; foreground: $Morsel.accentButtonFg; font: bold");
        return btn;
    }

    private JButton createLinkButton(String label) {
        JButton btn = new JButton(label);
        btn.setContentAreaFilled(false);
        btn.setBorderPainted(false);
        btn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return btn;
    }

    public JButton getLoginButton() { return loginButton; }
    public JButton getRegisterButton() { return registerButton; }
    public JButton getShowRegisterButton() { return showRegisterButton; }
    public JButton getShowLoginButton() { return showLoginButton; }

    public String getLoginUsername() { return loginUsernameField.getText().trim(); }
    public char[] getLoginPassword() { return loginPasswordField.getPassword(); }
    public String getRegisterUsername() { return registerUsernameField.getText().trim(); }
    public char[] getRegisterPassword() { return registerPasswordField.getPassword(); }
    public char[] getRegisterConfirmPassword() { return registerConfirmPasswordField.getPassword(); }
    public String getSelectedRole() { return (String) registerRoleComboBox.getSelectedItem(); }

    public void showLoginPanel() { cardLayout.show(cardPanel, "LOGIN"); }
    public void showRegisterPanel() { cardLayout.show(cardPanel, "REGISTER"); }

    public void clearLoginFields() {
        loginUsernameField.setText("");
        loginPasswordField.setText("");
        loginUsernameField.requestFocus();
    }

    public void clearRegisterFields() {
        registerUsernameField.setText("");
        registerPasswordField.setText("");
        registerConfirmPasswordField.setText("");
        registerUsernameField.requestFocus();
    }

    public void syncThemeToggle() {
        ThemeManager.syncToggleButtonLabel(themeButton);
    }
}

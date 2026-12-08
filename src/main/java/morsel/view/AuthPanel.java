package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionListener;

/**
 * Authentication panel for user login and registration.
 * Supports both login and registration with role selection.
 */
public class AuthPanel extends JPanel {

    private final CardLayout cardLayout;
    private final JPanel cardPanel;

    // Login components
    private JTextField loginUsernameField;
    private JPasswordField loginPasswordField;
    private JButton loginButton;
    private JButton showRegisterButton;

    // Register components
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

        JPanel topBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        topBar.setOpaque(false);
        themeButton = ThemeManager.createThemeToggleButton(this, null);
        topBar.add(themeButton);
        add(topBar, BorderLayout.NORTH);

        JPanel centerWrapper = new JPanel(new GridBagLayout());
        centerWrapper.setOpaque(false);

        cardLayout = new CardLayout();
        cardPanel = new JPanel(cardLayout);

        // Rounded card container styling via FlatLaf
        cardPanel.putClientProperty(FlatClientProperties.STYLE,
                "arc: 20; background: $Morsel.cardBackground; border: 1,1,1,1, $Component.borderColor, 1, 20");

        cardPanel.add(createLoginPanel(), "LOGIN");
        cardPanel.add(createRegisterPanel(), "REGISTER");

        centerWrapper.add(cardPanel);
        add(centerWrapper, BorderLayout.CENTER);

        // Start with login panel
        cardLayout.show(cardPanel, "LOGIN");
    }

    private JPanel createLoginPanel() {
        JPanel loginPanel = new JPanel(new GridBagLayout());
        loginPanel.setOpaque(false);
        loginPanel.setBorder(BorderFactory.createEmptyBorder(30, 35, 30, 35));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        // Title
        JLabel titleLabel = new JLabel("Login to Morsel");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 24));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        loginPanel.add(titleLabel, gbc);

        // Username
        gbc.gridwidth = 1;
        gbc.gridy = 1;
        loginPanel.add(new JLabel("Username:"), gbc);

        gbc.gridx = 1;
        loginUsernameField = new JTextField(20);
        loginUsernameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Enter your username");
        loginPanel.add(loginUsernameField, gbc);

        // Password
        gbc.gridx = 0;
        gbc.gridy = 2;
        loginPanel.add(new JLabel("Password:"), gbc);

        gbc.gridx = 1;
        loginPasswordField = new JPasswordField(20);
        loginPasswordField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Enter your password");
        loginPasswordField.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true");
        loginPanel.add(loginPasswordField, gbc);

        // Login button (Accent styling)
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.CENTER;
        loginButton = new JButton("Login");
        loginButton.setPreferredSize(new Dimension(160, 40));
        loginButton.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_ROUND_RECT);
        loginButton.putClientProperty(FlatClientProperties.STYLE,
                "background: $Component.accentColor; foreground: $Morsel.accentButtonFg; font: bold");
        loginPanel.add(loginButton, gbc);

        // Wire Enter-key submission on login fields
        ActionListener submitLogin = e -> loginButton.doClick();
        loginUsernameField.addActionListener(submitLogin);
        loginPasswordField.addActionListener(submitLogin);

        // Switch to register
        gbc.gridy = 4;
        showRegisterButton = new JButton("Don't have an account? Register");
        showRegisterButton.setContentAreaFilled(false);
        showRegisterButton.setBorderPainted(false);
        showRegisterButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        loginPanel.add(showRegisterButton, gbc);

        return loginPanel;
    }

    private JPanel createRegisterPanel() {
        JPanel registerPanel = new JPanel(new GridBagLayout());
        registerPanel.setOpaque(false);
        registerPanel.setBorder(BorderFactory.createEmptyBorder(30, 35, 30, 35));

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(10, 10, 10, 10);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        // Title
        JLabel titleLabel = new JLabel("Create Account");
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 24));
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        registerPanel.add(titleLabel, gbc);

        // Username
        gbc.gridwidth = 1;
        gbc.gridy = 1;
        registerPanel.add(new JLabel("Username:"), gbc);

        gbc.gridx = 1;
        registerUsernameField = new JTextField(20);
        registerUsernameField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Choose a username");
        registerPanel.add(registerUsernameField, gbc);

        // Password
        gbc.gridx = 0;
        gbc.gridy = 2;
        registerPanel.add(new JLabel("Password:"), gbc);

        gbc.gridx = 1;
        registerPasswordField = new JPasswordField(20);
        registerPasswordField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Create a password");
        registerPasswordField.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true");
        registerPanel.add(registerPasswordField, gbc);

        // Confirm Password
        gbc.gridx = 0;
        gbc.gridy = 3;
        registerPanel.add(new JLabel("Confirm Password:"), gbc);

        gbc.gridx = 1;
        registerConfirmPasswordField = new JPasswordField(20);
        registerConfirmPasswordField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Re-enter your password");
        registerConfirmPasswordField.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true");
        registerPanel.add(registerConfirmPasswordField, gbc);

        // Role
        gbc.gridx = 0;
        gbc.gridy = 4;
        registerPanel.add(new JLabel("Role:"), gbc);

        gbc.gridx = 1;
        String[] roles = {"CUSTOMER", "MERCHANT", "RIDER"};
        registerRoleComboBox = new JComboBox<>(roles);
        registerPanel.add(registerRoleComboBox, gbc);

        // Register button (Accent styling)
        gbc.gridx = 0;
        gbc.gridy = 5;
        gbc.gridwidth = 2;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.CENTER;
        registerButton = new JButton("Register");
        registerButton.setPreferredSize(new Dimension(160, 40));
        registerButton.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_ROUND_RECT);
        registerButton.putClientProperty(FlatClientProperties.STYLE,
                "background: $Component.accentColor; foreground: $Morsel.accentButtonFg; font: bold");
        registerPanel.add(registerButton, gbc);

        // Wire Enter-key submission on register fields
        ActionListener submitRegister = e -> registerButton.doClick();
        registerUsernameField.addActionListener(submitRegister);
        registerPasswordField.addActionListener(submitRegister);
        registerConfirmPasswordField.addActionListener(submitRegister);

        // Switch to login
        gbc.gridy = 6;
        showLoginButton = new JButton("Already have an account? Login");
        showLoginButton.setContentAreaFilled(false);
        showLoginButton.setBorderPainted(false);
        showLoginButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        registerPanel.add(showLoginButton, gbc);

        return registerPanel;
    }

    // Getters for action listeners
    public JButton getLoginButton() {
        return loginButton;
    }

    public JButton getRegisterButton() {
        return registerButton;
    }

    public JButton getShowRegisterButton() {
        return showRegisterButton;
    }

    public JButton getShowLoginButton() {
        return showLoginButton;
    }

    // Getters for field values
    public String getLoginUsername() {
        return loginUsernameField.getText().trim();
    }

    public char[] getLoginPassword() {
        return loginPasswordField.getPassword();
    }

    public String getRegisterUsername() {
        return registerUsernameField.getText().trim();
    }

    public char[] getRegisterPassword() {
        return registerPasswordField.getPassword();
    }

    public char[] getRegisterConfirmPassword() {
        return registerConfirmPasswordField.getPassword();
    }

    public String getSelectedRole() {
        return (String) registerRoleComboBox.getSelectedItem();
    }

    // Navigation
    public void showLoginPanel() {
        cardLayout.show(cardPanel, "LOGIN");
    }

    public void showRegisterPanel() {
        cardLayout.show(cardPanel, "REGISTER");
    }

    // Clear fields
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

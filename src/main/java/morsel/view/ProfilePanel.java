package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;
import morsel.model.actors.Actor;

import javax.swing.*;
import java.awt.*;

/**
 * Profile panel for viewing and editing user profile information.
 */
public class ProfilePanel extends JPanel {

    private final Actor actor;
    private final Runnable onBack;
    private final Runnable onLogout;

    private JTextField usernameField;
    private JComboBox<String> roleField;
    private JTextField uuidField;
    private JLabel totalOrdersLabel;
    private JLabel restaurantNameLabel;
    private JLabel menuItemsLabel;
    private JLabel deliveriesCompletedLabel;
    private JButton editProfileButton;
    private JButton changePasswordButton;

    public ProfilePanel(Actor actor, Runnable onBack, Runnable onLogout) {
        this.actor = actor;
        this.onBack = onBack;
        this.onLogout = onLogout;

        setLayout(new BorderLayout());
        setBorder(BorderFactory.createEmptyBorder(40, 40, 40, 40));

        createHeader();
        createContent();
    }

    private void createHeader() {
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setOpaque(false);
        headerPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 24, 0));

        JLabel titleLabel = new JLabel("Profile Settings", ImageUtils.loadThumbnail("icons/icon-192.png", 28, 28), SwingConstants.LEFT);
        titleLabel.setIconTextGap(12);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 26));
        headerPanel.add(titleLabel, BorderLayout.WEST);

        JPanel actionPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        actionPanel.setOpaque(false);

        JButton backButton = new JButton("Back to Dashboard");
        backButton.addActionListener(e -> onBack.run());
        actionPanel.add(backButton);

        actionPanel.add(ThemeManager.createThemeToggleButton(this, null));

        JButton logoutButton = new JButton("Logout");
        logoutButton.putClientProperty(FlatClientProperties.STYLE,
                "background: $Morsel.logoutButtonBg; hoverBackground: $Morsel.logoutButtonHoverBg; pressedBackground: $Morsel.logoutButtonPressedBg; foreground: $Morsel.logoutButtonFg; font: bold");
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
        actionPanel.add(logoutButton);

        headerPanel.add(actionPanel, BorderLayout.EAST);
        add(headerPanel, BorderLayout.NORTH);
    }

    private void createContent() {
        JPanel contentPanel = new JPanel(new GridBagLayout());
        contentPanel.setOpaque(false);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;
        gbc.insets = new Insets(0, 0, 25, 0);

        int row = 0;

        // 1. User Info Card
        gbc.gridy = row++;
        contentPanel.add(createUserInfoCard(), gbc);

        // 2. Role-Specific Stats Card
        JPanel statsCard = createRoleStatsCard();
        if (statsCard != null) {
            gbc.gridy = row++;
            contentPanel.add(statsCard, gbc);
        }

        // 3. Action buttons (same layout as original)
        gbc.gridy = row++;
        gbc.fill = GridBagConstraints.NONE;
        gbc.anchor = GridBagConstraints.CENTER;
        gbc.insets = new Insets(10, 0, 0, 0);

        JPanel buttonPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 15, 0));
        buttonPanel.setOpaque(false);

        editProfileButton = UiComponents.stylePrimaryButton(new JButton("Edit Profile"));
        changePasswordButton = new JButton("Change Password");

        buttonPanel.add(editProfileButton);
        buttonPanel.add(changePasswordButton);
        contentPanel.add(buttonPanel, gbc);

        // Push content to the top while keeping full width
        gbc.gridy = row;
        gbc.weighty = 1.0;
        contentPanel.add(Box.createVerticalGlue(), gbc);

        add(contentPanel, BorderLayout.CENTER);
    }

    private JPanel createCardContainer(String sectionTitle) {
        JPanel card = new JPanel(new GridBagLayout());
        card.setBorder(BorderFactory.createEmptyBorder(25, 30, 25, 30));
        card.putClientProperty(FlatClientProperties.STYLE,
                "arc: 14; background: $Morsel.cardBackground; border: 20,24,20,24, $Component.borderColor, 1, 14");

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        gbc.anchor = GridBagConstraints.WEST;
        gbc.insets = new Insets(0, 20, 15, 20);

        JLabel titleLabel = new JLabel(sectionTitle);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        titleLabel.putClientProperty(FlatClientProperties.STYLE, "foreground: $Morsel.secondaryForeground");
        card.add(titleLabel, gbc);

        return card;
    }

    private JPanel createUserInfoCard() {
        JPanel card = createCardContainer("Account Information");

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(15, 20, 15, 20);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        // Username
        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0.0;
        card.add(new JLabel("Username:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        usernameField = new JTextField(20);
        usernameField.setEditable(false);
        usernameField.setText(actor.getUsername());
        card.add(usernameField, gbc);

        // Role
        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.weightx = 0.0;
        card.add(new JLabel("Role:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        String[] roles = {"ADMIN", "CUSTOMER", "MERCHANT", "RIDER"};
        roleField = new JComboBox<>(roles);
        roleField.setSelectedItem(actor.getRole().toString());
        roleField.setEnabled(false);
        card.add(roleField, gbc);

        // UUID
        gbc.gridx = 0;
        gbc.gridy = 3;
        gbc.weightx = 0.0;
        card.add(new JLabel("User ID:"), gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        uuidField = new JTextField(20);
        uuidField.setEditable(false);
        uuidField.setText(String.valueOf(actor.getUuid()));
        card.add(uuidField, gbc);

        return card;
    }

    private JPanel createRoleStatsCard() {
        Actor.Role role = actor.getRole();
        if (role != Actor.Role.CUSTOMER && role != Actor.Role.MERCHANT && role != Actor.Role.RIDER) {
            return null;
        }

        JPanel card = createCardContainer("Activity & Statistics");

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(15, 20, 15, 20);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        if (role == Actor.Role.CUSTOMER) {
            gbc.gridx = 0;
            gbc.gridy = 1;
            gbc.weightx = 0.0;
            card.add(new JLabel("Total Orders:"), gbc);

            gbc.gridx = 1;
            gbc.weightx = 1.0;
            totalOrdersLabel = new JLabel("0");
            card.add(totalOrdersLabel, gbc);
        } else if (role == Actor.Role.MERCHANT) {
            gbc.gridx = 0;
            gbc.gridy = 1;
            gbc.weightx = 0.0;
            card.add(new JLabel("Restaurant Name:"), gbc);

            gbc.gridx = 1;
            gbc.weightx = 1.0;
            restaurantNameLabel = new JLabel(actor.getUsername() != null ? actor.getUsername() : "My Restaurant");
            card.add(restaurantNameLabel, gbc);

            gbc.gridx = 0;
            gbc.gridy = 2;
            gbc.weightx = 0.0;
            card.add(new JLabel("Menu Items:"), gbc);

            gbc.gridx = 1;
            gbc.weightx = 1.0;
            menuItemsLabel = new JLabel("0");
            card.add(menuItemsLabel, gbc);
        } else if (role == Actor.Role.RIDER) {
            gbc.gridx = 0;
            gbc.gridy = 1;
            gbc.weightx = 0.0;
            card.add(new JLabel("Deliveries Completed:"), gbc);

            gbc.gridx = 1;
            gbc.weightx = 1.0;
            deliveriesCompletedLabel = new JLabel("0");
            card.add(deliveriesCompletedLabel, gbc);
        }

        return card;
    }

    public JButton getEditProfileButton() {
        return editProfileButton;
    }

    public JButton getChangePasswordButton() {
        return changePasswordButton;
    }

    public void setUsername(String username) {
        usernameField.setText(username);
        if (restaurantNameLabel != null) {
            restaurantNameLabel.setText(username);
        }
    }

    public void setTotalOrders(int count) {
        if (totalOrdersLabel != null) {
            totalOrdersLabel.setText(String.valueOf(count));
        }
    }

    public void setMenuItemsCount(int count) {
        if (menuItemsLabel != null) {
            menuItemsLabel.setText(String.valueOf(count));
        }
    }

    public void setDeliveriesCompleted(int count) {
        if (deliveriesCompletedLabel != null) {
            deliveriesCompletedLabel.setText(String.valueOf(count));
        }
    }
}

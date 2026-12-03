package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Actor;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.InvalidCredentialsException;
import morsel.model.exceptions.NoSuchUserException;
import morsel.model.exceptions.UnlikeValidationPasswordException;
import morsel.model.exceptions.UserAlreadyExistsException;
import morsel.view.ProfilePanel;

import javax.swing.*;
import java.awt.*;
import java.io.IOException;
import java.util.List;

/**
 * Profile state for viewing and editing user profile.
 */
public class ClientProfileState extends ClientState {

    private final ProfilePanel profilePanel;
    private final Client client;

    public ClientProfileState(Client client) {
        super(client, Client.State.PROFILE);
        this.client = client;

        this.profilePanel = new ProfilePanel(
            client.getContext().actor,
            this::goBack,
            this::logout
        );

        setupEventListeners();
    }

    private void setupEventListeners() {
        profilePanel.getEditProfileButton().addActionListener(e -> showEditProfileDialog());
        profilePanel.getChangePasswordButton().addActionListener(e -> showChangePasswordDialog());
    }

    private void showEditProfileDialog() {
        Actor actor = client.getContext().actor;
        String currentUsername = actor.getUsername();

        String newUsername = JOptionPane.showInputDialog(
            profilePanel,
            "Enter new username:",
            currentUsername
        );

        if (newUsername == null) {
            return;
        }
        newUsername = newUsername.trim();
        if (newUsername.isEmpty()) {
            JOptionPane.showMessageDialog(
                profilePanel,
                "Username cannot be empty.",
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
            return;
        }

        try {
            client.server.updateUsername(currentUsername, newUsername);
            actor.setUsername(newUsername);
            profilePanel.setUsername(newUsername);
            JOptionPane.showMessageDialog(
                profilePanel,
                "Profile updated successfully!",
                "Success",
                JOptionPane.INFORMATION_MESSAGE
            );
        } catch (UserAlreadyExistsException ex) {
            JOptionPane.showMessageDialog(
                profilePanel,
                "Username already exists. Please choose another.",
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
        } catch (NoSuchUserException | IOException ex) {
            JOptionPane.showMessageDialog(
                profilePanel,
                "Failed to update profile: " + ex.getMessage(),
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void showChangePasswordDialog() {
        JPanel panel = new JPanel(new GridLayout(3, 2, 10, 10));
        JPasswordField currentField = new JPasswordField(20);
        JPasswordField newField = new JPasswordField(20);
        JPasswordField confirmField = new JPasswordField(20);

        panel.add(new JLabel("Current Password:"));
        panel.add(currentField);
        panel.add(new JLabel("New Password:"));
        panel.add(newField);
        panel.add(new JLabel("Confirm New Password:"));
        panel.add(confirmField);

        int result = JOptionPane.showConfirmDialog(
            profilePanel,
            panel,
            "Change Password",
            JOptionPane.OK_CANCEL_OPTION,
            JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        String currentPass = new String(currentField.getPassword());
        String newPass = new String(newField.getPassword());
        String confirmPass = new String(confirmField.getPassword());

        if (currentPass.isEmpty() || newPass.isEmpty()) {
            JOptionPane.showMessageDialog(
                profilePanel,
                "Password fields cannot be empty.",
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
            return;
        }

        try {
            Actor actor = client.getContext().actor;
            client.server.updatePassword(actor.getUsername(), currentPass, newPass, confirmPass);
            JOptionPane.showMessageDialog(
                profilePanel,
                "Password changed successfully!",
                "Success",
                JOptionPane.INFORMATION_MESSAGE
            );
        } catch (InvalidCredentialsException ex) {
            JOptionPane.showMessageDialog(
                profilePanel,
                "Current password is incorrect.",
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
        } catch (UnlikeValidationPasswordException ex) {
            JOptionPane.showMessageDialog(
                profilePanel,
                "New passwords do not match.",
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                profilePanel,
                "Failed to change password: " + ex.getMessage(),
                "Error",
                JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void refreshStats() {
        Actor actor = client.getContext().actor;
        if (actor == null) {
            return;
        }
        try {
            switch (actor.getRole()) {
                case CUSTOMER -> {
                    List<OrderEntry> orders = client.server.getManagedOrders(actor.getUuid());
                    profilePanel.setTotalOrders(orders.size());
                }
                case MERCHANT -> {
                    int menuCount = client.server.getMerchantMenu(actor.getUuid()).size();
                    profilePanel.setMenuItemsCount(menuCount);
                }
                case RIDER -> {
                    List<OrderEntry> deliveries = client.server.getManagedOrders(actor.getUuid());
                    long completed = deliveries.stream()
                        .filter(o -> o.status == Order.Status.DELIVERED || o.status == Order.Status.RECEIVED)
                        .count();
                    profilePanel.setDeliveriesCompleted((int) completed);
                }
                case ADMIN -> {
                    // Admin has no role-specific stat fields on ProfilePanel
                }
            }
        } catch (IOException ignored) {}
    }

    private void goBack() {
        client.backtrack(1);
    }

    private void logout() {
        client.backtrack(-1);
    }

    @Override
    public JPanel getView() {
        return profilePanel;
    }

    @Override
    public void onEntry() {
        refreshStats();
    }

    @Override
    public void onExit() {}

    @Override
    public void onSuspend() {}

    @Override
    public void onResume() {
        refreshStats();
    }
}

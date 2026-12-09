package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Actor;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.InvalidCredentialsException;
import morsel.model.exceptions.NoSuchUserException;
import morsel.model.exceptions.UnlikeValidationPasswordException;
import morsel.model.exceptions.UserAlreadyExistsException;
import morsel.service.InputValidator;
import morsel.view.ProfilePanel;
import morsel.view.UiBuilder;
import morsel.view.UiComponents;

import javax.swing.*;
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

        this.profilePanel = new ProfilePanel(client.getContext().actor, () -> client.backtrack(1), () -> client.backtrack(-1));
        profilePanel.getEditProfileButton().addActionListener(e -> showEditProfileDialog());
        profilePanel.getChangePasswordButton().addActionListener(e -> showChangePasswordDialog());
    }

    private void showEditProfileDialog() {
        Actor actor = client.getContext().actor;
        String currentUsername = actor.getUsername();
        String newUsername = JOptionPane.showInputDialog(profilePanel, "Enter new username:", currentUsername);
        if (newUsername == null) {
            return;
        }
        newUsername = newUsername.trim();
        if (newUsername.isEmpty()) {
            UiComponents.showError(profilePanel, "Username cannot be empty.");
            return;
        }
        try {
            client.server.updateUsername(currentUsername, newUsername);
            actor.setUsername(newUsername);
            profilePanel.setUsername(newUsername);
            UiComponents.showInfo(profilePanel, "Success", "Profile updated successfully!");
        } catch (UserAlreadyExistsException ex) {
            UiComponents.showError(profilePanel, "Username already exists. Please choose another.");
        } catch (IllegalArgumentException | NoSuchUserException | IOException ex) {
            UiComponents.showError(profilePanel, "Failed to update profile: " + ex.getMessage());
        }
    }

    private void showChangePasswordDialog() {
        JPasswordField currentField = new JPasswordField(20);
        JPasswordField newField = new JPasswordField(20);
        JPasswordField confirmField = new JPasswordField(20);

        JPanel panel = UiBuilder.form()
                .row("Current Password:", currentField)
                .row("New Password:", newField)
                .row("Confirm New Password:", confirmField)
                .build();

        int result = JOptionPane.showConfirmDialog(profilePanel, panel, "Change Password",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        String currentPass = new String(currentField.getPassword());
        String newPass = new String(newField.getPassword());
        String confirmPass = new String(confirmField.getPassword());
        if (currentPass.isEmpty() || newPass.isEmpty()) {
            UiComponents.showError(profilePanel, "Password fields cannot be empty.");
            return;
        }
        try {
            InputValidator.validateAsciiPassword(newPass);
            client.server.updatePassword(client.getContext().actor.getUsername(), currentPass, newPass, confirmPass);
            UiComponents.showInfo(profilePanel, "Success", "Password changed successfully!");
        } catch (IllegalArgumentException ex) {
            UiComponents.showError(profilePanel, ex.getMessage());
        } catch (InvalidCredentialsException ex) {
            UiComponents.showError(profilePanel, "Current password is incorrect.");
        } catch (UnlikeValidationPasswordException ex) {
            UiComponents.showError(profilePanel, "New passwords do not match.");
        } catch (IOException ex) {
            UiComponents.showError(profilePanel, "Failed to change password: " + ex.getMessage());
        }
    }

    private void refreshStats() {
        Actor actor = client.getContext().actor;
        if (actor == null) {
            return;
        }
        try {
            switch (actor.getRole()) {
                case CUSTOMER -> profilePanel.setTotalOrders(client.server.getManagedOrders(actor.getUuid()).size());
                case MERCHANT -> profilePanel.setMenuItemsCount(client.server.getMerchantMenu(actor.getUuid()).size());
                case RIDER -> {
                    List<OrderEntry> deliveries = client.server.getManagedOrders(actor.getUuid());
                    long completed = deliveries.stream()
                            .filter(o -> o.status == Order.Status.DELIVERED || o.status == Order.Status.RECEIVED)
                            .count();
                    profilePanel.setDeliveriesCompleted((int) completed);
                }
                case ADMIN -> {}
            }
        } catch (IOException ignored) {}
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

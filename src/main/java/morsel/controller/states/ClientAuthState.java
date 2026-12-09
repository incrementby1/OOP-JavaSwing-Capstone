package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Actor;
import morsel.model.actors.Admin;
import morsel.model.actors.Customer;
import morsel.model.actors.Merchant;
import morsel.model.actors.Rider;
import morsel.model.data.UserEntry;
import morsel.model.exceptions.InvalidCredentialsException;
import morsel.model.exceptions.UnlikeValidationPasswordException;
import morsel.model.exceptions.UserAlreadyExistsException;
import morsel.service.InputValidator;
import morsel.view.AuthPanel;
import morsel.view.UiComponents;

import javax.swing.*;
import java.io.IOException;

/**
 * Authentication state for user login and registration.
 */
public class ClientAuthState extends ClientState {

    private final AuthPanel authPanel;
    private final Client client;

    public ClientAuthState(Client client) {
        super(client, Client.State.AUTHENTICATION);
        this.client = client;
        this.authPanel = new AuthPanel();

        authPanel.getLoginButton().addActionListener(e -> handleLogin());
        authPanel.getRegisterButton().addActionListener(e -> handleRegister());
        authPanel.getShowRegisterButton().addActionListener(e -> {
            authPanel.showRegisterPanel();
            authPanel.clearRegisterFields();
        });
        authPanel.getShowLoginButton().addActionListener(e -> {
            authPanel.showLoginPanel();
            authPanel.clearLoginFields();
        });
    }

    private void handleLogin() {
        String username = authPanel.getLoginUsername();
        char[] password = authPanel.getLoginPassword();
        if (username.isEmpty() || password.length == 0) {
            UiComponents.showError(authPanel, "Please enter both username and password.");
            return;
        }
        if (!InputValidator.isAsciiPrintablePassword(password)) {
            UiComponents.showError(authPanel, "Password may only contain standard ASCII keyboard-printable characters.");
            return;
        }
        try {
            UserEntry userEntry = client.server.validateCredentials(username, new String(password));
            Actor actor = switch (userEntry.role) {
                case ADMIN -> new Admin(userEntry.uuid);
                case CUSTOMER -> new Customer(userEntry.uuid);
                case MERCHANT -> new Merchant(userEntry.uuid);
                case RIDER -> new Rider(userEntry.uuid);
            };
            actor.setUsername(userEntry.username);
            client.getContext().actor = actor;
            navigateToDashboard(userEntry.role);
            authPanel.clearLoginFields();
        } catch (InvalidCredentialsException | IllegalStateException ex) {
            UiComponents.showError(authPanel, "Invalid username or password.");
            authPanel.clearLoginFields();
        } catch (IOException ex) {
            UiComponents.showError(authPanel, "Failed to validate credentials: " + ex.getMessage());
        } catch (Exception ex) {
            UiComponents.showError(authPanel, "An unexpected error occurred: " + ex.getMessage());
        }
    }

    private void handleRegister() {
        String username = authPanel.getRegisterUsername();
        String password = new String(authPanel.getRegisterPassword());
        String confirm = new String(authPanel.getRegisterConfirmPassword());
        if (username.isEmpty()) {
            UiComponents.showError(authPanel, "Please enter a username.");
            return;
        }
        if (password.isEmpty()) {
            UiComponents.showError(authPanel, "Please enter a password.");
            return;
        }
        try {
            InputValidator.validateAsciiPassword(password);
        } catch (IllegalArgumentException ex) {
            UiComponents.showError(authPanel, ex.getMessage());
            return;
        }
        if (!password.equals(confirm)) {
            UiComponents.showError(authPanel, "Passwords do not match.");
            return;
        }
        Actor.Role role;
        try {
            role = Actor.Role.valueOf(authPanel.getSelectedRole());
        } catch (IllegalArgumentException | NullPointerException ex) {
            UiComponents.showError(authPanel, "Invalid role selected.");
            return;
        }
        try {
            client.server.registerCredentials(username, password, confirm, role);
            UiComponents.showInfo(authPanel, "Success", "Registration successful! Please login.");
            authPanel.showLoginPanel();
            authPanel.clearRegisterFields();
            authPanel.clearLoginFields();
        } catch (IllegalArgumentException ex) {
            UiComponents.showError(authPanel, ex.getMessage());
        } catch (UnlikeValidationPasswordException ex) {
            UiComponents.showError(authPanel, "Passwords do not match.");
        } catch (UserAlreadyExistsException ex) {
            UiComponents.showError(authPanel, "Username already exists. Please choose another.");
        } catch (IOException ex) {
            UiComponents.showError(authPanel, "Registration failed: " + ex.getMessage());
        } catch (Exception ex) {
            UiComponents.showError(authPanel, "An unexpected error occurred: " + ex.getMessage());
        }
    }

    private void navigateToDashboard(Actor.Role role) {
        switch (role) {
            case ADMIN -> client.transitionTo(new ClientAdminDashboardState(client));
            case CUSTOMER -> client.transitionTo(new ClientCustomerHomeState(client));
            case MERCHANT -> client.transitionTo(new ClientMerchantDashboardState(client));
            case RIDER -> client.transitionTo(new ClientRiderDashboardState(client));
        }
    }

    @Override
    public JPanel getView() {
        return authPanel;
    }

    @Override
    public void onEntry() {
        authPanel.showLoginPanel();
        authPanel.clearLoginFields();
        authPanel.requestFocus();
    }

    @Override
    public void onExit() {}

    @Override
    public void onSuspend() {}

    @Override
    public void onResume() {
        authPanel.syncThemeToggle();
        authPanel.showLoginPanel();
        authPanel.clearLoginFields();
        authPanel.requestFocus();
    }
}

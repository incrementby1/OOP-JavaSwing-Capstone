package morsel;

import morsel.controller.Client;
import morsel.controller.Server;
import morsel.view.ThemeManager;

import javax.swing.*;
import java.io.IOException;
import java.security.NoSuchAlgorithmException;

public class Main {
    public static void main(String[] args) {
        // Register Morsel custom theme properties and restore persisted Light/Dark preference
        ThemeManager.initializeTheme();

        // Client-Server model separation.
        Server server = new Server();
        Client client = new Client(server);
        // Dispatch to EDT.
        SwingUtilities.invokeLater(() -> {
            try {
                server.run();
                client.run();
            } catch (IOException | NoSuchAlgorithmException e) {
                System.err.printf("%s%n", e);
                JOptionPane.showMessageDialog(
                        null,
                        "Failed to start Morsel server: " + e.getMessage(),
                        "Startup Error",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        });
    }
}

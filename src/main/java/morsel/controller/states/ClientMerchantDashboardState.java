package morsel.controller.states;

import morsel.controller.Client;
import morsel.model.actors.Merchant;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.exceptions.NoSuchOrderException;
import morsel.model.exceptions.OrderAlreadyCancelledException;
import morsel.view.ImageUtils;
import morsel.view.MerchantDashboardPanel;
import morsel.view.UiComponents;

import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.*;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

public class ClientMerchantDashboardState extends ClientState {

    private final MerchantDashboardPanel dashboardPanel;
    private final Client client;
    private List<OrderEntry> currentOrders = new ArrayList<>();
    private List<MenuItem> currentMenuItems = new ArrayList<>();

    public ClientMerchantDashboardState(Client client) {
        super(client, Client.State.MERCHANT_DASHBOARD);
        this.client = client;

        Merchant merchant = (Merchant) client.getContext().actor;

        this.dashboardPanel = new MerchantDashboardPanel(
                merchant,
                this::logout,
                this::navigateToProfile
        );

        setupEventListeners();
    }

    private void setupEventListeners() {
        dashboardPanel.getRefreshButton().addActionListener(e -> {
            refreshOrders();
            refreshMenu();
        });

        dashboardPanel.getViewOrderDetailsButton().addActionListener(
                e -> viewSelectedOrderDetails()
        );

        dashboardPanel.getMarkPreparingButton().addActionListener(
                e -> updateSelectedOrderStatus(Order.Status.PREPARING, false)
        );

        dashboardPanel.getReadyForPickupButton().addActionListener(
                e -> updateSelectedOrderStatus(Order.Status.DRIVER_ASSIGNMENT, true)
        );

        dashboardPanel.getCancelOrderButton().addActionListener(
                e -> updateSelectedOrderStatus(Order.Status.CANCELLED, false)
        );

        dashboardPanel.getAddItemButton().addActionListener(
                e -> showAddMenuItemDialog()
        );

        dashboardPanel.getEditItemButton().addActionListener(e -> {
            int selectedRow = dashboardPanel.getSelectedMenuItemRow();

            if (selectedRow >= 0) {
                showEditMenuItemDialog(selectedRow);
            } else {
                JOptionPane.showMessageDialog(
                        dashboardPanel,
                        "Please select a menu item to edit.",
                        "Error",
                        JOptionPane.WARNING_MESSAGE
                );
            }
        });

        dashboardPanel.getRemoveItemButton().addActionListener(e -> {
            int selectedRow = dashboardPanel.getSelectedMenuItemRow();

            if (selectedRow >= 0) {
                removeMenuItem(selectedRow);
            } else {
                JOptionPane.showMessageDialog(
                        dashboardPanel,
                        "Please select a menu item to remove.",
                        "Error",
                        JOptionPane.WARNING_MESSAGE
                );
            }
        });
    }

    private File chooseImageFile() {
        JFileChooser chooser = new JFileChooser();

        chooser.setDialogTitle("Choose Food Image");
        chooser.setFileFilter(new FileNameExtensionFilter(
                "Image Files (JPG, JPEG, PNG, GIF)",
                "jpg", "jpeg", "png", "gif"
        ));

        int result = chooser.showOpenDialog(dashboardPanel);

        if (result == JFileChooser.APPROVE_OPTION) {
            return chooser.getSelectedFile();
        }

        return null;
    }

    private String saveSelectedImage(File imageFile) throws IOException {
        if (imageFile == null) {
            return null;
        }

        byte[] imageBytes = Files.readAllBytes(imageFile.toPath());

        return client.server.saveMenuItemImage(
                imageBytes,
                imageFile.getName()
        );
    }

    private void updateSelectedOrderStatus(
            Order.Status newStatus,
            boolean assignRider
    ) {
        int row = dashboardPanel.getSelectedOrderRow();

        if (row < 0 || row >= currentOrders.size()) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Please select an order first.",
                    "Orders",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        OrderEntry entry = currentOrders.get(row);
        if (!Order.isValidTransition(entry.status, newStatus)) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Cannot move order #" + entry.orderId + " from " + entry.status + " to " + newStatus + ".",
                    "Invalid Transition",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }

        if (newStatus == Order.Status.CANCELLED) {
            int confirm = JOptionPane.showConfirmDialog(
                    dashboardPanel,
                    "Are you sure you want to cancel Order #" + entry.orderId + "?",
                    "Cancel Order",
                    JOptionPane.YES_NO_OPTION,
                    JOptionPane.WARNING_MESSAGE
            );
            if (confirm != JOptionPane.YES_OPTION) {
                return;
            }
        }

        long merchantId = dashboardPanel.getMerchant().getUuid();

        try {
            client.server.updateOrderStatus(
                    merchantId,
                    entry.orderId,
                    newStatus
            );

            if (assignRider) {
                boolean assigned = client.server.assignActiveRider(entry.orderId);

                String message = assigned
                        ? "Order #" + entry.orderId
                        + " is ready and assigned to an active rider."
                        : "Order #" + entry.orderId
                        + " is ready and waiting for an available rider.";

                JOptionPane.showMessageDialog(
                        dashboardPanel,
                        message,
                        "Order Updated",
                        JOptionPane.INFORMATION_MESSAGE
                );
            }

            refreshOrders();

        } catch (OrderAlreadyCancelledException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "This order is already cancelled.",
                    "Orders",
                    JOptionPane.WARNING_MESSAGE
            );

        } catch (NoSuchOrderException | IOException | IllegalStateException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Failed to update order: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void showAddMenuItemDialog() {
        JPanel panel = new JPanel(new GridLayout(5, 2, 10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JTextField nameField = new JTextField(20);
        JTextField descriptionField = new JTextField(20);
        JTextField priceField = new JTextField(20);
        JTextField categoryField = new JTextField(20);

        JLabel imageLabel = new JLabel("No image selected");
        JLabel previewLabel = new JLabel(ImageUtils.getPlaceholderIcon(48, 48));
        JButton chooseImageButton = new JButton("Choose Image");
        File[] selectedImage = new File[1];

        chooseImageButton.addActionListener(e -> {
            File file = chooseImageFile();

            if (file != null) {
                selectedImage[0] = file;
                imageLabel.setText(file.getName());
                previewLabel.setIcon(ImageUtils.loadThumbnail(file.getAbsolutePath(), 48, 48));
            }
        });

        panel.add(new JLabel("Name:"));
        panel.add(nameField);

        panel.add(new JLabel("Description:"));
        panel.add(descriptionField);

        panel.add(new JLabel("Price:"));
        panel.add(priceField);

        panel.add(new JLabel("Category:"));
        panel.add(categoryField);

        panel.add(new JLabel("Food Image (optional):"));
        JPanel imagePanel = new JPanel(new BorderLayout(8, 0));
        imagePanel.add(previewLabel, BorderLayout.WEST);
        imagePanel.add(imageLabel, BorderLayout.CENTER);
        imagePanel.add(chooseImageButton, BorderLayout.EAST);
        panel.add(imagePanel);

        int result = JOptionPane.showConfirmDialog(
                dashboardPanel,
                panel,
                "Add Menu Item",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        try {
            String name = nameField.getText().trim();
            String description = descriptionField.getText().trim();
            double price = Double.parseDouble(priceField.getText().trim());
            String category = categoryField.getText().trim();

            if (name.isEmpty()) {
                JOptionPane.showMessageDialog(
                        dashboardPanel,
                        "Name cannot be empty.",
                        "Error",
                        JOptionPane.ERROR_MESSAGE
                );
                return;
            }

            if (!Double.isFinite(price) || price <= 0) {
                JOptionPane.showMessageDialog(
                        dashboardPanel,
                        "Price must be a valid number greater than 0.",
                        "Error",
                        JOptionPane.ERROR_MESSAGE
                );
                return;
            }

            long merchantId = dashboardPanel.getMerchant().getUuid();

            MenuItem newItem = new MenuItem(
                    name,
                    description,
                    price,
                    merchantId,
                    category
            );

            if (selectedImage[0] != null) {
                String imagePath = saveSelectedImage(selectedImage[0]);
                newItem.setImagePath(imagePath);
            }

            client.server.addMenuItem(newItem);
            refreshMenu();

            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Menu item added successfully!",
                    "Success",
                    JOptionPane.INFORMATION_MESSAGE
            );

        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Invalid price format. Please enter a valid number.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );

        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Failed to add menu item: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void showEditMenuItemDialog(int row) {
        if (row < 0 || row >= currentMenuItems.size()) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Invalid menu item selection.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
            return;
        }

        MenuItem item = currentMenuItems.get(row);

        JPanel panel = new JPanel(new GridLayout(5, 2, 10, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JTextField nameField = new JTextField(item.getName(), 20);

        JTextField descriptionField = new JTextField(
                item.getDescription() != null ? item.getDescription() : "",
                20
        );

        JTextField priceField = new JTextField(
                String.valueOf(item.getPrice()),
                20
        );

        JTextField categoryField = new JTextField(
                item.getCategory() != null ? item.getCategory() : "",
                20
        );

        String existingImagePath = item.getImagePath();

        JLabel imageLabel = new JLabel(
                existingImagePath == null || existingImagePath.isBlank()
                        ? "No image currently selected"
                        : existingImagePath
        );
        JLabel previewLabel = new JLabel(ImageUtils.loadThumbnail(existingImagePath, 48, 48));

        JButton chooseImageButton = new JButton("Replace Image");
        File[] selectedImage = new File[1];

        chooseImageButton.addActionListener(e -> {
            File file = chooseImageFile();

            if (file != null) {
                selectedImage[0] = file;
                imageLabel.setText(file.getName());
                previewLabel.setIcon(ImageUtils.loadThumbnail(file.getAbsolutePath(), 48, 48));
            }
        });

        panel.add(new JLabel("Name:"));
        panel.add(nameField);

        panel.add(new JLabel("Description:"));
        panel.add(descriptionField);

        panel.add(new JLabel("Price:"));
        panel.add(priceField);

        panel.add(new JLabel("Category:"));
        panel.add(categoryField);

        panel.add(new JLabel("Food Image:"));

        JPanel imagePanel = new JPanel(new BorderLayout(8, 0));
        imagePanel.add(previewLabel, BorderLayout.WEST);
        imagePanel.add(imageLabel, BorderLayout.CENTER);
        imagePanel.add(chooseImageButton, BorderLayout.EAST);
        panel.add(imagePanel);

        int result = JOptionPane.showConfirmDialog(
                dashboardPanel,
                panel,
                "Edit Menu Item",
                JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.PLAIN_MESSAGE
        );

        if (result != JOptionPane.OK_OPTION) {
            return;
        }

        try {
            String name = nameField.getText().trim();
            String description = descriptionField.getText().trim();
            double price = Double.parseDouble(priceField.getText().trim());
            String category = categoryField.getText().trim();

            if (name.isEmpty()) {
                JOptionPane.showMessageDialog(
                        dashboardPanel,
                        "Name cannot be empty.",
                        "Error",
                        JOptionPane.ERROR_MESSAGE
                );
                return;
            }

            if (!Double.isFinite(price) || price <= 0) {
                JOptionPane.showMessageDialog(
                        dashboardPanel,
                        "Price must be a valid number greater than 0.",
                        "Error",
                        JOptionPane.ERROR_MESSAGE
                );
                return;
            }

            long merchantId = dashboardPanel.getMerchant().getUuid();

            MenuItem updatedItem = new MenuItem(
                    name,
                    description,
                    price,
                    merchantId,
                    category
            );

            updatedItem.setItemId(item.getItemId());

            // Keep the existing image unless a replacement is selected.
            updatedItem.setImagePath(existingImagePath);

            if (selectedImage[0] != null) {
                String newImagePath = saveSelectedImage(selectedImage[0]);
                updatedItem.setImagePath(newImagePath);
            }

            client.server.updateMenuItemById(
                    item.getItemId(),
                    updatedItem
            );

            refreshMenu();

            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Menu item updated successfully!",
                    "Success",
                    JOptionPane.INFORMATION_MESSAGE
            );

        } catch (NumberFormatException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Invalid price format. Please enter a valid number.",
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );

        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Failed to update menu item: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void removeMenuItem(int row) {
        if (row < 0 || row >= currentMenuItems.size()) {
            return;
        }

        MenuItem item = currentMenuItems.get(row);

        int confirm = JOptionPane.showConfirmDialog(
                dashboardPanel,
                "Are you sure you want to remove \"" + item.getName() + "\"?",
                "Remove Menu Item",
                JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE
        );

        if (confirm == JOptionPane.YES_OPTION) {
            try {
                client.server.removeMenuItemById(item.getItemId());
                refreshMenu();

                JOptionPane.showMessageDialog(
                        dashboardPanel,
                        "Menu item removed successfully!",
                        "Success",
                        JOptionPane.INFORMATION_MESSAGE
                );

            } catch (IOException ex) {
                JOptionPane.showMessageDialog(
                        dashboardPanel,
                        "Failed to remove menu item: " + ex.getMessage(),
                        "Error",
                        JOptionPane.ERROR_MESSAGE
                );
            }
        }
    }

    private void refreshOrders() {
        try {
            long userId = client.getContext().actor.getUuid();

            currentOrders = new ArrayList<>(
                    client.server.getManagedOrders(userId)
            );

            dashboardPanel.setOrders(currentOrders, loadUserDisplayMap());
            updateAnalytics();

        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Failed to refresh orders: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void updateAnalytics() {
        int totalOrders = currentOrders.size();

        long completed = currentOrders.stream()
                .filter(o -> o.status == Order.Status.DELIVERED
                        || o.status == Order.Status.RECEIVED)
                .count();

        long cancelled = currentOrders.stream()
                .filter(o -> o.status == Order.Status.CANCELLED)
                .count();

        long active = totalOrders - completed - cancelled;

        double revenue = currentOrders.stream()
                .filter(o -> o.status != Order.Status.CANCELLED
                        && o.order != null)
                .mapToDouble(o -> o.order.totalPrice)
                .sum();

        dashboardPanel.setAnalyticsMetrics(totalOrders, active, completed, cancelled, revenue);
    }

    private void viewSelectedOrderDetails() {
        int row = dashboardPanel.getSelectedOrderRow();
        if (row < 0 || row >= currentOrders.size()) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Please select an order to view.",
                    "Orders",
                    JOptionPane.WARNING_MESSAGE
            );
            return;
        }
        UiComponents.showOrderDetailsDialog(dashboardPanel, currentOrders.get(row), loadUserDisplayMap());
    }

    private Map<Long, String> loadUserDisplayMap() {
        try {
            return UiComponents.buildUserDisplayMap(client.server.getAllUsers());
        } catch (IOException ex) {
            return Collections.emptyMap();
        }
    }

    private void refreshMenu() {
        try {
            long merchantId = dashboardPanel.getMerchant().getUuid();

            currentMenuItems = new ArrayList<>(
                    client.server.getMerchantMenu(merchantId)
            );

            dashboardPanel.setMenuItems(currentMenuItems);

        } catch (IOException ex) {
            JOptionPane.showMessageDialog(
                    dashboardPanel,
                    "Failed to load menu items: " + ex.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    private void navigateToProfile() {
        client.transitionTo(new ClientProfileState(client));
    }

    private void logout() {
        client.backtrack(-1);
    }

    @Override
    public JPanel getView() {
        return dashboardPanel;
    }

    @Override
    public void onEntry() {
        refreshOrders();
        refreshMenu();
    }

    @Override
    public void onExit() {
    }

    @Override
    public void onSuspend() {
    }

    @Override
    public void onResume() {
        dashboardPanel.refreshUserDisplay();
        refreshOrders();
        refreshMenu();
    }
}
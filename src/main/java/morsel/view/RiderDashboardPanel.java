
package morsel.view;

import morsel.controller.Server;
import morsel.model.actors.Rider;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.io.IOException;
import java.util.List;

/**
 * Rider dashboard panel for delivery management.
 */
public class RiderDashboardPanel extends BaseDashboardPanel {

    private JTable availableTable;
    private DefaultTableModel availableTableModel;
    private JTable currentTable;
    private DefaultTableModel currentTableModel;
    private JTable historyTable;
    private DefaultTableModel historyTableModel;

    private JButton refreshButton;
    private JButton toggleAvailabilityButton;
    private JButton acceptButton;
    private JButton rejectButton;
    private JButton markDeliveredButton;
    private JLabel availabilityLabel;
    private boolean isAvailable;
    private final Server server;
    private final Rider rider;

    public RiderDashboardPanel(
            Rider rider,
            Runnable onLogout,
            Runnable onProfile,
            Server server) {

        super(rider, onLogout, onProfile);

        this.rider = rider;
        this.server = server;
        this.isAvailable = false;
    }

    @Override
    protected String getDashboardTitle() {
        return "Rider Dashboard";
    }

    @Override
    protected JPanel createMainContent() {
        JPanel mainPanel = new JPanel(new BorderLayout());

        // Header panel
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));

        JPanel availabilityPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        availabilityLabel = new JLabel("Status: Unavailable");
        availabilityLabel.setFont(new Font("Segoe UI", Font.BOLD, 14));
        availabilityLabel.setForeground(Color.RED);
        availabilityPanel.add(availabilityLabel);

        toggleAvailabilityButton = new JButton("Go Online");
        toggleAvailabilityButton.addActionListener(e -> toggleAvailability());

        // Apply correct initial availability colors
        updateAvailabilityUI();
        availabilityPanel.add(toggleAvailabilityButton);

        headerPanel.add(availabilityPanel, BorderLayout.WEST);

        refreshButton = new JButton("Refresh");
        headerPanel.add(refreshButton, BorderLayout.EAST);

        mainPanel.add(headerPanel, BorderLayout.NORTH);

        // Content tabs
        JTabbedPane tabbedPane = new JTabbedPane();

        // Available Deliveries tab
        JPanel deliveriesPanel = new JPanel(new BorderLayout());
        deliveriesPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel deliveriesLabel = new JLabel("Available Deliveries");
        deliveriesLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        deliveriesPanel.add(deliveriesLabel, BorderLayout.NORTH);

        availableTableModel = createReadOnlyModel(
                new String[]{"Order ID", "Merchant ID", "Customer ID", "Status"}
        );

        availableTable = new JTable(availableTableModel);
        availableTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Apply Morsel peach theme
        styleDeliveryTable(availableTable);

        JScrollPane availableScrollPane = new JScrollPane(availableTable);

        availableScrollPane.getViewport().setBackground(
                UIManager.getColor("Table.background")
        );

        availableScrollPane.setBackground(
                UIManager.getColor("Panel.background")
        );

        deliveriesPanel.add(availableScrollPane, BorderLayout.CENTER);

        JPanel deliveryActionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        acceptButton = new JButton("Accept Selected");
        rejectButton = new JButton("Reject Selected");
        deliveryActionPanel.add(acceptButton);
        deliveryActionPanel.add(rejectButton);
        deliveriesPanel.add(deliveryActionPanel, BorderLayout.SOUTH);

        tabbedPane.addTab("Available Deliveries", deliveriesPanel);

        // Current Deliveries tab
        JPanel currentDeliveriesPanel = new JPanel(new BorderLayout());
        currentDeliveriesPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel currentLabel = new JLabel("Current Deliveries");
        currentLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        currentDeliveriesPanel.add(currentLabel, BorderLayout.NORTH);

        currentTableModel = createReadOnlyModel(
                new String[]{"Order ID", "Customer ID", "Status", "Total"}
        );

        currentTable = new JTable(currentTableModel);
        currentTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Apply Morsel peach theme
        styleDeliveryTable(currentTable);

        JScrollPane currentScrollPane = new JScrollPane(currentTable);

        currentScrollPane.getViewport().setBackground(
                UIManager.getColor("Table.background")
        );

        currentScrollPane.setBackground(
                UIManager.getColor("Panel.background")
        );

        currentDeliveriesPanel.add(currentScrollPane, BorderLayout.CENTER);

        JPanel currentActionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        markDeliveredButton = new JButton("Mark as Delivered");
        currentActionPanel.add(markDeliveredButton);
        currentDeliveriesPanel.add(currentActionPanel, BorderLayout.SOUTH);

        tabbedPane.addTab("Current Deliveries", currentDeliveriesPanel);

        // History tab
        JPanel historyPanel = new JPanel(new BorderLayout());
        historyPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel historyLabel = new JLabel("Delivery History");
        historyLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        historyPanel.add(historyLabel, BorderLayout.NORTH);

        historyTableModel = createReadOnlyModel(
                new String[]{"Order ID", "Status", "Total"}
        );

        historyTable = new JTable(historyTableModel);
        historyTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);

        // Apply Morsel peach theme
        styleDeliveryTable(historyTable);

        JScrollPane historyScrollPane = new JScrollPane(historyTable);

        historyScrollPane.getViewport().setBackground(
                UIManager.getColor("Table.background")
        );

        historyScrollPane.setBackground(
                UIManager.getColor("Panel.background")
        );

        historyPanel.add(historyScrollPane, BorderLayout.CENTER);

        tabbedPane.addTab("Delivery History", historyPanel);

        mainPanel.add(tabbedPane, BorderLayout.CENTER);

        return mainPanel;
    }

    /**
     * Apply Morsel peach theme styling to delivery tables.
     */
    private void styleDeliveryTable(JTable table) {

        // Table background and text
        table.setBackground(
                UIManager.getColor("Table.background")
        );

        table.setForeground(
                UIManager.getColor("Table.foreground")
        );

        // Selected row colors
        table.setSelectionBackground(
                UIManager.getColor("Table.selectionBackground")
        );

        table.setSelectionForeground(
                UIManager.getColor("Table.selectionForeground")
        );

        // Table borders
        Color gridColor = UIManager.getColor("Table.gridColor");

        if (gridColor == null) {
            gridColor = UIManager.getColor("Component.borderColor");
        }

        if (gridColor != null) {
            table.setGridColor(gridColor);
        }

        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);

        // Row settings
        table.setRowHeight(32);
        table.setFillsViewportHeight(true);

        table.setSelectionMode(
                ListSelectionModel.SINGLE_SELECTION
        );

        // Table header styling
        JTableHeader header = table.getTableHeader();

        header.setBackground(
                UIManager.getColor("TableHeader.background")
        );

        header.setForeground(
                UIManager.getColor("TableHeader.foreground")
        );

        header.setFont(
                new Font("Segoe UI", Font.BOLD, 13)
        );

        header.setPreferredSize(
                new Dimension(0, 35)
        );
    }

    /**
     * Refresh table styling after switching themes.
     */
    public void refreshTableTheme() {

        // First refresh the Swing components
        SwingUtilities.updateComponentTreeUI(this);

        // Then reapply Morsel table colors
        styleDeliveryTable(availableTable);
        styleDeliveryTable(currentTable);
        styleDeliveryTable(historyTable);

        // Refresh scroll pane backgrounds
        availableTable.getParent().setBackground(
                UIManager.getColor("Table.background")
        );

        currentTable.getParent().setBackground(
                UIManager.getColor("Table.background")
        );

        historyTable.getParent().setBackground(
                UIManager.getColor("Table.background")
        );

        revalidate();
        repaint();
    }

    /**
     * Refresh availability button styling after switching themes.
     */
    public void refreshAvailabilityTheme() {
        updateAvailabilityUI();
    }

    private DefaultTableModel createReadOnlyModel(String[] columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    @Override
    protected void onDashboard() {
        try {
            loadAvailability();
        } catch (IOException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Failed to load availability: " + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public void setAvailableDeliveries(List<OrderEntry> orders) {
        availableTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            availableTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    entry.merchantId,
                    entry.customerId,
                    entry.status != null ? entry.status.name() : "UNKNOWN"
            });
        }
    }

    public void setCurrentDeliveries(List<OrderEntry> orders) {
        currentTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            currentTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    entry.customerId,
                    entry.status != null ? entry.status.name() : "UNKNOWN",
                    String.format("$%.2f", total)
            });
        }
    }

    public void setDeliveryHistory(List<OrderEntry> orders) {
        historyTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            historyTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    entry.status != null ? entry.status.name() : "UNKNOWN",
                    String.format("$%.2f", total)
            });
        }
    }

    public void toggleAvailability() {
        boolean newAvailability = !isAvailable;

        try {
            server.updateRiderAvailability(rider, newAvailability);
            isAvailable = newAvailability;
            updateAvailabilityUI();

            JOptionPane.showMessageDialog(
                    this,
                    isAvailable ? "You are now available for deliveries!" : "You are now offline.",
                    "Status Changed",
                    JOptionPane.INFORMATION_MESSAGE
            );
        } catch (IOException e) {
            JOptionPane.showMessageDialog(
                    this,
                    "Failed to update availability: " + e.getMessage(),
                    "Error",
                    JOptionPane.ERROR_MESSAGE
            );
        }
    }

    public void loadAvailability() throws IOException {
        isAvailable = server.getActiveRiders().stream()
                .anyMatch(activeRider -> activeRider.getUuid() == rider.getUuid());
        updateAvailabilityUI();
    }

    private void updateAvailabilityUI() {

        boolean darkMode = UIManager.getBoolean("laf.dark");

        Color onlineBackground = darkMode
                ? new Color(65, 125, 75)
                : new Color(0, 150, 0);

        Color offlineBackground = darkMode
                ? new Color(170, 65, 65)
                : new Color(200, 45, 45);

        Color statusForeground = darkMode
                ? new Color(130, 220, 145)
                : new Color(0, 150, 0);

        if (isAvailable) {

            availabilityLabel.setText("Status: Available");

            availabilityLabel.setForeground(statusForeground);

            toggleAvailabilityButton.setText("Go Offline");

            toggleAvailabilityButton.setBackground(offlineBackground);

        } else {

            availabilityLabel.setText("Status: Unavailable");

            availabilityLabel.setForeground(
                    darkMode ? new Color(255, 140, 140) : Color.RED
            );

            toggleAvailabilityButton.setText("Go Online");

            toggleAvailabilityButton.setBackground(onlineBackground);
        }

        // Explicitly apply FlatLaf component styling
        String background = isAvailable
                ? (darkMode ? "#AA4141" : "#C82D2D")
                : (darkMode ? "#417D4B" : "#009600");

        toggleAvailabilityButton.putClientProperty(
                "FlatLaf.style",
                "background: " + background
                        + "; foreground: #FFFFFF"
                        + "; focusedBackground: " + background
                        + "; hoverBackground: " + background
        );

        toggleAvailabilityButton.setForeground(Color.WHITE);
        toggleAvailabilityButton.setOpaque(true);
        toggleAvailabilityButton.setContentAreaFilled(true);
        toggleAvailabilityButton.setBorderPainted(false);
        toggleAvailabilityButton.setFocusPainted(false);

        toggleAvailabilityButton.revalidate();
        toggleAvailabilityButton.repaint();

        availabilityLabel.repaint();
    }

    public boolean isAvailable() {
        return isAvailable;
    }

    public int getSelectedAvailableRow() {
        return availableTable.getSelectedRow();
    }

    public int getSelectedCurrentRow() {
        return currentTable.getSelectedRow();
    }

    public JButton getRefreshButton() {
        return refreshButton;
    }

    public JButton getToggleAvailabilityButton() {
        return toggleAvailabilityButton;
    }

    public JButton getAcceptButton() {
        return acceptButton;
    }

    public JButton getRejectButton() {
        return rejectButton;
    }

    public JButton getMarkDeliveredButton() {
        return markDeliveredButton;
    }
}

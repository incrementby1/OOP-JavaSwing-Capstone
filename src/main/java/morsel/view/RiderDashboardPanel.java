package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;
import morsel.controller.Server;
import morsel.model.actors.Rider;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.*;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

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
    private JButton viewAvailableDetailsButton;
    private JButton markDeliveredButton;
    private JButton viewCurrentDetailsButton;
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
    protected void onThemeChanged() {
        refreshTableTheme();
        refreshAvailabilityTheme();
    }

    @Override
    protected JPanel createMainContent() {
        JPanel mainPanel = new JPanel(new BorderLayout());

        // Header panel
        JPanel headerPanel = new JPanel(new BorderLayout());
        headerPanel.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));

        JPanel availabilityPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
        availabilityLabel = UiComponents.createStatusPill();
        availabilityPanel.add(availabilityLabel);

        toggleAvailabilityButton = new JButton("Go Online");
        toggleAvailabilityButton.addActionListener(e -> toggleAvailability());
        updateAvailabilityUI();
        availabilityPanel.add(toggleAvailabilityButton);

        headerPanel.add(availabilityPanel, BorderLayout.WEST);

        refreshButton = new JButton("Refresh");
        headerPanel.add(refreshButton, BorderLayout.EAST);

        mainPanel.add(headerPanel, BorderLayout.NORTH);

        // Content tabs
        JTabbedPane tabbedPane = new JTabbedPane();

        // Available Deliveries tab
        JPanel deliveriesPanel = new JPanel(new BorderLayout(0, 10));
        deliveriesPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel deliveriesLabel = new JLabel("Available Deliveries");
        deliveriesLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        deliveriesPanel.add(deliveriesLabel, BorderLayout.NORTH);

        availableTableModel = createReadOnlyModel(
                new String[]{"Order ID", "Merchant", "Customer", "Items", "Total", "Status"}
        );
        availableTable = new JTable(availableTableModel);
        styleDeliveryTable(availableTable, 5);
        deliveriesPanel.add(new JScrollPane(availableTable), BorderLayout.CENTER);

        JPanel deliveryActionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        viewAvailableDetailsButton = new JButton("View Details");
        acceptButton = new JButton("Accept Selected");
        rejectButton = new JButton("Reject Selected");
        deliveryActionPanel.add(viewAvailableDetailsButton);
        deliveryActionPanel.add(acceptButton);
        deliveryActionPanel.add(rejectButton);
        deliveriesPanel.add(deliveryActionPanel, BorderLayout.SOUTH);

        tabbedPane.addTab("Available Deliveries", deliveriesPanel);

        // Current Deliveries tab
        JPanel currentDeliveriesPanel = new JPanel(new BorderLayout(0, 10));
        currentDeliveriesPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel currentLabel = new JLabel("Current Deliveries");
        currentLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        currentDeliveriesPanel.add(currentLabel, BorderLayout.NORTH);

        currentTableModel = createReadOnlyModel(
                new String[]{"Order ID", "Customer", "Items", "Total", "Status"}
        );
        currentTable = new JTable(currentTableModel);
        styleDeliveryTable(currentTable, 4);
        currentDeliveriesPanel.add(new JScrollPane(currentTable), BorderLayout.CENTER);

        JPanel currentActionPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        viewCurrentDetailsButton = new JButton("View Details");
        markDeliveredButton = new JButton("Mark as Delivered");
        currentActionPanel.add(viewCurrentDetailsButton);
        currentActionPanel.add(markDeliveredButton);
        currentDeliveriesPanel.add(currentActionPanel, BorderLayout.SOUTH);

        tabbedPane.addTab("Current Deliveries", currentDeliveriesPanel);

        // History tab
        JPanel historyPanel = new JPanel(new BorderLayout(0, 10));
        historyPanel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel historyLabel = new JLabel("Delivery History");
        historyLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));
        historyPanel.add(historyLabel, BorderLayout.NORTH);

        historyTableModel = createReadOnlyModel(
                new String[]{"Order ID", "Status", "Total"}
        );
        historyTable = new JTable(historyTableModel);
        styleDeliveryTable(historyTable, 1);
        historyPanel.add(new JScrollPane(historyTable), BorderLayout.CENTER);

        tabbedPane.addTab("Delivery History", historyPanel);

        mainPanel.add(tabbedPane, BorderLayout.CENTER);

        return mainPanel;
    }

    private void styleDeliveryTable(JTable table, int statusColumnIndex) {
        table.setRowHeight(32);
        table.setFillsViewportHeight(true);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(statusColumnIndex).setCellRenderer(UiComponents.createStatusBadgeRenderer());

        JTableHeader header = table.getTableHeader();
        header.setFont(new Font("Segoe UI", Font.BOLD, 13));
        header.setPreferredSize(new Dimension(0, 35));
    }

    public void refreshTableTheme() {
        SwingUtilities.updateComponentTreeUI(this);
        styleDeliveryTable(availableTable, 5);
        styleDeliveryTable(currentTable, 4);
        styleDeliveryTable(historyTable, 1);
        revalidate();
        repaint();
    }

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
        setAvailableDeliveries(orders, Collections.emptyMap());
    }

    public void setAvailableDeliveries(List<OrderEntry> orders, Map<Long, String> userNames) {
        availableTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            int itemCount = countItems(entry);
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            availableTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.merchantId, userNames),
                    UiComponents.formatUserReference(entry.customerId, userNames),
                    itemCount + " item(s)",
                    String.format("$%.2f", total),
                    entry.status != null ? entry.status.name() : "UNKNOWN"
            });
        }
    }

    public void setCurrentDeliveries(List<OrderEntry> orders) {
        setCurrentDeliveries(orders, Collections.emptyMap());
    }

    public void setCurrentDeliveries(List<OrderEntry> orders, Map<Long, String> userNames) {
        currentTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            int itemCount = countItems(entry);
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            currentTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.customerId, userNames),
                    itemCount + " item(s)",
                    String.format("$%.2f", total),
                    entry.status != null ? entry.status.name() : "UNKNOWN"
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

    private int countItems(OrderEntry entry) {
        if (entry.order == null || entry.order.items == null) {
            return 0;
        }
        return entry.order.items.stream().mapToInt(i -> i.quantity).sum();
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
        if (isAvailable) {
            UiComponents.styleStatusPill(availabilityLabel, "● ONLINE — Available", true);
            toggleAvailabilityButton.setText("Go Offline");
            toggleAvailabilityButton.putClientProperty(
                    FlatClientProperties.STYLE,
                    "background: $Morsel.status.dangerBg; foreground: $Morsel.status.dangerFg; font: bold"
            );
        } else {
            UiComponents.styleStatusPill(availabilityLabel, "○ OFFLINE — Unavailable", false);
            toggleAvailabilityButton.setText("Go Online");
            toggleAvailabilityButton.putClientProperty(
                    FlatClientProperties.STYLE,
                    "background: $Morsel.status.successBg; foreground: $Morsel.status.successFg; font: bold"
            );
        }
        toggleAvailabilityButton.setFocusPainted(false);
        toggleAvailabilityButton.revalidate();
        toggleAvailabilityButton.repaint();
        availabilityLabel.revalidate();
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

    public JButton getViewAvailableDetailsButton() {
        return viewAvailableDetailsButton;
    }

    public JButton getMarkDeliveredButton() {
        return markDeliveredButton;
    }

    public JButton getViewCurrentDetailsButton() {
        return viewCurrentDetailsButton;
    }
}

package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;
import morsel.controller.Server;
import morsel.model.actors.Rider;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Rider dashboard panel aligned to Stitch wireframes for delivery management.
 */
public class RiderDashboardPanel extends BaseDashboardPanel {

    private JTable availableTable;
    private DefaultTableModel availableTableModel;
    private JLabel availableCountLabel;
    private JTable currentTable;
    private DefaultTableModel currentTableModel;
    private JLabel currentCountLabel;
    private JTable historyTable;
    private DefaultTableModel historyTableModel;
    private JLabel historyCountLabel;

    private JButton refreshButton;
    private JButton toggleAvailabilityButton;
    private JButton acceptButton;
    private JButton rejectButton;
    private JButton viewAvailableDetailsButton;
    private JButton markDeliveredButton;
    private JButton viewCurrentDetailsButton;
    private JLabel availabilityLabel;
    private boolean isAvailable;
    private UiBuilder.SegmentedTabs tabbedPane;
    private final Server server;
    private final Rider rider;

    public RiderDashboardPanel(Rider rider, Runnable onLogout, Runnable onProfile, Server server) {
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
        updateAvailabilityUI();
        revalidate();
        repaint();
    }

    @Override
    protected JPanel createMainContent() {
        JPanel mainPanel = new JPanel(new BorderLayout(0, 12));

        availabilityLabel = UiComponents.createStatusPill();
        toggleAvailabilityButton = new JButton("Go Online");
        toggleAvailabilityButton.addActionListener(e -> toggleAvailability());
        updateAvailabilityUI();
        refreshButton = new JButton("Refresh", UiIcons.of(UiIcons.Kind.REFRESH));
        refreshButton.setIconTextGap(8);

        mainPanel.add(UiBuilder.toolbarCard(
                UiBuilder.actionBar(FlowLayout.LEFT, availabilityLabel, toggleAvailabilityButton),
                UiBuilder.actionBar(FlowLayout.RIGHT, refreshButton)
        ), BorderLayout.NORTH);

        tabbedPane = UiBuilder.segmentedTabs();

        // Available Deliveries
        UiBuilder.TableBundle availableBundle = UiBuilder.table("Order ID", "Merchant", "Customer", "Items", "Total", "Status")
                .statusColumn(5)
                .build();
        availableTable = availableBundle.table();
        availableTableModel = availableBundle.model();
        availableCountLabel = new JLabel("Showing 0 available deliveries");

        viewAvailableDetailsButton = new JButton("View Details");
        acceptButton = UiComponents.stylePrimaryButton(new JButton("Accept Selected"));
        rejectButton = new JButton("Reject Selected");
        tabbedPane.addTab("Available Deliveries", UiBuilder.tabSection(
                "Available Deliveries",
                null,
                UiBuilder.toolbarCard(UiBuilder.actionBar(FlowLayout.LEFT, viewAvailableDetailsButton, acceptButton, rejectButton), null),
                UiBuilder.tableCard(availableBundle, availableCountLabel, null),
                null
        ));

        // Current Deliveries
        UiBuilder.TableBundle currentBundle = UiBuilder.table("Order ID", "Customer", "Items", "Total", "Status")
                .statusColumn(4)
                .build();
        currentTable = currentBundle.table();
        currentTableModel = currentBundle.model();
        currentCountLabel = new JLabel("Showing 0 active deliveries");

        viewCurrentDetailsButton = new JButton("View Details");
        markDeliveredButton = UiComponents.stylePrimaryButton(new JButton("Mark as Delivered"));
        tabbedPane.addTab("Current Deliveries", UiBuilder.tabSection(
                "Current Deliveries",
                null,
                UiBuilder.toolbarCard(UiBuilder.actionBar(FlowLayout.LEFT, viewCurrentDetailsButton, markDeliveredButton), null),
                UiBuilder.tableCard(currentBundle, currentCountLabel, null),
                null
        ));

        // Delivery History
        UiBuilder.TableBundle historyBundle = UiBuilder.table("Order ID", "Status", "Total")
                .statusColumn(1)
                .build();
        historyTable = historyBundle.table();
        historyTableModel = historyBundle.model();
        historyCountLabel = new JLabel("Showing 0 completed deliveries");

        tabbedPane.addTab("Delivery History", UiBuilder.tabSection(
                "Delivery History",
                null,
                null,
                UiBuilder.tableCard(historyBundle, historyCountLabel, null),
                null
        ));

        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        return mainPanel;
    }

    @Override
    protected void onDashboard() {
        if (tabbedPane != null) {
            tabbedPane.setSelectedIndex(0);
        }
        try {
            loadAvailability();
        } catch (IOException e) {
            UiComponents.showError(this, "Failed to load availability: " + e.getMessage());
        }
    }

    public void setAvailableDeliveries(List<OrderEntry> orders, Map<Long, String> userNames) {
        availableTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            availableTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.merchantId, userNames),
                    UiComponents.formatUserReference(entry.customerId, userNames),
                    countItems(entry) + " item(s)",
                    String.format("$%.2f", total),
                    entry.status != null ? entry.status.name() : "UNKNOWN"
            });
        }
        availableCountLabel.setText("Showing " + orders.size() + " available delivery(ies)");
    }

    public void setAvailableDeliveries(List<OrderEntry> orders) {
        setAvailableDeliveries(orders, Collections.emptyMap());
    }

    public void setCurrentDeliveries(List<OrderEntry> orders, Map<Long, String> userNames) {
        currentTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            currentTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.customerId, userNames),
                    countItems(entry) + " item(s)",
                    String.format("$%.2f", total),
                    entry.status != null ? entry.status.name() : "UNKNOWN"
            });
        }
        currentCountLabel.setText("Showing " + orders.size() + " active delivery(ies)");
    }

    public void setCurrentDeliveries(List<OrderEntry> orders) {
        setCurrentDeliveries(orders, Collections.emptyMap());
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
        historyCountLabel.setText("Showing " + orders.size() + " historical delivery(ies)");
    }

    private int countItems(OrderEntry entry) {
        return (entry.order == null || entry.order.items == null) ? 0
                : entry.order.items.stream().mapToInt(i -> i.quantity).sum();
    }

    public void toggleAvailability() {
        boolean next = !isAvailable;
        try {
            server.updateRiderAvailability(rider, next);
            isAvailable = next;
            updateAvailabilityUI();
            UiComponents.showInfo(this, "Status Changed",
                    isAvailable ? "You are now available for deliveries!" : "You are now offline.");
        } catch (IOException e) {
            UiComponents.showError(this, "Failed to update availability: " + e.getMessage());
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
            toggleAvailabilityButton.putClientProperty(FlatClientProperties.STYLE,
                    "background: $Morsel.status.dangerBg; hoverBackground: $Morsel.status.dangerHoverBg; pressedBackground: $Morsel.status.dangerPressedBg; foreground: $Morsel.status.dangerFg; font: bold");
        } else {
            UiComponents.styleStatusPill(availabilityLabel, "○ OFFLINE — Unavailable", false);
            toggleAvailabilityButton.setText("Go Online");
            toggleAvailabilityButton.putClientProperty(FlatClientProperties.STYLE,
                    "background: $Morsel.status.successBg; hoverBackground: $Morsel.status.successHoverBg; pressedBackground: $Morsel.status.successPressedBg; foreground: $Morsel.status.successFg; font: bold");
        }
        toggleAvailabilityButton.setFocusPainted(false);
        toggleAvailabilityButton.repaint();
        availabilityLabel.repaint();
    }

    public boolean isAvailable() { return isAvailable; }
    public int getSelectedAvailableRow() { return availableTable.getSelectedRow(); }
    public int getSelectedCurrentRow() { return currentTable.getSelectedRow(); }
    public JButton getRefreshButton() { return refreshButton; }
    public JButton getToggleAvailabilityButton() { return toggleAvailabilityButton; }
    public JButton getAcceptButton() { return acceptButton; }
    public JButton getRejectButton() { return rejectButton; }
    public JButton getViewAvailableDetailsButton() { return viewAvailableDetailsButton; }
    public JButton getMarkDeliveredButton() { return markDeliveredButton; }
    public JButton getViewCurrentDetailsButton() { return viewCurrentDetailsButton; }
}

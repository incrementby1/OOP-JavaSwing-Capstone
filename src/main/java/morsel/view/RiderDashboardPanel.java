package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;
import morsel.controller.Server;
import morsel.model.actors.Rider;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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
    private Runnable onAvailabilityChanged;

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
        if (onAvailabilityChanged != null) {
            onAvailabilityChanged.run();
        }
    }

    public void setOnAvailabilityChanged(Runnable onAvailabilityChanged) {
        this.onAvailabilityChanged = onAvailabilityChanged;
    }

    public void setAvailableDeliveries(List<OrderEntry> orders, Map<Long, String> userNames) {
        List<Object[]> candidateRows = new ArrayList<>(orders.size());
        for (OrderEntry entry : orders) {
            BigDecimal total = orderTotalDecimal(entry);
            candidateRows.add(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.merchantId, userNames),
                    UiComponents.formatUserReference(entry.customerId, userNames),
                    countItems(entry) + " item(s)",
                    UiComponents.formatCurrency(total),
                    entry.status != null ? entry.status.name() : "UNKNOWN"
            });
        }
        updateTablePreservingSelection(availableTable, availableTableModel, candidateRows);
        availableCountLabel.setText("Showing " + orders.size() + " available delivery(ies)");
    }

    public void setAvailableDeliveries(List<OrderEntry> orders) {
        setAvailableDeliveries(orders, Collections.emptyMap());
    }

    public void setCurrentDeliveries(List<OrderEntry> orders, Map<Long, String> userNames) {
        List<Object[]> candidateRows = new ArrayList<>(orders.size());
        for (OrderEntry entry : orders) {
            BigDecimal total = orderTotalDecimal(entry);
            candidateRows.add(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.customerId, userNames),
                    countItems(entry) + " item(s)",
                    UiComponents.formatCurrency(total),
                    entry.status != null ? entry.status.name() : "UNKNOWN"
            });
        }
        updateTablePreservingSelection(currentTable, currentTableModel, candidateRows);
        currentCountLabel.setText("Showing " + orders.size() + " active delivery(ies)");
    }

    public void setCurrentDeliveries(List<OrderEntry> orders) {
        setCurrentDeliveries(orders, Collections.emptyMap());
    }

    public void setDeliveryHistory(List<OrderEntry> orders) {
        List<Object[]> candidateRows = new ArrayList<>(orders.size());
        for (OrderEntry entry : orders) {
            BigDecimal total = orderTotalDecimal(entry);
            candidateRows.add(new Object[]{
                    "#" + entry.orderId,
                    entry.status != null ? entry.status.name() : "UNKNOWN",
                    UiComponents.formatCurrency(total)
            });
        }
        updateTablePreservingSelection(historyTable, historyTableModel, candidateRows);
        historyCountLabel.setText("Showing " + orders.size() + " historical delivery(ies)");
    }

    private static void updateTablePreservingSelection(JTable table, DefaultTableModel model, List<Object[]> candidateRows) {
        if (rowsEqual(model, candidateRows)) {
            return;
        }
        int selectedRow = table.getSelectedRow();
        Object selectedOrderId = (selectedRow >= 0 && selectedRow < model.getRowCount())
                ? model.getValueAt(selectedRow, 0)
                : null;

        model.setRowCount(0);
        for (Object[] row : candidateRows) {
            model.addRow(row);
        }

        if (selectedOrderId != null) {
            for (int r = 0; r < model.getRowCount(); r++) {
                if (Objects.equals(model.getValueAt(r, 0), selectedOrderId)) {
                    table.setRowSelectionInterval(r, r);
                    break;
                }
            }
        }
    }

    private static boolean rowsEqual(DefaultTableModel model, List<Object[]> candidateRows) {
        if (model.getRowCount() != candidateRows.size()) {
            return false;
        }
        for (int r = 0; r < candidateRows.size(); r++) {
            Object[] row = candidateRows.get(r);
            if (model.getColumnCount() != row.length) {
                return false;
            }
            for (int c = 0; c < row.length; c++) {
                if (!Objects.equals(model.getValueAt(r, c), row[c])) {
                    return false;
                }
            }
        }
        return true;
    }

    private static BigDecimal orderTotalDecimal(OrderEntry entry) {
        if (entry == null || entry.order == null) {
            return BigDecimal.ZERO;
        }
        if (entry.order.items != null && !entry.order.items.isEmpty()) {
            BigDecimal sum = BigDecimal.ZERO;
            for (Order.LineItem item : entry.order.items) {
                if (item != null) {
                    sum = sum.add(item.subtotalDecimal());
                }
            }
            return sum.setScale(2, RoundingMode.HALF_UP);
        }
        return Double.isFinite(entry.order.totalPrice)
                ? BigDecimal.valueOf(entry.order.totalPrice)
                : BigDecimal.ZERO;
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
            if (onAvailabilityChanged != null) {
                onAvailabilityChanged.run();
            }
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

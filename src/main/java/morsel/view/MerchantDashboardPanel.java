package morsel.view;

import morsel.model.actors.Merchant;
import morsel.model.data.MenuItem;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Merchant dashboard panel aligned to Stitch wireframes.
 */
public class MerchantDashboardPanel extends BaseDashboardPanel {

    private JTable ordersTable;
    private DefaultTableModel ordersTableModel;
    private JLabel ordersCountLabel;
    private JLabel ordersStripTotalLabel;
    private JLabel ordersStripActiveLabel;
    private JLabel ordersStripCompletedLabel;

    private JButton viewOrderDetailsButton;
    private JButton markPreparingButton;
    private JButton readyForPickupButton;
    private JButton cancelOrderButton;

    private JTable menuTable;
    private DefaultTableModel menuTableModel;
    private JLabel menuCountLabel;

    private JLabel totalOrdersKpiLabel;
    private JLabel activeOrdersKpiLabel;
    private JLabel completedOrdersKpiLabel;
    private JLabel revenueKpiLabel;
    private JPanel analyticsStatusRows;
    private JPanel analyticsRecentFeed;

    private JButton refreshButton;
    private JButton addItemButton;
    private JButton editItemButton;
    private JButton removeItemButton;
    private UiBuilder.SegmentedTabs tabbedPane;
    private final Merchant merchant;

    public MerchantDashboardPanel(Merchant merchant, Runnable onLogout, Runnable onProfile) {
        super(merchant, onLogout, onProfile);
        this.merchant = merchant;
    }

    @Override
    protected String getDashboardTitle() {
        return "Merchant Dashboard";
    }

    @Override
    protected JPanel createMainContent() {
        tabbedPane = UiBuilder.segmentedTabs();

        // Orders Tab
        ordersStripTotalLabel = new JLabel("0");
        ordersStripActiveLabel = new JLabel("0");
        ordersStripCompletedLabel = new JLabel("0");
        JPanel ordersKpiStrip = UiComponents.createKpiStrip(
                UiComponents.createKpiCard("Incoming & Total", ordersStripTotalLabel),
                UiComponents.createKpiCard("Active Queue", ordersStripActiveLabel),
                UiComponents.createKpiCard("Completed", ordersStripCompletedLabel)
        );

        viewOrderDetailsButton = new JButton("View Order Items");
        markPreparingButton = new JButton("Mark Preparing");
        readyForPickupButton = UiComponents.stylePrimaryButton(new JButton("Ready (Assign Rider)"));
        cancelOrderButton = new JButton("Cancel Order");
        refreshButton = new JButton("Refresh", UiIcons.of(UiIcons.Kind.REFRESH));
        refreshButton.setIconTextGap(8);

        JPanel ordersToolbar = UiBuilder.toolbarCard(
                UiBuilder.actionBar(FlowLayout.LEFT, viewOrderDetailsButton, markPreparingButton, readyForPickupButton, cancelOrderButton),
                UiBuilder.actionBar(FlowLayout.RIGHT, refreshButton)
        );

        UiBuilder.TableBundle ordersBundle = UiBuilder.table("Order ID", "Customer", "Status", "Items", "Total")
                .statusColumn(2)
                .build();
        ordersTable = ordersBundle.table();
        ordersTableModel = ordersBundle.model();
        ordersCountLabel = new JLabel("Showing 0 orders");

        tabbedPane.addTab("Orders", UiBuilder.tabSection(
                "Incoming & Active Orders",
                ordersKpiStrip,
                ordersToolbar,
                UiBuilder.tableCard(ordersBundle, ordersCountLabel, null),
                null
        ));

        // Menu Management Tab
        addItemButton = UiComponents.stylePrimaryButton(new JButton("Add Menu Item"));
        editItemButton = new JButton("Edit Menu Item");
        removeItemButton = new JButton("Remove Menu Item");

        JPanel menuToolbar = UiBuilder.toolbarCard(
                UiBuilder.actionBar(FlowLayout.LEFT, addItemButton, editItemButton, removeItemButton),
                null
        );

        UiBuilder.TableBundle menuBundle = UiBuilder.table("Image", "Name", "Description", "Price", "Category")
                .columnClass(0, ImageIcon.class)
                .columnWidth(0, 70, 84)
                .rowHeight(60)
                .build();
        menuTable = menuBundle.table();
        menuTableModel = menuBundle.model();
        menuCountLabel = new JLabel("Showing 0 menu items");

        tabbedPane.addTab("Menu Management", UiBuilder.tabSection(
                "Your Menu Items",
                null,
                menuToolbar,
                UiBuilder.tableCard(menuBundle, menuCountLabel, null),
                null
        ));

        // Analytics Tab (wireframe_system_dashboard)
        totalOrdersKpiLabel = new JLabel("0");
        activeOrdersKpiLabel = new JLabel("0");
        completedOrdersKpiLabel = new JLabel("0");
        revenueKpiLabel = new JLabel("$0.00");
        JPanel analyticsStrip = UiComponents.createKpiStrip(
                UiComponents.createKpiCard("Total Orders", totalOrdersKpiLabel),
                UiComponents.createKpiCard("Active Orders", activeOrdersKpiLabel),
                UiComponents.createKpiCard("Completed Orders", completedOrdersKpiLabel),
                UiComponents.createKpiCard("Total Revenue", revenueKpiLabel)
        );

        analyticsStatusRows = new JPanel();
        analyticsStatusRows.setOpaque(false);
        analyticsStatusRows.setLayout(new BoxLayout(analyticsStatusRows, BoxLayout.Y_AXIS));

        analyticsRecentFeed = new JPanel();
        analyticsRecentFeed.setOpaque(false);
        analyticsRecentFeed.setLayout(new BoxLayout(analyticsRecentFeed, BoxLayout.Y_AXIS));

        tabbedPane.addTab("Analytics", UiBuilder.tabSection(
                "Sales Analytics",
                analyticsStrip,
                null,
                UiComponents.createOverviewSplit("Order Pipeline Summary", analyticsStatusRows, "Recent Orders", analyticsRecentFeed),
                null
        ));

        return tabbedPane;
    }

    @Override
    protected void onDashboard() {
        if (tabbedPane != null) {
            tabbedPane.setSelectedIndex(0);
        }
    }

    public void setOrders(List<OrderEntry> orders, Map<Long, String> userNames) {
        ordersTableModel.setRowCount(0);
        int active = 0;
        int completed = 0;
        for (OrderEntry entry : orders) {
            int itemCount = (entry.order != null && entry.order.items != null)
                    ? entry.order.items.stream().mapToInt(i -> i.quantity).sum()
                    : 0;
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            if (entry.status == Order.Status.DELIVERED || entry.status == Order.Status.RECEIVED) completed++;
            else if (entry.status != Order.Status.CANCELLED) active++;

            ordersTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.customerId, userNames),
                    entry.status != null ? entry.status.name() : "UNKNOWN",
                    itemCount + " item(s)",
                    String.format("$%.2f", total)
            });
        }
        ordersStripTotalLabel.setText(String.valueOf(orders.size()));
        ordersStripActiveLabel.setText(String.valueOf(active));
        ordersStripCompletedLabel.setText(String.valueOf(completed));
        ordersCountLabel.setText("Showing " + orders.size() + " order(s)");
        rebuildAnalyticsOverview(orders);
    }

    public void setOrders(List<OrderEntry> orders) {
        setOrders(orders, Collections.emptyMap());
    }

    public void setAnalyticsMetrics(int totalOrders, long activeOrders, long completedOrders, long cancelledOrders, double totalRevenue) {
        totalOrdersKpiLabel.setText(String.valueOf(totalOrders));
        activeOrdersKpiLabel.setText(String.valueOf(activeOrders));
        completedOrdersKpiLabel.setText(String.valueOf(completedOrders));
        revenueKpiLabel.setText(String.format("$%.2f", totalRevenue));
    }

    private void rebuildAnalyticsOverview(List<OrderEntry> orders) {
        if (analyticsStatusRows == null || analyticsRecentFeed == null) return;
        long active = orders.stream().filter(o -> o.status != Order.Status.DELIVERED && o.status != Order.Status.RECEIVED && o.status != Order.Status.CANCELLED).count();
        long completed = orders.stream().filter(o -> o.status == Order.Status.DELIVERED || o.status == Order.Status.RECEIVED).count();
        long cancelled = orders.stream().filter(o -> o.status == Order.Status.CANCELLED).count();

        analyticsStatusRows.removeAll();
        analyticsStatusRows.add(UiComponents.createStatusRow("Active Kitchen & Dispatch Queue", active + " order(s) currently in progress", active > 0 ? "IN PROGRESS" : "CLEAR", true));
        analyticsStatusRows.add(Box.createVerticalStrut(10));
        analyticsStatusRows.add(UiComponents.createStatusRow("Fulfilled Orders", completed + " order(s) delivered or received", "COMPLETED", true));
        analyticsStatusRows.add(Box.createVerticalStrut(10));
        analyticsStatusRows.add(UiComponents.createStatusRow("Cancelled Orders", cancelled + " order(s) cancelled", cancelled == 0 ? "NONE" : cancelled + " CANCELLED", cancelled == 0));

        analyticsRecentFeed.removeAll();
        if (orders.isEmpty()) {
            analyticsRecentFeed.add(UiComponents.createFeedItem("NO ORDERS", "Incoming orders will appear here."));
        } else {
            int start = Math.max(0, orders.size() - 4);
            for (int i = orders.size() - 1; i >= start; i--) {
                OrderEntry e = orders.get(i);
                double total = e.order != null ? e.order.totalPrice : 0.0;
                analyticsRecentFeed.add(UiComponents.createFeedItem(
                        e.status != null ? e.status.name() : "UNKNOWN",
                        "Order #" + e.orderId + " · $" + String.format("%.2f", total)
                ));
                if (i > start) analyticsRecentFeed.add(Box.createVerticalStrut(8));
            }
        }
        analyticsStatusRows.revalidate();
        analyticsStatusRows.repaint();
        analyticsRecentFeed.revalidate();
        analyticsRecentFeed.repaint();
    }

    public void setMenuItems(List<MenuItem> items) {
        menuTableModel.setRowCount(0);
        for (MenuItem item : items) {
            menuTableModel.addRow(new Object[]{
                    ImageUtils.loadThumbnail(item.getImagePath(), 48, 48),
                    item.getName(),
                    item.getDescription(),
                    String.format("$%.2f", item.getPrice()),
                    item.getCategory()
            });
        }
        menuCountLabel.setText("Showing " + items.size() + " menu item(s)");
    }

    public int getSelectedOrderRow() { return ordersTable.getSelectedRow(); }
    public int getSelectedMenuItemRow() { return menuTable.getSelectedRow(); }
    public Merchant getMerchant() { return merchant; }
    public JButton getRefreshButton() { return refreshButton; }
    public JButton getViewOrderDetailsButton() { return viewOrderDetailsButton; }
    public JButton getAddItemButton() { return addItemButton; }
    public JButton getEditItemButton() { return editItemButton; }
    public JButton getRemoveItemButton() { return removeItemButton; }
    public JButton getMarkPreparingButton() { return markPreparingButton; }
    public JButton getReadyForPickupButton() { return readyForPickupButton; }
    public JButton getCancelOrderButton() { return cancelOrderButton; }
}

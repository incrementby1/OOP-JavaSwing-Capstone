package morsel.view;

import morsel.model.actors.Merchant;
import morsel.model.data.MenuItem;
import morsel.model.data.OrderEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Merchant dashboard panel built with UiBuilder for orders, menu CRUD, and sales KPIs.
 */
public class MerchantDashboardPanel extends BaseDashboardPanel {

    private JTable ordersTable;
    private DefaultTableModel ordersTableModel;
    private JButton viewOrderDetailsButton;
    private JButton markPreparingButton;
    private JButton readyForPickupButton;
    private JButton cancelOrderButton;

    private JTable menuTable;
    private DefaultTableModel menuTableModel;
    private JLabel totalOrdersKpiLabel;
    private JLabel activeOrdersKpiLabel;
    private JLabel completedOrdersKpiLabel;
    private JLabel cancelledOrdersKpiLabel;
    private JLabel revenueKpiLabel;

    private JButton refreshButton;
    private JButton addItemButton;
    private JButton editItemButton;
    private JButton removeItemButton;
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
        JPanel mainPanel = new JPanel(new BorderLayout());
        refreshButton = new JButton("Refresh");
        mainPanel.add(UiBuilder.actionBar(FlowLayout.RIGHT, refreshButton), BorderLayout.NORTH);

        JTabbedPane tabbedPane = new JTabbedPane();

        // Orders Tab
        UiBuilder.TableBundle ordersBundle = UiBuilder.table("Order ID", "Customer", "Status", "Items", "Total")
                .statusColumn(2)
                .build();
        ordersTable = ordersBundle.table();
        ordersTableModel = ordersBundle.model();

        viewOrderDetailsButton = new JButton("View Order Items");
        markPreparingButton = new JButton("Mark Preparing");
        readyForPickupButton = new JButton("Ready (Assign Rider)");
        cancelOrderButton = new JButton("Cancel Order");
        tabbedPane.addTab("Orders", UiBuilder.tabSection(
                "Incoming & Active Orders",
                null,
                ordersBundle.scrollPane(),
                UiBuilder.actionBar(FlowLayout.LEFT, viewOrderDetailsButton, markPreparingButton, readyForPickupButton, cancelOrderButton)
        ));

        // Menu Tab
        UiBuilder.TableBundle menuBundle = UiBuilder.table("Image", "Name", "Description", "Price", "Category")
                .columnClass(0, ImageIcon.class)
                .columnWidth(0, 70, 84)
                .rowHeight(60)
                .build();
        menuTable = menuBundle.table();
        menuTableModel = menuBundle.model();

        addItemButton = new JButton("Add Menu Item");
        editItemButton = new JButton("Edit Menu Item");
        removeItemButton = new JButton("Remove Menu Item");
        tabbedPane.addTab("Menu Management", UiBuilder.tabSection(
                "Your Menu Items",
                null,
                menuBundle.scrollPane(),
                UiBuilder.actionBar(FlowLayout.LEFT, addItemButton, editItemButton, removeItemButton)
        ));

        // Analytics Tab
        JPanel kpiGrid = new JPanel(new GridLayout(2, 3, 16, 16));
        kpiGrid.setOpaque(false);
        totalOrdersKpiLabel = new JLabel("0");
        activeOrdersKpiLabel = new JLabel("0");
        completedOrdersKpiLabel = new JLabel("0");
        cancelledOrdersKpiLabel = new JLabel("0");
        revenueKpiLabel = new JLabel("$0.00");

        kpiGrid.add(UiComponents.createKpiCard("Total Orders", totalOrdersKpiLabel));
        kpiGrid.add(UiComponents.createKpiCard("Active Orders", activeOrdersKpiLabel));
        kpiGrid.add(UiComponents.createKpiCard("Completed Orders", completedOrdersKpiLabel));
        kpiGrid.add(UiComponents.createKpiCard("Cancelled Orders", cancelledOrdersKpiLabel));
        kpiGrid.add(UiComponents.createKpiCard("Total Revenue", revenueKpiLabel));

        JPanel kpiWrapper = new JPanel(new BorderLayout());
        kpiWrapper.setOpaque(false);
        kpiWrapper.add(kpiGrid, BorderLayout.NORTH);
        tabbedPane.addTab("Analytics", UiBuilder.tabSection("Sales Analytics", null, kpiWrapper, null));

        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        return mainPanel;
    }

    @Override
    protected void onDashboard() {}

    public void setOrders(List<OrderEntry> orders, Map<Long, String> userNames) {
        ordersTableModel.setRowCount(0);
        for (OrderEntry entry : orders) {
            int itemCount = (entry.order != null && entry.order.items != null)
                    ? entry.order.items.stream().mapToInt(i -> i.quantity).sum()
                    : 0;
            double total = entry.order != null ? entry.order.totalPrice : 0.0;
            ordersTableModel.addRow(new Object[]{
                    "#" + entry.orderId,
                    UiComponents.formatUserReference(entry.customerId, userNames),
                    entry.status != null ? entry.status.name() : "UNKNOWN",
                    itemCount + " item(s)",
                    String.format("$%.2f", total)
            });
        }
    }

    public void setOrders(List<OrderEntry> orders) {
        setOrders(orders, Collections.emptyMap());
    }

    public void setAnalyticsMetrics(int totalOrders, long activeOrders, long completedOrders, long cancelledOrders, double totalRevenue) {
        totalOrdersKpiLabel.setText(String.valueOf(totalOrders));
        activeOrdersKpiLabel.setText(String.valueOf(activeOrders));
        completedOrdersKpiLabel.setText(String.valueOf(completedOrders));
        cancelledOrdersKpiLabel.setText(String.valueOf(cancelledOrders));
        revenueKpiLabel.setText(String.format("$%.2f", totalRevenue));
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

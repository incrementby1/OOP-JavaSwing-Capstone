package morsel.view;

import com.formdev.flatlaf.FlatClientProperties;
import morsel.model.data.Order;
import morsel.model.data.OrderEntry;
import morsel.model.data.UserEntry;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.*;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * Shared FlatLaf UI components, renderers, and dialogs used across Morsel dashboards.
 */
public final class UiComponents {

    private UiComponents() {
    }

    public static void showError(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void showWarning(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.WARNING_MESSAGE);
    }

    public static void showInfo(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String title, String message) {
        return JOptionPane.showConfirmDialog(
                parent, message, title, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE
        ) == JOptionPane.YES_OPTION;
    }

    /**
     * Styles a primary CTA button using the active brand accent color.
     */
    public static JButton stylePrimaryButton(JButton button) {
        button.putClientProperty(
                FlatClientProperties.STYLE,
                "background: $Component.accentColor; foreground: $Morsel.accentButtonFg; font: bold"
        );
        return button;
    }

    /**
     * Creates a theme-adaptive rounded card panel.
     */
    public static JPanel createCardPanel(LayoutManager layout, int padding) {
        JPanel card = new JPanel(layout);
        card.setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
        card.putClientProperty(
                FlatClientProperties.STYLE,
                "arc: 16; background: $Morsel.cardBackground; border: 1,1,1,1, $Component.borderColor, 1, 16"
        );
        return card;
    }

    /**
     * Creates a single-row fluid KPI strip matching the Stitch wireframe templates.
     */
    public static JPanel createKpiStrip(JPanel... cards) {
        JPanel strip = new JPanel(new GridLayout(1, cards.length, 14, 14));
        strip.setOpaque(false);
        for (JPanel card : cards) {
            strip.add(card);
        }
        return strip;
    }

    /**
     * Creates a Stitch 8/4 split overview section with a primary panel on the left and side feed on the right.
     */
    public static JPanel createOverviewSplit(
            String leftTitle, JComponent leftContent,
            String rightTitle, JComponent rightContent
    ) {
        JPanel split = new JPanel(new GridBagLayout());
        split.setOpaque(false);

        JPanel leftCard = createCardPanel(new BorderLayout(0, 12), 18);
        JLabel leftHeader = new JLabel(leftTitle);
        leftHeader.setFont(new Font("Segoe UI", Font.BOLD, 15));
        leftCard.add(leftHeader, BorderLayout.NORTH);
        leftCard.add(leftContent, BorderLayout.CENTER);

        JPanel rightCard = new JPanel(new BorderLayout(0, 12));
        rightCard.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        rightCard.putClientProperty(
                FlatClientProperties.STYLE,
                "arc: 16; background: $Morsel.toolbarBackground; border: 1,1,1,1, $Component.borderColor, 1, 16"
        );
        JLabel rightHeader = new JLabel(rightTitle);
        rightHeader.setFont(new Font("Segoe UI", Font.BOLD, 15));
        rightCard.add(rightHeader, BorderLayout.NORTH);
        rightCard.add(rightContent, BorderLayout.CENTER);

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.gridy = 0;
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weighty = 1.0;

        gbc.gridx = 0;
        gbc.weightx = 0.66;
        gbc.insets = new Insets(0, 0, 0, 14);
        split.add(leftCard, gbc);

        gbc.gridx = 1;
        gbc.weightx = 0.34;
        gbc.insets = new Insets(0, 0, 0, 0);
        split.add(rightCard, gbc);
        return split;
    }

    /**
     * Creates a compact status/metric row for Stitch 8-col overview cards.
     */
    public static JPanel createStatusRow(String title, String subtitle, String badgeText, boolean positive) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setBorder(BorderFactory.createEmptyBorder(10, 12, 10, 12));
        row.putClientProperty(
                FlatClientProperties.STYLE,
                "arc: 12; background: $Morsel.toolbarBackground; border: 1,1,1,1, $Component.borderColor, 1, 12"
        );

        JPanel textCol = new JPanel();
        textCol.setOpaque(false);
        textCol.setLayout(new BoxLayout(textCol, BoxLayout.Y_AXIS));
        JLabel titleLbl = new JLabel(title);
        titleLbl.setFont(new Font("Segoe UI", Font.BOLD, 13));
        JLabel subLbl = new JLabel(subtitle);
        subLbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        subLbl.putClientProperty(FlatClientProperties.STYLE, "foreground: $Morsel.secondaryForeground");
        textCol.add(titleLbl);
        textCol.add(Box.createVerticalStrut(2));
        textCol.add(subLbl);

        JLabel pill = createStatusPill();
        styleStatusPill(pill, badgeText, positive);
        row.add(textCol, BorderLayout.CENTER);
        row.add(pill, BorderLayout.EAST);
        return row;
    }

    /**
     * Creates a compact feed item card for Stitch 4-col side feeds.
     */
    public static JPanel createFeedItem(String tag, String summary) {
        JPanel item = new JPanel();
        item.setLayout(new BoxLayout(item, BoxLayout.Y_AXIS));
        item.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        item.putClientProperty(
                FlatClientProperties.STYLE,
                "arc: 10; background: $Morsel.cardBackground; border: 1,1,1,1, $Component.borderColor, 1, 10"
        );
        JLabel tagLbl = new JLabel(tag);
        tagLbl.setFont(new Font("Segoe UI", Font.BOLD, 11));
        tagLbl.putClientProperty(FlatClientProperties.STYLE, "foreground: $Component.accentColor");
        JLabel sumLbl = new JLabel(summary);
        sumLbl.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        item.add(tagLbl);
        item.add(Box.createVerticalStrut(2));
        item.add(sumLbl);
        return item;
    }

    /**
     * Creates a styled KPI summary card with a title label and a prominent metric value label.
     */
    public static JPanel createKpiCard(String title, JLabel valueLabel) {
        JPanel card = createCardPanel(new BorderLayout(0, 8), 18);

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(new Font("Segoe UI", Font.PLAIN, 13));
        titleLabel.putClientProperty(FlatClientProperties.STYLE, "foreground: $Morsel.secondaryForeground");

        valueLabel.setFont(new Font("Segoe UI", Font.BOLD, 24));
        card.add(titleLabel, BorderLayout.NORTH);
        card.add(valueLabel, BorderLayout.CENTER);
        return card;
    }

    /**
     * Creates a JLabel rendered as a smooth anti-aliased semantic status pill.
     */
    public static JLabel createStatusPill() {
        return new StatusPillLabel();
    }

    /**
     * Styles a JLabel as a rounded semantic status pill (e.g., Rider Online/Offline).
     */
    public static void styleStatusPill(JLabel label, String text, boolean positive) {
        label.setText(text);
        label.setHorizontalAlignment(SwingConstants.CENTER);
        label.setFont(new Font("Segoe UI", Font.BOLD, 12));
        label.setBorder(BorderFactory.createEmptyBorder(6, 14, 6, 14));
        if (label instanceof StatusPillLabel pill) {
            pill.setPositive(positive);
        } else {
            String style = positive
                    ? "background: $Morsel.status.successBg; foreground: $Morsel.status.successFg"
                    : "background: $Morsel.status.dangerBg; foreground: $Morsel.status.dangerFg";
            label.setOpaque(true);
            label.putClientProperty(FlatClientProperties.STYLE, style);
        }
    }

    private static final class StatusPillLabel extends JLabel {
        private boolean positive;

        StatusPillLabel() {
            setOpaque(false);
        }

        void setPositive(boolean positive) {
            this.positive = positive;
            Color fg = UIManager.getColor(positive ? "Morsel.status.successFg" : "Morsel.status.dangerFg");
            if (fg != null) {
                setForeground(fg);
            }
            repaint();
        }

        @Override
        public void updateUI() {
            super.updateUI();
            Color fg = UIManager.getColor(positive ? "Morsel.status.successFg" : "Morsel.status.dangerFg");
            if (fg != null) {
                setForeground(fg);
            }
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            Color bg = UIManager.getColor(positive ? "Morsel.status.successBg" : "Morsel.status.dangerBg");
            if (bg == null) {
                bg = positive ? new Color(0xDC, 0xFC, 0xE7) : new Color(0xFE, 0xE2, 0xE2);
            }
            g2.setColor(bg);
            int arc = getHeight();
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), arc, arc);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Returns a JTable cell renderer that displays Order.Status values with color-coded badges.
     */
    public static DefaultTableCellRenderer createStatusBadgeRenderer() {
        return new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(
                    JTable table,
                    Object value,
                    boolean isSelected,
                    boolean hasFocus,
                    int row,
                    int column
            ) {
                JLabel label = (JLabel) super.getTableCellRendererComponent(
                        table, value, isSelected, hasFocus, row, column
                );
                label.setHorizontalAlignment(SwingConstants.CENTER);
                label.setFont(new Font("Segoe UI", Font.BOLD, 12));

                if (!isSelected && value != null) {
                    String status = value.toString();
                    Color[] palette = resolveStatusColors(status);
                    label.setBackground(palette[0]);
                    label.setForeground(palette[1]);
                }
                return label;
            }
        };
    }

    /**
     * Maps a status string to [background, foreground] from the active FlatLaf theme defaults.
     */
    public static Color[] resolveStatusColors(String status) {
        String keyPrefix = switch (status) {
            case "DELIVERED", "RECEIVED" -> "Morsel.status.success";
            case "DRIVER_ASSIGNMENT", "DELIVERY" -> "Morsel.status.info";
            case "CANCELLED" -> "Morsel.status.danger";
            default -> "Morsel.status.warning";
        };
        Color bg = UIManager.getColor(keyPrefix + "Bg");
        Color fg = UIManager.getColor(keyPrefix + "Fg");
        if (bg == null) {
            bg = UIManager.getColor("Table.background");
        }
        if (fg == null) {
            fg = UIManager.getColor("Table.foreground");
        }
        return new Color[]{bg, fg};
    }

    /**
     * Builds a UUID -> username lookup map from Server.getAllUsers().
     */
    public static Map<Long, String> buildUserDisplayMap(Map<String, UserEntry> users) {
        Map<Long, String> map = new HashMap<>();
        if (users == null) {
            return map;
        }
        for (UserEntry entry : users.values()) {
            if (entry != null && entry.username != null) {
                map.put(entry.uuid, entry.username);
            }
        }
        return map;
    }

    /**
     * Resolves a user ID to "username (#id)" or "#id" when unknown.
     */
    public static String formatUserReference(long userId, Map<Long, String> userNames) {
        if (userId < 0) {
            return "Unassigned";
        }
        if (userNames != null && userNames.containsKey(userId)) {
            return userNames.get(userId) + " (#" + userId + ")";
        }
        return "#" + userId;
    }

    /**
     * Displays a formatted order details modal showing metadata and itemized line items.
     */
    public static void showOrderDetailsDialog(
            Component parent,
            OrderEntry entry,
            Map<Long, String> userNames
    ) {
        if (entry == null) {
            return;
        }

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setPreferredSize(new Dimension(480, 360));

        JPanel summaryCard = createCardPanel(new GridLayout(0, 2, 10, 6), 14);
        addSummaryRow(summaryCard, "Order ID:", "#" + entry.orderId);
        addSummaryRow(summaryCard, "Status:", entry.status != null ? entry.status.name() : "UNKNOWN");
        addSummaryRow(summaryCard, "Customer:", formatUserReference(entry.customerId, userNames));
        addSummaryRow(summaryCard, "Merchant:", formatUserReference(entry.merchantId, userNames));
        addSummaryRow(summaryCard, "Rider:", formatUserReference(entry.riderId, userNames));

        if (entry.order != null && entry.order.createdAtEpochMs > 0) {
            String formattedDate = new SimpleDateFormat("yyyy-MM-dd HH:mm")
                    .format(new Date(entry.order.createdAtEpochMs));
            addSummaryRow(summaryCard, "Placed At:", formattedDate);
        }

        root.add(summaryCard, BorderLayout.NORTH);

        String[] cols = {"Item", "Unit Price", "Qty", "Subtotal"};
        Object[][] rows;
        double total = entry.order != null ? entry.order.totalPrice : 0.0;
        if (entry.order != null && entry.order.items != null) {
            rows = new Object[entry.order.items.size()][4];
            for (int i = 0; i < entry.order.items.size(); i++) {
                Order.LineItem item = entry.order.items.get(i);
                rows[i][0] = item.name;
                rows[i][1] = String.format("$%.2f", item.unitPrice);
                rows[i][2] = item.quantity;
                rows[i][3] = String.format("$%.2f", item.subtotal());
            }
        } else {
            rows = new Object[0][4];
        }

        JTable itemsTable = new JTable(rows, cols) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        itemsTable.setRowHeight(28);
        root.add(new JScrollPane(itemsTable), BorderLayout.CENTER);

        JLabel totalLabel = new JLabel(String.format("Order Total: $%.2f", total), SwingConstants.RIGHT);
        totalLabel.setFont(new Font("Segoe UI", Font.BOLD, 15));
        root.add(totalLabel, BorderLayout.SOUTH);

        JOptionPane.showMessageDialog(
                parent,
                root,
                "Order #" + entry.orderId + " Details",
                JOptionPane.PLAIN_MESSAGE
        );
    }

    private static void addSummaryRow(JPanel panel, String label, String value) {
        JLabel keyLabel = new JLabel(label);
        keyLabel.setFont(new Font("Segoe UI", Font.BOLD, 12));
        keyLabel.putClientProperty(FlatClientProperties.STYLE, "foreground: $Morsel.secondaryForeground");

        JLabel valLabel = new JLabel(value);
        valLabel.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        panel.add(keyLabel);
        panel.add(valLabel);
    }
}

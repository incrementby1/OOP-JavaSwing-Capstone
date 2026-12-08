package morsel.view;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.util.HashMap;
import java.util.Map;

/**
 * Fluent Swing UI Builder (Creational Builder Pattern) for forms, read-only tables,
 * action toolbars, and dashboard tab sections.
 */
public final class UiBuilder {

    private UiBuilder() {
    }

    public static FormBuilder form() {
        return new FormBuilder();
    }

    public static TableBuilder table(String... columns) {
        return new TableBuilder(columns);
    }

    public static JPanel actionBar(int alignment, JComponent... components) {
        JPanel panel = new JPanel(new FlowLayout(alignment, 8, 4));
        panel.setOpaque(false);
        for (JComponent component : components) {
            panel.add(component);
        }
        return panel;
    }

    public static JPanel tabSection(String title, JComponent northExtra, JComponent center, JComponent south) {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 0, 0, 0));

        JLabel titleLabel = new JLabel(title);
        titleLabel.setFont(new Font("Segoe UI", Font.BOLD, 16));

        if (northExtra != null) {
            JPanel north = new JPanel(new BorderLayout(0, 8));
            north.setOpaque(false);
            north.add(titleLabel, BorderLayout.NORTH);
            north.add(northExtra, BorderLayout.CENTER);
            panel.add(north, BorderLayout.NORTH);
        } else {
            panel.add(titleLabel, BorderLayout.NORTH);
        }

        if (center != null) {
            panel.add(center, BorderLayout.CENTER);
        }
        if (south != null) {
            panel.add(south, BorderLayout.SOUTH);
        }
        return panel;
    }

    /**
     * Fluent GridBagLayout form builder.
     */
    public static final class FormBuilder {
        private final JPanel panel = new JPanel(new GridBagLayout());
        private final GridBagConstraints gbc = new GridBagConstraints();
        private int row = 0;

        private FormBuilder() {
            panel.setOpaque(false);
            gbc.insets = new Insets(8, 10, 8, 10);
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.anchor = GridBagConstraints.WEST;
        }

        public FormBuilder padding(int top, int left, int bottom, int right) {
            panel.setBorder(BorderFactory.createEmptyBorder(top, left, bottom, right));
            return this;
        }

        public FormBuilder title(String text, int fontSize) {
            JLabel label = new JLabel(text);
            label.setFont(new Font("Segoe UI", Font.BOLD, fontSize));
            return fullRow(label);
        }

        public FormBuilder row(String labelText, JComponent field) {
            gbc.gridx = 0;
            gbc.gridy = row;
            gbc.gridwidth = 1;
            gbc.weightx = 0.0;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.anchor = GridBagConstraints.WEST;
            panel.add(new JLabel(labelText), gbc);

            gbc.gridx = 1;
            gbc.weightx = 1.0;
            panel.add(field, gbc);
            row++;
            return this;
        }

        public FormBuilder fullRow(JComponent component) {
            gbc.gridx = 0;
            gbc.gridy = row++;
            gbc.gridwidth = 2;
            gbc.weightx = 1.0;
            gbc.fill = GridBagConstraints.HORIZONTAL;
            gbc.anchor = GridBagConstraints.WEST;
            panel.add(component, gbc);
            return this;
        }

        public FormBuilder centerRow(JComponent component) {
            gbc.gridx = 0;
            gbc.gridy = row++;
            gbc.gridwidth = 2;
            gbc.weightx = 0.0;
            gbc.fill = GridBagConstraints.NONE;
            gbc.anchor = GridBagConstraints.CENTER;
            panel.add(component, gbc);
            return this;
        }

        public JPanel build() {
            return panel;
        }
    }

    /**
     * Immutable bundle returned by TableBuilder.
     */
    public record TableBundle(
            JTable table,
            DefaultTableModel model,
            TableRowSorter<DefaultTableModel> sorter,
            JScrollPane scrollPane
    ) {}

    /**
     * Fluent read-only JTable builder with optional sorting, column types, widths, and status badge renderer.
     */
    public static final class TableBuilder {
        private final String[] columns;
        private final Map<Integer, Class<?>> columnClasses = new HashMap<>();
        private final Map<Integer, int[]> columnWidths = new HashMap<>();
        private int rowHeight = 32;
        private int statusColumn = -1;
        private boolean sortable = false;

        private TableBuilder(String... columns) {
            this.columns = columns;
        }

        public TableBuilder columnClass(int col, Class<?> type) {
            columnClasses.put(col, type);
            return this;
        }

        public TableBuilder columnWidth(int col, int preferred, int max) {
            columnWidths.put(col, new int[]{preferred, max});
            return this;
        }

        public TableBuilder rowHeight(int height) {
            this.rowHeight = height;
            return this;
        }

        public TableBuilder statusColumn(int col) {
            this.statusColumn = col;
            return this;
        }

        public TableBuilder sortable() {
            this.sortable = true;
            return this;
        }

        public TableBundle build() {
            DefaultTableModel model = new DefaultTableModel(columns, 0) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }

                @Override
                public Class<?> getColumnClass(int column) {
                    return columnClasses.getOrDefault(column, Object.class);
                }
            };

            JTable table = new JTable(model);
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.setRowHeight(rowHeight);
            table.setFillsViewportHeight(true);

            for (Map.Entry<Integer, int[]> entry : columnWidths.entrySet()) {
                var col = table.getColumnModel().getColumn(entry.getKey());
                col.setPreferredWidth(entry.getValue()[0]);
                col.setMaxWidth(entry.getValue()[1]);
            }

            if (statusColumn >= 0) {
                table.getColumnModel().getColumn(statusColumn)
                        .setCellRenderer(UiComponents.createStatusBadgeRenderer());
            }

            TableRowSorter<DefaultTableModel> sorter = null;
            if (sortable) {
                sorter = new TableRowSorter<>(model);
                table.setRowSorter(sorter);
            }

            return new TableBundle(table, model, sorter, new JScrollPane(table));
        }
    }
}

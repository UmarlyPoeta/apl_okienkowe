package com.patryk;

import java.text.NumberFormat;
import java.util.Locale;
import java.util.function.Predicate;

import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;

public final class TableSupport {

    private static final Locale PL = Locale.forLanguageTag("pl-PL");

    private TableSupport() {
    }

    public static JTable createTable(GenericTableModel<?> model) {
        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setReorderingAllowed(false);
        table.setRowHeight(24);
        return table;
    }

    public static <T> T selected(JTable table, GenericTableModel<T> model) {
        int viewRow = table.getSelectedRow();
        if (viewRow == -1) {
            return null;
        }
        return model.rowAt(table.convertRowIndexToModel(viewRow));
    }

    public static <T> boolean select(JTable table, GenericTableModel<T> model, Predicate<T> predicate) {
        for (int modelRow = 0; modelRow < model.getRowCount(); modelRow++) {
            if (predicate.test(model.rowAt(modelRow))) {
                int viewRow = table.convertRowIndexToView(modelRow);
                if (viewRow != -1) {
                    table.setRowSelectionInterval(viewRow, viewRow);
                    table.scrollRectToVisible(table.getCellRect(viewRow, 0, true));
                    return true;
                }
            }
        }
        return false;
    }

    public static void useMoneyRenderer(JTable table, int column) {
        NumberFormat format = NumberFormat.getCurrencyInstance(PL);
        table.getColumnModel().getColumn(column).setCellRenderer(numberRenderer(format, ""));
    }

    public static void usePercentRenderer(JTable table, int column) {
        NumberFormat format = NumberFormat.getNumberInstance(PL);
        format.setMaximumFractionDigits(0);
        table.getColumnModel().getColumn(column).setCellRenderer(numberRenderer(format, " %"));
    }

    public static void useDecimalRenderer(JTable table, int column) {
        NumberFormat format = NumberFormat.getNumberInstance(PL);
        format.setMinimumFractionDigits(2);
        format.setMaximumFractionDigits(2);
        table.getColumnModel().getColumn(column).setCellRenderer(numberRenderer(format, ""));
    }

    public static String money(double value) {
        return NumberFormat.getCurrencyInstance(PL).format(value);
    }

    private static DefaultTableCellRenderer numberRenderer(NumberFormat format, String suffix) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            @Override
            protected void setValue(Object value) {
                setText(value instanceof Number ? format.format(value) + suffix : value == null ? "" : value.toString());
            }
        };
        renderer.setHorizontalAlignment(SwingConstants.RIGHT);
        return renderer;
    }
}

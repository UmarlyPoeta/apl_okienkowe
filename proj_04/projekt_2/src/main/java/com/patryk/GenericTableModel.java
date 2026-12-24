package com.patryk;

import java.util.List;
import java.util.function.Function;

import javax.swing.table.AbstractTableModel;

public class GenericTableModel<T> extends AbstractTableModel {

    public record Column<T>(
            String name,
            Class<?> type,
            Function<T, ?> getter) {
    }

    private final List<Column<T>> columns;
    private List<T> rows = List.of();

    public GenericTableModel(List<Column<T>> columns) {
        this.columns = List.copyOf(columns);
    }

    public void setRows(List<T> newRows) {
        this.rows = List.copyOf(newRows);
        fireTableDataChanged();
    }

    public T rowAt(int row) {
        return rows.get(row);
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return columns.size();
    }

    @Override
    public String getColumnName(int column) {
        return columns.get(column).name();
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return columns.get(column).type();
    }

    @Override
    public Object getValueAt(int row, int column) {
        T object = rows.get(row);
        return columns.get(column).getter().apply(object);
    }

}

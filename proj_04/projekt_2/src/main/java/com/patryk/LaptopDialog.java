package com.patryk;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.text.ParseException;
import java.time.Year;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingUtilities;

public class LaptopDialog extends JDialog {

    @FunctionalInterface
    public interface Submit {
        void accept(StoreFacade.LaptopForm form) throws StoreFacade.StoreException;
    }

    private final JTextField modelField = new JTextField(20);
    private final JTextField brandField = new JTextField(20);
    private final JComboBox<LaptopCondition> conditionBox = new JComboBox<>(LaptopCondition.values());
    private final JSpinner yearSpinner;
    private final JSpinner priceSpinner = new JSpinner(new SpinnerNumberModel(1000.0, 0.0, 1_000_000.0, 50.0));
    private final JSpinner ramSpinner = new JSpinner(new SpinnerNumberModel(8, 1, 512, 1));
    private final JSpinner batterySpinner = new JSpinner(new SpinnerNumberModel(100, 0, 100, 1));
    private final Submit submit;
    private boolean saved;

    private LaptopDialog(Component parent, String title, StoreFacade.LaptopRow initial, Submit submit) {
        super(windowOf(parent), title, ModalityType.APPLICATION_MODAL);
        this.submit = submit;

        int currentYear = Year.now().getValue();
        yearSpinner = new JSpinner(new SpinnerNumberModel(currentYear, StoreFacade.MIN_YEAR, currentYear, 1));
        yearSpinner.setEditor(new JSpinner.NumberEditor(yearSpinner, "#"));
        priceSpinner.setEditor(new JSpinner.NumberEditor(priceSpinner, "0.00"));

        if (initial != null) {
            modelField.setText(initial.model());
            brandField.setText(initial.brand());
            conditionBox.setSelectedItem(initial.condition());
            yearSpinner.setValue(initial.year());
            priceSpinner.setValue(initial.price());
            ramSpinner.setValue(initial.ramGb());
            batterySpinner.setValue(initial.batteryHealth());

            modelField.setEditable(false);
            brandField.setEditable(false);
            ramSpinner.setEnabled(false);
            batterySpinner.setEnabled(false);
        }

        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(12, 12, 4, 12));
        addRow(form, 0, "Model:", modelField);
        addRow(form, 1, "Marka:", brandField);
        addRow(form, 2, "Stan:", conditionBox);
        addRow(form, 3, "Rok produkcji:", yearSpinner);
        addRow(form, 4, "Cena [zł]:", priceSpinner);
        addRow(form, 5, "RAM [GB]:", ramSpinner);
        addRow(form, 6, "Bateria [%]:", batterySpinner);

        JButton saveButton = new JButton("Zapisz");
        JButton cancelButton = new JButton("Anuluj");
        saveButton.addActionListener(e -> onSave());
        cancelButton.addActionListener(e -> dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(saveButton);
        buttons.add(cancelButton);

        getRootPane().setDefaultButton(saveButton);
        getRootPane().registerKeyboardAction(
                e -> dispose(),
                KeyStroke.getKeyStroke("ESCAPE"),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        setLayout(new BorderLayout());
        add(form, BorderLayout.CENTER);
        add(buttons, BorderLayout.SOUTH);
        pack();
        setResizable(false);
        setLocationRelativeTo(parent);
    }

    public static boolean show(Component parent, String title, StoreFacade.LaptopRow initial, Submit submit) {
        LaptopDialog dialog = new LaptopDialog(parent, title, initial, submit);
        dialog.setVisible(true);
        return dialog.saved;
    }

    private void onSave() {
        try {
            commitSpinners();
            submit.accept(new StoreFacade.LaptopForm(
                    modelField.getText(),
                    brandField.getText(),
                    (LaptopCondition) conditionBox.getSelectedItem(),
                    ((Number) yearSpinner.getValue()).intValue(),
                    ((Number) priceSpinner.getValue()).doubleValue(),
                    ((Number) ramSpinner.getValue()).intValue(),
                    ((Number) batterySpinner.getValue()).intValue()));
            saved = true;
            dispose();
        } catch (ParseException e) {
            JOptionPane.showMessageDialog(this, "Niepoprawna wartość liczbowa.", "Błąd", JOptionPane.ERROR_MESSAGE);
        } catch (StoreFacade.StoreException e) {
            JOptionPane.showMessageDialog(this, e.getMessage(), "Błąd", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void commitSpinners() throws ParseException {
        for (JSpinner spinner : new JSpinner[]{yearSpinner, priceSpinner, ramSpinner, batterySpinner}) {
            spinner.commitEdit();
        }
    }

    private static void addRow(JPanel panel, int row, String label, Component field) {
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 4, 4, 4);
        c.gridy = row;
        c.gridx = 0;
        c.anchor = GridBagConstraints.LINE_END;
        panel.add(new JLabel(label), c);

        c.gridx = 1;
        c.anchor = GridBagConstraints.LINE_START;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        panel.add(field, c);
    }

    private static Window windowOf(Component component) {
        return component == null ? null : SwingUtilities.getWindowAncestor(component);
    }
}

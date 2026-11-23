package com.patryk;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.text.ParseException;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public class AdminPanel extends JPanel {

    private static final String ALL_CONDITIONS = "Wszystkie stany";

    private final StoreFacade facade;

    private final GenericTableModel<StoreFacade.BranchRow> branchModel;
    private final GenericTableModel<StoreFacade.LaptopRow> laptopModel;
    private final JTable branchTable;
    private final JTable laptopTable;

    private final JTextField searchField = new JTextField(18);
    private final JComboBox<Object> conditionFilter = new JComboBox<>();

    private final JButton removeBranchButton = new JButton("Usuń oddział");
    private final JButton addLaptopButton = new JButton("Dodaj laptop");
    private final JButton editLaptopButton = new JButton("Edytuj");
    private final JButton transferLaptopButton = new JButton("Przenieś");
    private final JButton removeLaptopButton = new JButton("Usuń laptop");

    private final JLabel laptopsTitle = new JLabel();
    private final JLabel summaryLabel = new JLabel();
    private final JLabel statusLabel = new JLabel(" ");

    public AdminPanel(StoreFacade facade, Runnable onLogout) {
        this.facade = facade;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        branchModel = new GenericTableModel<>(List.of(
                new GenericTableModel.Column<>("Miasto", String.class, StoreFacade.BranchRow::name),
                new GenericTableModel.Column<>("Laptopy", Integer.class, StoreFacade.BranchRow::currentLoad),
                new GenericTableModel.Column<>("Pojemność", Integer.class, StoreFacade.BranchRow::capacity),
                new GenericTableModel.Column<>("Zapełnienie", Double.class, StoreFacade.BranchRow::fillPercent),
                new GenericTableModel.Column<>("Wartość", Double.class, StoreFacade.BranchRow::totalValue)
        ));
        branchTable = TableSupport.createTable(branchModel);
        TableSupport.usePercentRenderer(branchTable, 3);
        TableSupport.useMoneyRenderer(branchTable, 4);

        laptopModel = new GenericTableModel<>(List.of(
                new GenericTableModel.Column<>("ID", Integer.class, StoreFacade.LaptopRow::id),
                new GenericTableModel.Column<>("Oddział", String.class, StoreFacade.LaptopRow::branch),
                new GenericTableModel.Column<>("Model", String.class, StoreFacade.LaptopRow::model),
                new GenericTableModel.Column<>("Marka", String.class, StoreFacade.LaptopRow::brand),
                new GenericTableModel.Column<>("Stan", LaptopCondition.class, StoreFacade.LaptopRow::condition),
                new GenericTableModel.Column<>("Rok", Integer.class, StoreFacade.LaptopRow::year),
                new GenericTableModel.Column<>("RAM [GB]", Integer.class, StoreFacade.LaptopRow::ramGb),
                new GenericTableModel.Column<>("Bateria [%]", Integer.class, StoreFacade.LaptopRow::batteryHealth),
                new GenericTableModel.Column<>("Cena", Double.class, StoreFacade.LaptopRow::price)
        ));
        laptopTable = TableSupport.createTable(laptopModel);
        TableSupport.useMoneyRenderer(laptopTable, 8);
        laptopTable.getColumnModel().getColumn(0).setMaxWidth(60);

        add(createHeader(onLogout), BorderLayout.NORTH);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, createBranchSection(), createLaptopSection());
        split.setResizeWeight(0.4);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        branchTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                reloadLaptops();
            }
        });
        laptopTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
            }
        });
        laptopTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && laptopTable.getSelectedRow() != -1) {
                    editLaptop();
                }
            }
        });

        refresh();
    }

    public void refresh() {
        StoreFacade.BranchRow branch = selectedBranch();
        StoreFacade.LaptopRow laptop = selectedLaptop();

        branchModel.setRows(facade.getBranches());
        if (branch != null) {
            TableSupport.select(branchTable, branchModel, b -> b.name().equals(branch.name()));
        }
        reloadLaptops();
        if (laptop != null) {
            TableSupport.select(laptopTable, laptopModel, l -> l.id() == laptop.id());
        }

        summaryLabel.setText("Oddziały: " + branchModel.getRowCount()
                + "   Laptopy: " + facade.getLaptopCount()
                + "   Wartość magazynu: " + TableSupport.money(facade.getTotalValue()));
        updateButtons();
    }

    private JPanel createHeader(Runnable onLogout) {
        JLabel title = new JLabel("Panel administratora");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));

        JButton logoutButton = new JButton("Wyloguj");
        logoutButton.addActionListener(e -> {
            branchTable.clearSelection();
            searchField.setText("");
            conditionFilter.setSelectedIndex(0);
            statusLabel.setText(" ");
            onLogout.run();
        });

        JPanel left = new JPanel(new GridLayout(2, 1));
        left.add(title);
        left.add(summaryLabel);

        JPanel header = new JPanel(new BorderLayout());
        header.add(left, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.add(logoutButton);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private JPanel createBranchSection() {
        JButton addBranchButton = new JButton("Dodaj oddział");
        JButton showAllButton = new JButton("Pokaż wszystkie laptopy");
        addBranchButton.addActionListener(e -> addBranch());
        removeBranchButton.addActionListener(e -> removeBranch());
        showAllButton.addActionListener(e -> branchTable.clearSelection());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.add(addBranchButton);
        buttons.add(removeBranchButton);
        buttons.add(showAllButton);

        JLabel title = new JLabel("Oddziały");
        title.setFont(title.getFont().deriveFont(Font.BOLD));

        JPanel section = new JPanel(new BorderLayout(5, 5));
        section.add(title, BorderLayout.NORTH);
        section.add(new JScrollPane(branchTable), BorderLayout.CENTER);
        section.add(buttons, BorderLayout.SOUTH);
        return section;
    }

    private JPanel createLaptopSection() {
        conditionFilter.addItem(ALL_CONDITIONS);
        for (LaptopCondition condition : LaptopCondition.values()) {
            conditionFilter.addItem(condition);
        }
        conditionFilter.addActionListener(e -> reloadLaptops());
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                reloadLaptops();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                reloadLaptops();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                reloadLaptops();
            }
        });

        laptopsTitle.setFont(laptopsTitle.getFont().deriveFont(Font.BOLD));

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        filters.add(new JLabel("Szukaj (model/marka):"));
        filters.add(searchField);
        filters.add(new JLabel("Stan:"));
        filters.add(conditionFilter);

        JPanel top = new JPanel(new BorderLayout());
        top.add(laptopsTitle, BorderLayout.WEST);
        top.add(filters, BorderLayout.EAST);

        addLaptopButton.addActionListener(e -> addLaptop());
        editLaptopButton.addActionListener(e -> editLaptop());
        transferLaptopButton.addActionListener(e -> transferLaptop());
        removeLaptopButton.addActionListener(e -> removeLaptop());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.add(addLaptopButton);
        buttons.add(editLaptopButton);
        buttons.add(transferLaptopButton);
        buttons.add(removeLaptopButton);

        JPanel section = new JPanel(new BorderLayout(5, 5));
        section.add(top, BorderLayout.NORTH);
        section.add(new JScrollPane(laptopTable), BorderLayout.CENTER);
        section.add(buttons, BorderLayout.SOUTH);
        return section;
    }

    private void reloadLaptops() {
        StoreFacade.BranchRow branch = selectedBranch();
        Object condition = conditionFilter.getSelectedItem();

        laptopModel.setRows(facade.getLaptops(
                branch == null ? null : branch.name(),
                searchField.getText(),
                condition instanceof LaptopCondition c ? c : null));

        laptopsTitle.setText(branch == null
                ? "Laptopy — wszystkie oddziały (" + laptopModel.getRowCount() + ")"
                : "Laptopy — " + branch.name() + " (" + branch.currentLoad() + "/" + branch.capacity() + ")");
        updateButtons();
    }

    private void updateButtons() {
        boolean branchSelected = branchTable.getSelectedRow() != -1;
        boolean laptopSelected = laptopTable.getSelectedRow() != -1;

        removeBranchButton.setEnabled(branchSelected);
        addLaptopButton.setEnabled(branchSelected);
        editLaptopButton.setEnabled(laptopSelected);
        transferLaptopButton.setEnabled(laptopSelected && branchModel.getRowCount() > 1);
        removeLaptopButton.setEnabled(laptopSelected);
    }

    private void addBranch() {
        JTextField nameField = new JTextField(15);
        JSpinner capacitySpinner = new JSpinner(new SpinnerNumberModel(10, 1, 10_000, 1));

        JPanel form = new JPanel(new GridLayout(2, 2, 6, 6));
        form.add(new JLabel("Miasto:"));
        form.add(nameField);
        form.add(new JLabel("Pojemność:"));
        form.add(capacitySpinner);

        while (true) {
            int choice = JOptionPane.showConfirmDialog(this, form, "Nowy oddział",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (choice != JOptionPane.OK_OPTION) {
                return;
            }
            try {
                capacitySpinner.commitEdit();
                String name = nameField.getText().trim();
                facade.addBranch(name, ((Number) capacitySpinner.getValue()).intValue());
                refresh();
                TableSupport.select(branchTable, branchModel, b -> b.name().equals(name));
                status("Dodano oddział " + name + ".");
                return;
            } catch (ParseException ex) {
                error("Niepoprawna pojemność.");
            } catch (StoreFacade.StoreException ex) {
                error(ex.getMessage());
            }
        }
    }

    private void removeBranch() {
        StoreFacade.BranchRow branch = selectedBranch();
        if (branch == null || !confirm("Usunąć oddział " + branch.name() + "?")) {
            return;
        }
        try {
            facade.removeBranch(branch.name());
            branchTable.clearSelection();
            refresh();
            status("Usunięto oddział " + branch.name() + ".");
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
        }
    }

    private void addLaptop() {
        StoreFacade.BranchRow branch = selectedBranch();
        if (branch == null) {
            return;
        }
        boolean saved = LaptopDialog.show(this, "Nowy laptop — " + branch.name(), null,
                form -> facade.addLaptop(branch.name(), form));
        if (saved) {
            refresh();
            status("Dodano laptop do oddziału " + branch.name() + ".");
        }
    }

    private void editLaptop() {
        StoreFacade.LaptopRow laptop = selectedLaptop();
        if (laptop == null) {
            return;
        }
        boolean saved = LaptopDialog.show(this, "Edycja — " + laptop.brand() + " " + laptop.model(), laptop,
                form -> facade.updateLaptop(laptop.id(), form.condition(), form.year(), form.price()));
        if (saved) {
            refresh();
            status("Zapisano zmiany laptopa " + laptop.model() + ".");
        }
    }

    private void transferLaptop() {
        StoreFacade.LaptopRow laptop = selectedLaptop();
        if (laptop == null) {
            return;
        }
        Object[] targets = facade.getBranchNames().stream()
                .filter(name -> !name.equals(laptop.branch()))
                .toArray();
        if (targets.length == 0) {
            error("Brak innych oddziałów.");
            return;
        }
        Object target = JOptionPane.showInputDialog(this,
                "Przenieś " + laptop.model() + " z oddziału " + laptop.branch() + " do:",
                "Przeniesienie laptopa", JOptionPane.QUESTION_MESSAGE, null, targets, targets[0]);
        if (target == null) {
            return;
        }
        try {
            facade.transferLaptop(laptop.id(), target.toString());
            refresh();
            status("Przeniesiono " + laptop.model() + " do oddziału " + target + ".");
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
        }
    }

    private void removeLaptop() {
        StoreFacade.LaptopRow laptop = selectedLaptop();
        if (laptop == null || !confirm("Usunąć laptop " + laptop.brand() + " " + laptop.model() + "?")) {
            return;
        }
        try {
            facade.removeLaptop(laptop.id());
            refresh();
            status("Usunięto laptop " + laptop.model() + ".");
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
        }
    }

    private StoreFacade.BranchRow selectedBranch() {
        return TableSupport.selected(branchTable, branchModel);
    }

    private StoreFacade.LaptopRow selectedLaptop() {
        return TableSupport.selected(laptopTable, laptopModel);
    }

    private boolean confirm(String message) {
        return JOptionPane.showConfirmDialog(this, message, "Potwierdzenie",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(this, message, "Błąd", JOptionPane.ERROR_MESSAGE);
    }

    private void status(String message) {
        statusLabel.setText(message);
    }
}

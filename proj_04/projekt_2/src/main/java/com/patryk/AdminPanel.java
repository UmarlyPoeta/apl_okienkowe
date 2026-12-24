package com.patryk;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.text.ParseException;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.patryk.dao.LaptopDao;

public class AdminPanel extends JPanel {

    private static final String ALL_CONDITIONS = "Wszystkie stany";

    private final StoreFacade facade;

    private final GenericTableModel<StoreFacade.BranchRow> branchModel;
    private final GenericTableModel<StoreFacade.LaptopRow> laptopModel;
    private final JTable branchTable;
    private final JTable laptopTable;
    private final GenericTableModel<LaptopDao.BrandStat> brandModel;
    private final JTable brandTable;
    private final Map<LaptopCondition, JProgressBar> conditionBars = new EnumMap<>(LaptopCondition.class);

    private final JTextField searchField = new JTextField(18);
    private final JComboBox<Object> conditionFilter = new JComboBox<>();

    private final JButton removeBranchButton = new JButton("Usuń oddział");
    private final JButton ratingsButton = new JButton("Oceny");
    private final JButton exportCsvButton = new JButton("Eksport CSV");
    private final JButton addLaptopButton = new JButton("Dodaj laptop");
    private final JButton editLaptopButton = new JButton("Edytuj");
    private final JButton transferLaptopButton = new JButton("Przenieś");
    private final JButton removeLaptopButton = new JButton("Usuń laptop");

    private final JLabel laptopsTitle = new JLabel();
    private final JLabel statsTitle = new JLabel();
    private final JLabel summaryLabel = new JLabel();
    private final JLabel statusLabel = new JLabel(" ");

    public AdminPanel(StoreFacade facade, Runnable onLogout) {
        this.facade = facade;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        branchModel = new GenericTableModel<>(List.of(
                new GenericTableModel.Column<>("Miasto", String.class, StoreFacade.BranchRow::name),
                new GenericTableModel.Column<>("Laptopy", Long.class, StoreFacade.BranchRow::currentLoad),
                new GenericTableModel.Column<>("Pojemność", Integer.class, StoreFacade.BranchRow::capacity),
                new GenericTableModel.Column<>("Zapełnienie", Double.class, StoreFacade.BranchRow::fillPercent),
                new GenericTableModel.Column<>("Wartość", Double.class, StoreFacade.BranchRow::totalValue),
                new GenericTableModel.Column<>("Liczba ocen", Long.class, StoreFacade.BranchRow::ratingCount),
                new GenericTableModel.Column<>("Średnia ocen", Double.class, StoreFacade.BranchRow::averageRating)
        ));
        branchTable = TableSupport.createTable(branchModel);
        TableSupport.usePercentRenderer(branchTable, 3);
        TableSupport.useMoneyRenderer(branchTable, 4);
        TableSupport.useDecimalRenderer(branchTable, 6);

        laptopModel = new GenericTableModel<>(List.of(
                new GenericTableModel.Column<>("ID", Long.class, StoreFacade.LaptopRow::id),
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

        brandModel = new GenericTableModel<>(List.of(
                new GenericTableModel.Column<>("Marka", String.class, LaptopDao.BrandStat::brand),
                new GenericTableModel.Column<>("Liczba", Long.class, LaptopDao.BrandStat::count),
                new GenericTableModel.Column<>("Średnia cena", Double.class, LaptopDao.BrandStat::averagePrice)
        ));
        brandTable = TableSupport.createTable(brandModel);
        TableSupport.useMoneyRenderer(brandTable, 2);

        add(createHeader(onLogout), BorderLayout.NORTH);

        JSplitPane upper = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, createBranchSection(), createStatsSection());
        upper.setResizeWeight(0.7);
        upper.setBorder(null);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, upper, createLaptopSection());
        split.setResizeWeight(0.4);
        split.setBorder(null);
        add(split, BorderLayout.CENTER);
        add(statusLabel, BorderLayout.SOUTH);

        branchTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                reloadLaptops();
                reloadStats();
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

        List<StoreFacade.BranchRow> branches;
        try {
            branches = facade.getBranches();
        } catch (StoreFacade.StoreException ex) {
            status(ex.getMessage());
            return;
        }
        branchModel.setRows(branches);
        if (branch != null) {
            TableSupport.select(branchTable, branchModel, b -> b.name().equals(branch.name()));
        }
        reloadLaptops();
        reloadStats();
        if (laptop != null) {
            TableSupport.select(laptopTable, laptopModel, l -> l.id() == laptop.id());
        }

        summaryLabel.setText("Oddziały: " + branchModel.getRowCount()
                + "   Laptopy: " + branches.stream().mapToLong(StoreFacade.BranchRow::currentLoad).sum()
                + "   Wartość magazynu: " + TableSupport.money(
                        branches.stream().mapToDouble(StoreFacade.BranchRow::totalValue).sum()));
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
        JButton saveStateButton = new JButton("Zapisz stan do pliku");
        JButton loadStateButton = new JButton("Wczytaj stan z pliku");
        saveStateButton.addActionListener(e -> saveState());
        loadStateButton.addActionListener(e -> loadState());

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        right.add(saveStateButton);
        right.add(loadStateButton);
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
        JButton importCsvButton = new JButton("Import CSV");
        ratingsButton.addActionListener(e -> showRatings());
        exportCsvButton.addActionListener(e -> exportCsv());
        importCsvButton.addActionListener(e -> importCsv());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        buttons.add(addBranchButton);
        buttons.add(removeBranchButton);
        buttons.add(showAllButton);
        buttons.add(ratingsButton);
        buttons.add(exportCsvButton);
        buttons.add(importCsvButton);

        JLabel title = new JLabel("Oddziały");
        title.setFont(title.getFont().deriveFont(Font.BOLD));

        JPanel section = new JPanel(new BorderLayout(5, 5));
        section.add(title, BorderLayout.NORTH);
        section.add(new JScrollPane(branchTable), BorderLayout.CENTER);
        section.add(buttons, BorderLayout.SOUTH);
        return section;
    }

    /** Statystyki z Criteria API: tabela marek i paski stanów, odświeżane po wybraniu oddziału. */
    private JPanel createStatsSection() {
        statsTitle.setFont(statsTitle.getFont().deriveFont(Font.BOLD));

        JPanel bars = new JPanel(new GridLayout(0, 2, 6, 4));
        for (LaptopCondition condition : LaptopCondition.values()) {
            JProgressBar bar = new JProgressBar();
            bar.setStringPainted(true);
            conditionBars.put(condition, bar);
            bars.add(new JLabel(condition.toString()));
            bars.add(bar);
        }

        JPanel section = new JPanel(new BorderLayout(5, 5));
        section.add(statsTitle, BorderLayout.NORTH);
        section.add(new JScrollPane(brandTable), BorderLayout.CENTER);
        section.add(bars, BorderLayout.SOUTH);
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

        try {
            laptopModel.setRows(facade.getLaptops(
                    branch == null ? null : branch.name(),
                    searchField.getText(),
                    condition instanceof LaptopCondition c ? c : null));
        } catch (StoreFacade.StoreException ex) {
            status(ex.getMessage());
            return;
        }

        laptopsTitle.setText(branch == null
                ? "Laptopy — wszystkie oddziały (" + laptopModel.getRowCount() + ")"
                : "Laptopy — " + branch.name() + " (" + branch.currentLoad() + "/" + branch.capacity() + ")");
        updateButtons();
    }

    private void reloadStats() {
        StoreFacade.BranchRow branch = selectedBranch();
        StoreFacade.LaptopStats stats;
        try {
            stats = facade.getLaptopStats(branch == null ? null : branch.name());
        } catch (StoreFacade.StoreException ex) {
            status(ex.getMessage());
            return;
        }

        statsTitle.setText("Statystyki — " + (branch == null ? "wszystkie oddziały" : branch.name()));
        brandModel.setRows(stats.byBrand());

        long total = stats.byCondition().values().stream().mapToLong(Long::longValue).sum();
        stats.byCondition().forEach((condition, count) -> {
            JProgressBar bar = conditionBars.get(condition);
            bar.setMaximum((int) Math.max(total, 1));
            bar.setValue(count.intValue());
            bar.setString(count + " z " + total);
        });
    }

    private void updateButtons() {
        boolean branchSelected = branchTable.getSelectedRow() != -1;
        boolean laptopSelected = laptopTable.getSelectedRow() != -1;

        removeBranchButton.setEnabled(branchSelected);
        ratingsButton.setEnabled(branchSelected);
        exportCsvButton.setEnabled(branchSelected);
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

    private void showRatings() {
        StoreFacade.BranchRow branch = selectedBranch();
        if (branch == null) {
            return;
        }
        GenericTableModel<StoreFacade.RatingRow> model = new GenericTableModel<>(List.of(
                new GenericTableModel.Column<>("Data", LocalDate.class, StoreFacade.RatingRow::date),
                new GenericTableModel.Column<>("Ocena", Integer.class, StoreFacade.RatingRow::score),
                new GenericTableModel.Column<>("Komentarz", String.class, StoreFacade.RatingRow::comment)));
        try {
            model.setRows(facade.getRatings(branch.name()));
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
            return;
        }
        JTable table = TableSupport.createTable(model);
        table.getColumnModel().getColumn(2).setPreferredWidth(300);
        JOptionPane.showMessageDialog(this, new JScrollPane(table),
                "Oceny — " + branch.name(), JOptionPane.PLAIN_MESSAGE);
    }

    private void exportCsv() {
        StoreFacade.BranchRow branch = selectedBranch();
        if (branch == null) {
            return;
        }
        Path file = FileDialogs.chooseToSave(this, "Pliki CSV", "csv", branch.name());
        if (file == null) {
            return;
        }
        try {
            facade.exportCsv(branch.name(), file);
            status("Wyeksportowano oddział " + branch.name() + " do " + file + ".");
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
        }
    }

    private void importCsv() {
        Path file = FileDialogs.chooseToOpen(this, "Pliki CSV", "csv");
        if (file == null || !confirm("Jeżeli oddział z pliku już istnieje, import zastąpi jego laptopy. Kontynuować?")) {
            return;
        }
        try {
            String name = facade.importCsv(file);
            refresh();
            TableSupport.select(branchTable, branchModel, b -> b.name().equals(name));
            status("Zaimportowano oddział " + name + ".");
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
        }
    }

    private void saveState() {
        Path file = FileDialogs.chooseToSave(this, "Stan magazynu", "bin", "magazyn");
        if (file == null) {
            return;
        }
        try {
            facade.saveState(file);
            status("Zapisano stan do " + file + ".");
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
        }
    }

    private void loadState() {
        Path file = FileDialogs.chooseToOpen(this, "Stan magazynu", "bin");
        if (file == null || !confirm("Wszystkie oddziały, laptopy i oceny zostaną zastąpione danymi z pliku. Kontynuować?")) {
            return;
        }
        try {
            facade.loadState(file);
            refresh();
            status("Wczytano stan z " + file + ".");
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
        Object[] targets;
        try {
            targets = facade.getBranchNames().stream()
                    .filter(name -> !name.equals(laptop.branch()))
                    .toArray();
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
            return;
        }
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

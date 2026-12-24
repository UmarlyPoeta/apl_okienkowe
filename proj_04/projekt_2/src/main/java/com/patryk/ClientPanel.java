package com.patryk;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

public class ClientPanel extends JPanel {

    private static final String ALL_BRANCHES = "Wszystkie oddziały";

    private final StoreFacade facade;
    private final GenericTableModel<StoreFacade.LaptopRow> model;
    private final JTable table;

    private final JTextField searchField = new JTextField(18);
    private final JComboBox<String> branchFilter = new JComboBox<>();
    private final JButton buyButton = new JButton("Kup");
    private final JLabel detailsLabel = new JLabel(" ");
    private boolean updatingFilters;

    public ClientPanel(StoreFacade facade, Runnable onLogout) {
        this.facade = facade;
        setLayout(new BorderLayout(10, 10));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        model = new GenericTableModel<>(List.of(
                new GenericTableModel.Column<>("Oddział", String.class, StoreFacade.LaptopRow::branch),
                new GenericTableModel.Column<>("Model", String.class, StoreFacade.LaptopRow::model),
                new GenericTableModel.Column<>("Marka", String.class, StoreFacade.LaptopRow::brand),
                new GenericTableModel.Column<>("Rok", Integer.class, StoreFacade.LaptopRow::year),
                new GenericTableModel.Column<>("RAM [GB]", Integer.class, StoreFacade.LaptopRow::ramGb),
                new GenericTableModel.Column<>("Bateria [%]", Integer.class, StoreFacade.LaptopRow::batteryHealth),
                new GenericTableModel.Column<>("Cena", Double.class, StoreFacade.LaptopRow::price)
        ));
        table = TableSupport.createTable(model);
        TableSupport.useMoneyRenderer(table, 6);

        JLabel title = new JLabel("Panel klienta — dostępne laptopy");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 20f));

        JButton logoutButton = new JButton("Wyloguj");
        logoutButton.addActionListener(e -> {
            searchField.setText("");
            branchFilter.setSelectedIndex(0);
            table.clearSelection();
            onLogout.run();
        });

        JPanel header = new JPanel(new BorderLayout());
        header.add(title, BorderLayout.WEST);
        header.add(logoutButton, BorderLayout.EAST);

        JPanel filters = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        filters.add(new JLabel("Szukaj (model/marka):"));
        filters.add(searchField);
        filters.add(new JLabel("Oddział:"));
        filters.add(branchFilter);

        JPanel top = new JPanel(new BorderLayout(5, 5));
        top.add(header, BorderLayout.NORTH);
        top.add(filters, BorderLayout.SOUTH);

        buyButton.addActionListener(e -> buy());
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.add(detailsLabel, BorderLayout.CENTER);
        JButton rateButton = new JButton("Oceń oddział");
        rateButton.addActionListener(e -> rateBranch());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        buttons.add(rateButton);
        buttons.add(buyButton);
        bottom.add(buttons, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                reload();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                reload();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                reload();
            }
        });
        branchFilter.addActionListener(e -> {
            if (!updatingFilters) {
                reload();
            }
        });
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateDetails();
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() != -1) {
                    buy();
                }
            }
        });

        refresh();
    }

    public void refresh() {
        List<String> names;
        try {
            names = facade.getBranchNames();
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
            return;
        }
        Object previous = branchFilter.getSelectedItem();

        updatingFilters = true;
        branchFilter.removeAllItems();
        branchFilter.addItem(ALL_BRANCHES);
        for (String name : names) {
            branchFilter.addItem(name);
        }
        branchFilter.setSelectedItem(previous != null ? previous : ALL_BRANCHES);
        if (branchFilter.getSelectedIndex() == -1) {
            branchFilter.setSelectedIndex(0);
        }
        updatingFilters = false;

        reload();
    }

    private void reload() {
        Object branch = branchFilter.getSelectedItem();
        try {
            model.setRows(facade.getAvailableLaptops(
                    branch == null || ALL_BRANCHES.equals(branch) ? null : branch.toString(),
                    searchField.getText()));
            updateDetails();
        } catch (StoreFacade.StoreException ex) {
            detailsLabel.setText(ex.getMessage());
        }
    }

    private void updateDetails() {
        StoreFacade.LaptopRow laptop = TableSupport.selected(table, model);
        buyButton.setEnabled(laptop != null);
        detailsLabel.setText(laptop == null
                ? "Dostępnych laptopów: " + model.getRowCount() + ". Zaznacz laptop, aby go kupić."
                : laptop.brand() + " " + laptop.model() + " (" + laptop.year() + "), "
                        + laptop.ramGb() + " GB RAM, bateria " + laptop.batteryHealth() + "%, oddział "
                        + laptop.branch() + " — " + TableSupport.money(laptop.price()));
    }

    private void buy() {
        StoreFacade.LaptopRow laptop = TableSupport.selected(table, model);
        if (laptop == null) {
            return;
        }
        int choice = JOptionPane.showConfirmDialog(this,
                "Kupić " + laptop.brand() + " " + laptop.model() + " za " + TableSupport.money(laptop.price()) + "?",
                "Potwierdzenie zakupu", JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) {
            return;
        }
        try {
            facade.sellLaptop(laptop.id());
            refresh();
            JOptionPane.showMessageDialog(this, "Dziękujemy za zakup!", "Zakup", JOptionPane.INFORMATION_MESSAGE);
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
            refresh();
        }
    }

    private void rateBranch() {
        List<String> names;
        try {
            names = facade.getBranchNames();
        } catch (StoreFacade.StoreException ex) {
            error(ex.getMessage());
            return;
        }
        if (names.isEmpty()) {
            error("Nie ma żadnego oddziału do oceny.");
            return;
        }

        JComboBox<String> branchBox = new JComboBox<>(names.toArray(String[]::new));
        StoreFacade.LaptopRow laptop = TableSupport.selected(table, model);
        branchBox.setSelectedItem(laptop != null ? laptop.branch() : branchFilter.getSelectedItem());

        JSlider scoreSlider = new JSlider(Rating.MIN_SCORE, Rating.MAX_SCORE, Rating.MAX_SCORE);
        scoreSlider.setMajorTickSpacing(1);
        scoreSlider.setPaintTicks(true);
        scoreSlider.setPaintLabels(true);
        scoreSlider.setSnapToTicks(true);

        JTextArea commentArea = new JTextArea(4, 30);
        commentArea.setLineWrap(true);
        commentArea.setWrapStyleWord(true);

        JPanel fields = new JPanel(new GridLayout(2, 2, 6, 6));
        fields.add(new JLabel("Oddział:"));
        fields.add(branchBox);
        fields.add(new JLabel("Ocena:"));
        fields.add(scoreSlider);

        JPanel commentPanel = new JPanel(new BorderLayout(0, 4));
        commentPanel.add(new JLabel("Komentarz (opcjonalny):"), BorderLayout.NORTH);
        commentPanel.add(new JScrollPane(commentArea), BorderLayout.CENTER);

        JPanel form = new JPanel(new BorderLayout(6, 6));
        form.add(fields, BorderLayout.NORTH);
        form.add(commentPanel, BorderLayout.CENTER);

        while (JOptionPane.showConfirmDialog(this, form, "Oceń oddział",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE) == JOptionPane.OK_OPTION) {
            try {
                facade.addRating((String) branchBox.getSelectedItem(), scoreSlider.getValue(), commentArea.getText());
                detailsLabel.setText("Dziękujemy za ocenę oddziału " + branchBox.getSelectedItem() + ".");
                return;
            } catch (StoreFacade.StoreException ex) {
                error(ex.getMessage());
            }
        }
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(this, message, "Błąd", JOptionPane.ERROR_MESSAGE);
    }
}

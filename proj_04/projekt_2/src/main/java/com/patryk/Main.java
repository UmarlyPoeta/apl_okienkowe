package com.patryk;

import java.awt.CardLayout;
import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.hibernate.SessionFactory;

import com.patryk.dao.HibernateUtil;

public class Main {

    public static void main(String[] args) {

        SwingUtilities.invokeLater(() -> {

            StoreFacade facade;
            try {
                SessionFactory sessionFactory = HibernateUtil.createSessionFactory();
                Runtime.getRuntime().addShutdownHook(new Thread(sessionFactory::close));
                facade = new StoreFacade(sessionFactory);
                facade.loadSampleDataIfEmpty();
            } catch (RuntimeException | StoreFacade.StoreException e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(null,
                        "Nie można otworzyć bazy danych. Sprawdź, czy aplikacja nie jest już uruchomiona.\n"
                                + e.getMessage(),
                        "Błąd bazy danych", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
                return;
            }

            JFrame frame = new JFrame("Laptop Store Manager");

            frame.setSize(1250, 800);
            frame.setMinimumSize(new Dimension(1050, 650));
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setLocationRelativeTo(null);

            CardLayout cardLayout = new CardLayout();
            JPanel cards = new JPanel(cardLayout);

            Runnable showLogin = () -> cardLayout.show(cards, "login");

            AdminPanel adminPanel = new AdminPanel(facade, showLogin);
            ClientPanel clientPanel = new ClientPanel(facade, showLogin);

            LoginPanel loginPanel = new LoginPanel(role -> {
                if (role == AuthService.Role.ADMIN) {
                    adminPanel.refresh();
                    cardLayout.show(cards, "admin");
                } else {
                    clientPanel.refresh();
                    cardLayout.show(cards, "client");
                }
            });

            cards.add(loginPanel, "login");
            cards.add(adminPanel, "admin");
            cards.add(clientPanel, "client");

            frame.add(cards);

            cardLayout.show(cards, "login");
            frame.setVisible(true);
        });
    }
}

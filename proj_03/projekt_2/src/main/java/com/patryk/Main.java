package com.patryk;

import java.awt.CardLayout;
import java.awt.Dimension;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

public class Main {

    public static void main(String[] args) {

        SwingUtilities.invokeLater(() -> {

            JFrame frame = new JFrame("Laptop Store Manager");

            frame.setSize(1000, 650);
            frame.setMinimumSize(new Dimension(800, 500));
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            frame.setLocationRelativeTo(null);

            StoreFacade facade = new StoreFacade();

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

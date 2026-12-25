package com.patryk;

import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

public class LoginPanel extends JPanel {

    private final JTextField usernameField;
    private final JPasswordField passwordField;

    private final AuthService authService = new AuthService();

    public LoginPanel(Consumer<AuthService.Role> onLoginSuccess) {
        setLayout(new GridBagLayout());

        JPanel form = new JPanel(new GridLayout(3, 2, 10, 10));

        form.setBorder(
                BorderFactory.createTitledBorder("logowanie"));

        usernameField = new JTextField(15);
        passwordField = new JPasswordField(15);

        JButton loginButton = new JButton("Zaloguj");

        form.add(new JLabel("login:"));
        form.add(usernameField);
        form.add(new JLabel("hasło:"));
        form.add(passwordField);
        form.add(new JLabel(""));
        form.add(loginButton);

        add(form);

        loginButton.addActionListener(
                e -> {
                    try {
                        AuthService.Role role = authService.login(
                                usernameField.getText().trim(),
                                new String(passwordField.getPassword()));

                        usernameField.setText("");
                        onLoginSuccess.accept(role);
                    } catch (AuthService.InvalidCredentialsException ex) {
                        JOptionPane.showMessageDialog(
                                this,
                                ex.getMessage(),
                                "Błąd logowania",
                                JOptionPane.ERROR_MESSAGE);
                    } finally {
                        passwordField.setText("");
                    }
                });

        passwordField.addActionListener(
                e -> loginButton.doClick());

    }
}

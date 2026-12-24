package com.patryk;

import java.awt.Component;
import java.io.File;
import java.nio.file.Path;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;

/** Okna wyboru pliku. Metody zwracają null, gdy użytkownik zrezygnował. */
final class FileDialogs {

    private FileDialogs() {
    }

    static Path chooseToOpen(Component parent, String description, String extension) {
        JFileChooser chooser = chooser(description, extension);
        return chooser.showOpenDialog(parent) == JFileChooser.APPROVE_OPTION
                ? chooser.getSelectedFile().toPath()
                : null;
    }

    static Path chooseToSave(Component parent, String description, String extension, String defaultName) {
        JFileChooser chooser = chooser(description, extension);
        chooser.setSelectedFile(new File(defaultName + "." + extension));
        if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
            return null;
        }
        File file = chooser.getSelectedFile();
        if (!file.getName().contains(".")) {
            file = new File(file.getPath() + "." + extension);
        }
        if (file.exists() && JOptionPane.showConfirmDialog(parent,
                "Plik " + file.getName() + " już istnieje. Zastąpić go?", "Potwierdzenie",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE) != JOptionPane.YES_OPTION) {
            return null;
        }
        return file.toPath();
    }

    private static JFileChooser chooser(String description, String extension) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter(description + " (*." + extension + ")", extension));
        return chooser;
    }
}

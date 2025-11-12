package com.slime.burp.loggerminusminus;

import burp.api.montoya.MontoyaApi;

import javax.swing.*;
import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@SuppressWarnings({"serial", "this-escape"}) // Not designed for serialization; standard Swing constructor pattern
public class ConfigPanel extends JPanel {

    private final MontoyaApi api;
    private final JTextField csvFileField;
    private final JCheckBox inScopeOnlyCheckbox;
    private final JCheckBox enabledCheckbox;
    private final JLabel statusLabel;
    private final JLabel fileInfoLabel;
    private File csvFile;
    private final List<FileChangeListener> fileChangeListeners = new ArrayList<>();

    public interface FileChangeListener {
        void onFileChanged(File newFile);
    }

    public ConfigPanel(MontoyaApi api) {
        this.api = api;
        setLayout(new BorderLayout());

        JPanel mainPanel = new JPanel();
        mainPanel.setLayout(new BoxLayout(mainPanel, BoxLayout.Y_AXIS));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));

        // Title
        JLabel titleLabel = new JLabel("Logger-- Configuration");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 16));
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        mainPanel.add(titleLabel);
        mainPanel.add(Box.createRigidArea(new Dimension(0, 20)));

        // Enabled checkbox
        enabledCheckbox = new JCheckBox("Enable Logging", true);
        enabledCheckbox.setAlignmentX(Component.LEFT_ALIGNMENT);
        mainPanel.add(enabledCheckbox);
        mainPanel.add(Box.createRigidArea(new Dimension(0, 10)));

        // In-scope only checkbox
        inScopeOnlyCheckbox = new JCheckBox("Log In-Scope Items Only", false);
        inScopeOnlyCheckbox.setAlignmentX(Component.LEFT_ALIGNMENT);
        mainPanel.add(inScopeOnlyCheckbox);
        mainPanel.add(Box.createRigidArea(new Dimension(0, 20)));

        // CSV file selection
        JPanel filePanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        filePanel.setAlignmentX(Component.LEFT_ALIGNMENT);
        filePanel.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));

        JLabel fileLabel = new JLabel("CSV File:");
        csvFileField = new JTextField(40);
        csvFileField.setEditable(false);
        // Make it look like a display field, not a disabled input
        csvFileField.setBackground(Color.WHITE);
        csvFileField.setDisabledTextColor(Color.BLACK);

        JButton browseButton = new JButton("Browse...");
        browseButton.addActionListener(e -> selectCSVFile());

        JButton newFileButton = new JButton("New File");
        newFileButton.setToolTipText("Start logging to a new file (closes current)");
        newFileButton.addActionListener(e -> startNewFile());

        filePanel.add(fileLabel);
        filePanel.add(csvFileField);
        filePanel.add(browseButton);
        filePanel.add(newFileButton);

        mainPanel.add(filePanel);
        mainPanel.add(Box.createRigidArea(new Dimension(0, 5)));

        // File info label
        fileInfoLabel = new JLabel(" ");
        fileInfoLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        fileInfoLabel.setFont(new Font("Arial", Font.PLAIN, 11));
        fileInfoLabel.setForeground(Color.GRAY);
        mainPanel.add(fileInfoLabel);
        mainPanel.add(Box.createRigidArea(new Dimension(0, 15)));

        // Status label
        statusLabel = new JLabel("Status: Not configured");
        statusLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        statusLabel.setForeground(Color.RED);
        mainPanel.add(statusLabel);

        mainPanel.add(Box.createVerticalGlue());

        add(mainPanel, BorderLayout.NORTH);

        // Add Randall image at the bottom
        JPanel imagePanel = createImagePanel();
        if (imagePanel != null) {
            add(imagePanel, BorderLayout.SOUTH);
        }

        // Set default file
        setDefaultCSVFile();
    }

    private JPanel createImagePanel() {
        try {
            // Load image from JAR resources
            BufferedImage originalImage = ImageIO.read(Objects.requireNonNull(getClass().getResourceAsStream("/randall.jpg")));

            if (originalImage != null) {
                // Scale image to reasonable size (max 200px for either dimension)
                int maxDimension = 200;
                int originalWidth = originalImage.getWidth();
                int originalHeight = originalImage.getHeight();

                // Calculate scale factor to fit within maxDimension for both width and height
                double scale = Math.min(
                    (double) maxDimension / originalWidth,
                    (double) maxDimension / originalHeight
                );

                int newWidth = (int) (originalWidth * scale);
                int newHeight = (int) (originalHeight * scale);

                Image scaledImage = originalImage.getScaledInstance(newWidth, newHeight, Image.SCALE_SMOOTH);
                ImageIcon imageIcon = new ImageIcon(scaledImage);

                JPanel panel = new JPanel();
                panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
                panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

                // Add image
                JLabel imageLabel = new JLabel(imageIcon);
                imageLabel.setAlignmentX(Component.CENTER_ALIGNMENT);
                panel.add(imageLabel);

                return panel;
            }
        } catch (Exception e) {
            // If image fails to load, just skip it
            api.logging().logToError("Failed to load Randall image: " + e.getMessage());
        }
        return null;
    }

    private void setDefaultCSVFile() {
        String userHome = System.getProperty("user.home");
        File defaultFile = new File(userHome, "LoggerMinusMinus.csv");
        csvFile = defaultFile;
        csvFileField.setText(defaultFile.getAbsolutePath());
        updateStatus();
        updateFileInfo();
    }

    private void selectCSVFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Select CSV Output File (will append if exists)");
        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);

        // Set current file as default
        if (csvFile != null) {
            fileChooser.setSelectedFile(csvFile);
        }

        int result = fileChooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File oldFile = csvFile;
            csvFile = fileChooser.getSelectedFile();

            // Add .csv extension if not present
            if (!csvFile.getName().toLowerCase().endsWith(".csv")) {
                csvFile = new File(csvFile.getAbsolutePath() + ".csv");
            }

            csvFileField.setText(csvFile.getAbsolutePath());
            updateStatus();
            updateFileInfo();

            // Notify listeners if file actually changed
            if (oldFile == null || !oldFile.getAbsolutePath().equals(csvFile.getAbsolutePath())) {
                notifyFileChanged();
            }
        }
    }

    private void startNewFile() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Create New CSV File");
        fileChooser.setFileSelectionMode(JFileChooser.FILES_ONLY);

        // Set current directory
        if (csvFile != null) {
            fileChooser.setCurrentDirectory(csvFile.getParentFile());
        }

        int result = fileChooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File newFile = fileChooser.getSelectedFile();

            // Add .csv extension if not present
            if (!newFile.getName().toLowerCase().endsWith(".csv")) {
                newFile = new File(newFile.getAbsolutePath() + ".csv");
            }

            // Warn if file exists
            if (newFile.exists()) {
                int confirm = JOptionPane.showConfirmDialog(this,
                        "File already exists. Overwrite?",
                        "Confirm Overwrite",
                        JOptionPane.YES_NO_OPTION,
                        JOptionPane.WARNING_MESSAGE);

                if (confirm != JOptionPane.YES_OPTION) {
                    return;
                }

                boolean delete = newFile.delete();
                if (!delete) {
                    api.logging().logToError("Failed to delete file: " + newFile.getAbsolutePath());
                }
            }

            csvFile = newFile;
            csvFileField.setText(csvFile.getAbsolutePath());
            updateStatus();
            updateFileInfo();
            notifyFileChanged();
        }
    }

    private void updateFileInfo() {
        if (csvFile == null) {
            fileInfoLabel.setText(" ");
            return;
        }

        if (csvFile.exists()) {
            long sizeKB = csvFile.length() / 1024;
            String sizeStr = sizeKB < 1024 ? sizeKB + " KB" : String.format("%.1f MB", sizeKB / 1024.0);
            fileInfoLabel.setText(String.format("File exists: %s (will append new entries)", sizeStr));
            fileInfoLabel.setForeground(new Color(0, 100, 200));
        } else {
            fileInfoLabel.setText("New file (will be created on first log entry)");
            fileInfoLabel.setForeground(Color.GRAY);
        }
    }

    public void addFileChangeListener(FileChangeListener listener) {
        fileChangeListeners.add(listener);
    }

    private void notifyFileChanged() {
        api.logging().logToOutput("CSV file changed to: " + (csvFile != null ? csvFile.getAbsolutePath() : "none"));
        for (FileChangeListener listener : fileChangeListeners) {
            listener.onFileChanged(csvFile);
        }
    }

    private void updateStatus() {
        if (csvFile != null && isEnabled()) {
            statusLabel.setText("Status: Logging to " + csvFile.getName());
            statusLabel.setForeground(new Color(0, 128, 0));
        } else if (!isEnabled()) {
            statusLabel.setText("Status: Logging disabled");
            statusLabel.setForeground(Color.ORANGE);
        } else {
            statusLabel.setText("Status: Not configured");
            statusLabel.setForeground(Color.RED);
        }
    }

    public boolean isEnabled() {
        return enabledCheckbox.isSelected();
    }

    public boolean isInScopeOnly() {
        return inScopeOnlyCheckbox.isSelected();
    }

    public File getCSVFile() {
        return csvFile;
    }

    public void setStatus(String message, boolean isError) {
        SwingUtilities.invokeLater(() -> {
            statusLabel.setText("Status: " + message);
            statusLabel.setForeground(isError ? Color.RED : new Color(0, 128, 0));
        });
    }
}

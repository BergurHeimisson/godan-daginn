package com.example;

import javax.swing.*;
import java.awt.*;

public class CoffeeStatusPanel extends JPanel {

    private static final Color COLOR_ON = new Color(0, 180, 0);
    private static final Color COLOR_OFF = new Color(220, 0, 0);
    private static final Color COLOR_GRAY = Color.GRAY;

    private final JLabel statusLabel;
    private final JButton toggleButton;

    public CoffeeStatusPanel() {
        setLayout(new FlowLayout(FlowLayout.CENTER, 8, 0));
        statusLabel = new JLabel("Coffee machine unreachable");
        statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 16));
        statusLabel.setForeground(COLOR_GRAY);

        toggleButton = new JButton("Kveikja");

        add(statusLabel);
        add(toggleButton);
    }

    public void updateStatus(String deviceName, MerossCloudClient.ToggleState state) {
        String prefix = (deviceName != null && !deviceName.isEmpty())
                ? deviceName + " \u2014 " : "";
        switch (state) {
            case ON -> {
                statusLabel.setText(prefix + "Your coffee machine is turned on");
                statusLabel.setForeground(COLOR_ON);
                toggleButton.setText("Slökkva");
            }
            case OFF -> {
                statusLabel.setText(prefix + "Your coffee machine is turned off");
                statusLabel.setForeground(COLOR_OFF);
                toggleButton.setText("Kveikja");
            }
            case UNREACHABLE -> {
                statusLabel.setText("Coffee machine unreachable");
                statusLabel.setForeground(COLOR_GRAY);
                toggleButton.setText("Kveikja");
            }
        }
    }

    public void setLoading(boolean loading) {
        if (loading) {
            statusLabel.setText("Checking...");
            statusLabel.setForeground(COLOR_GRAY);
            toggleButton.setEnabled(false);
        } else {
            toggleButton.setEnabled(true);
        }
    }

    public String getStatusText() {
        return statusLabel.getText();
    }

    public Color getStatusColor() {
        return statusLabel.getForeground();
    }

    public JButton getToggleButton() {
        return toggleButton;
    }
}

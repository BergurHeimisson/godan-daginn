package com.example;

import javax.swing.*;
import java.awt.*;

public class CoffeeStatusPanel extends JPanel {

    private static final Color COLOR_ON = new Color(0, 180, 0);
    private static final Color COLOR_OFF = new Color(220, 0, 0);
    private static final Color COLOR_GRAY = Color.GRAY;

    private final JLabel statusLabel;
    private final JButton refreshButton;

    public CoffeeStatusPanel() {
        setLayout(new FlowLayout(FlowLayout.CENTER, 8, 0));
        statusLabel = new JLabel("Coffee machine unreachable");
        statusLabel.setFont(new Font("SansSerif", Font.PLAIN, 16));
        statusLabel.setForeground(COLOR_GRAY);

        refreshButton = new JButton("Refresh");

        add(statusLabel);
        add(refreshButton);
    }

    public void updateStatus(String deviceName, MerossCloudClient.ToggleState state) {
        String prefix = (deviceName != null && !deviceName.isEmpty())
                ? deviceName + " \u2014 " : "";
        switch (state) {
            case ON -> {
                statusLabel.setText(prefix + "Your coffee machine is turned on");
                statusLabel.setForeground(COLOR_ON);
            }
            case OFF -> {
                statusLabel.setText(prefix + "Your coffee machine is turned off");
                statusLabel.setForeground(COLOR_OFF);
            }
            case UNREACHABLE -> {
                statusLabel.setText("Coffee machine unreachable");
                statusLabel.setForeground(COLOR_GRAY);
            }
        }
    }

    public void setLoading(boolean loading) {
        if (loading) {
            statusLabel.setText("Checking...");
            statusLabel.setForeground(COLOR_GRAY);
            refreshButton.setEnabled(false);
        } else {
            refreshButton.setEnabled(true);
        }
    }

    public String getStatusText() {
        return statusLabel.getText();
    }

    public Color getStatusColor() {
        return statusLabel.getForeground();
    }

    public JButton getRefreshButton() {
        return refreshButton;
    }
}

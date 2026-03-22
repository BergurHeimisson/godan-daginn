package com.example;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.prefs.Preferences;

public class CoffeeSettingsDialog extends JDialog {

    public record CloudConfig(String token, String userid, String key,
                              String domain, String deviceUuid, String deviceName) {}

    private static final String PREF_TOKEN       = "coffee.meross.token";
    private static final String PREF_USERID      = "coffee.meross.userid";
    private static final String PREF_KEY         = "coffee.meross.key";
    private static final String PREF_DOMAIN      = "coffee.meross.domain";
    private static final String PREF_DEVICE_UUID = "coffee.device.uuid";
    private static final String PREF_DEVICE_NAME = "coffee.device.name";

    private final Preferences prefs;
    private final MerossCloudClient cloudClient;

    private final JTextField emailField;
    private final JPasswordField passwordField;
    private final JButton loginButton;
    private final JButton logoutButton;
    private final JComboBox<String> deviceCombo;
    private final JButton saveButton;
    private final JLabel statusLabel;
    private boolean saved = false;

    private MerossCloudClient.AuthCredentials currentAuth;
    private List<MerossCloudClient.DeviceInfo> currentDevices;

    public CoffeeSettingsDialog(Frame owner, Preferences prefs, MerossCloudClient cloudClient) {
        super(owner, "Coffee Machine Settings", true);
        this.prefs = prefs;
        this.cloudClient = cloudClient;

        CloudConfig existing = loadConfig(prefs);
        boolean loggedIn = (existing != null);

        setLayout(new BorderLayout(10, 10));

        // ── Title ───────────────────────────────────────────────────────────
        JPanel topPanel = new JPanel(new BorderLayout());
        topPanel.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 10));
        JLabel title = new JLabel(loggedIn ? "Coffee Machine Settings" : "Coffee Machine Setup");
        title.setFont(title.getFont().deriveFont(Font.BOLD, 16f));
        topPanel.add(title, BorderLayout.NORTH);

        if (!loggedIn) {
            JTextArea instructions = new JTextArea(
                    "Log in with your Meross account to connect your coffee machine."
            );
            instructions.setEditable(false);
            instructions.setOpaque(false);
            instructions.setFont(instructions.getFont().deriveFont(Font.PLAIN, 12f));
            instructions.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
            topPanel.add(instructions, BorderLayout.CENTER);
        }
        add(topPanel, BorderLayout.NORTH);

        // ── Form ────────────────────────────────────────────────────────────
        JPanel form = new JPanel(new GridBagLayout());
        form.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 4);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.anchor = GridBagConstraints.WEST;

        // Email
        gbc.gridx = 0; gbc.gridy = 0;
        form.add(new JLabel("Email:"), gbc);
        emailField = new JTextField(20);
        gbc.gridx = 1;
        form.add(emailField, gbc);

        // Password
        gbc.gridx = 0; gbc.gridy = 1;
        form.add(new JLabel("Password:"), gbc);
        passwordField = new JPasswordField(20);
        gbc.gridx = 1;
        form.add(passwordField, gbc);

        // Login / Logout buttons
        JPanel authRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        loginButton = new JButton("Log In");
        loginButton.addActionListener(e -> doLogin());
        logoutButton = new JButton("Log Out");
        logoutButton.addActionListener(e -> doLogout());
        authRow.add(loginButton);
        authRow.add(logoutButton);
        gbc.gridx = 1; gbc.gridy = 2;
        form.add(authRow, gbc);

        // Device selection
        gbc.gridx = 0; gbc.gridy = 3;
        form.add(new JLabel("Device:"), gbc);
        deviceCombo = new JComboBox<>();
        deviceCombo.setEnabled(false);
        gbc.gridx = 1;
        form.add(deviceCombo, gbc);

        // Status label
        statusLabel = new JLabel(" ");
        statusLabel.setFont(statusLabel.getFont().deriveFont(Font.ITALIC, 11f));
        statusLabel.setForeground(Color.GRAY);
        gbc.gridx = 0; gbc.gridy = 4; gbc.gridwidth = 2;
        form.add(statusLabel, gbc);

        add(form, BorderLayout.CENTER);

        // ── Buttons ─────────────────────────────────────────────────────────
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        saveButton = new JButton("Save");
        saveButton.setEnabled(false);
        saveButton.addActionListener(e -> onSave());
        JButton cancelButton = new JButton("Cancel");
        cancelButton.addActionListener(e -> dispose());
        buttons.add(saveButton);
        buttons.add(cancelButton);
        add(buttons, BorderLayout.SOUTH);

        // If already logged in, show logged-in state
        if (loggedIn) {
            currentAuth = new MerossCloudClient.AuthCredentials(
                    existing.token(), existing.userid(), existing.key(), existing.domain());
            emailField.setEnabled(false);
            passwordField.setEnabled(false);
            loginButton.setEnabled(false);
            statusLabel.setText("Logged in. Fetching devices...");
            SwingUtilities.invokeLater(this::fetchDevices);
        } else {
            logoutButton.setEnabled(false);
        }

        pack();
        setMinimumSize(new Dimension(450, getHeight()));
        setLocationRelativeTo(owner);
    }

    private void doLogin() {
        String email = emailField.getText().trim();
        String password = new String(passwordField.getPassword()).trim();

        if (email.isEmpty() || password.isEmpty()) {
            statusLabel.setText("Enter email and password.");
            statusLabel.setForeground(new Color(220, 0, 0));
            return;
        }

        loginButton.setEnabled(false);
        statusLabel.setText("Logging in...");
        statusLabel.setForeground(Color.GRAY);

        new SwingWorker<MerossCloudClient.AuthCredentials, Void>() {
            @Override
            protected MerossCloudClient.AuthCredentials doInBackground() {
                return cloudClient.login(email, password);
            }

            @Override
            protected void done() {
                try {
                    currentAuth = get();
                    emailField.setEnabled(false);
                    passwordField.setEnabled(false);
                    logoutButton.setEnabled(true);
                    statusLabel.setText("Logged in! Fetching devices...");
                    statusLabel.setForeground(new Color(0, 180, 0));
                    fetchDevices();
                } catch (Exception ex) {
                    Throwable cause = ex.getCause();
                    if (cause == null) cause = ex;
                    String msg = cause.getMessage();
                    if (cause instanceof MerossCloudClient.MerossApiException apiEx) {
                        msg = "API status " + apiEx.getApiStatus() + ": " + msg;
                    }
                    statusLabel.setText("Login failed: " + msg);
                    statusLabel.setForeground(new Color(220, 0, 0));
                    loginButton.setEnabled(true);
                }
            }
        }.execute();
    }

    private void fetchDevices() {
        new SwingWorker<List<MerossCloudClient.DeviceInfo>, Void>() {
            @Override
            protected List<MerossCloudClient.DeviceInfo> doInBackground() {
                return cloudClient.listDevices(currentAuth);
            }

            @Override
            protected void done() {
                try {
                    currentDevices = get();
                    deviceCombo.removeAllItems();
                    for (var dev : currentDevices) {
                        String label = dev.name() + " (" + dev.model() + ")"
                                + (dev.online() ? "" : " [offline]");
                        deviceCombo.addItem(label);
                    }
                    deviceCombo.setEnabled(true);
                    saveButton.setEnabled(!currentDevices.isEmpty());
                    statusLabel.setText("Select your coffee machine device.");
                    statusLabel.setForeground(Color.GRAY);
                } catch (Exception ex) {
                    statusLabel.setText("Failed to fetch devices.");
                    statusLabel.setForeground(new Color(220, 0, 0));
                }
            }
        }.execute();
    }

    private void doLogout() {
        clearConfig(prefs);
        currentAuth = null;
        currentDevices = null;
        emailField.setEnabled(true);
        emailField.setText("");
        passwordField.setEnabled(true);
        passwordField.setText("");
        loginButton.setEnabled(true);
        logoutButton.setEnabled(false);
        deviceCombo.removeAllItems();
        deviceCombo.setEnabled(false);
        saveButton.setEnabled(false);
        statusLabel.setText("Logged out.");
        statusLabel.setForeground(Color.GRAY);
    }

    private void onSave() {
        if (currentAuth == null || currentDevices == null || currentDevices.isEmpty()) {
            return;
        }
        int idx = deviceCombo.getSelectedIndex();
        if (idx < 0) return;

        MerossCloudClient.DeviceInfo selected = currentDevices.get(idx);
        saveConfig(prefs, currentAuth.token(), currentAuth.userid(), currentAuth.key(),
                currentAuth.domain(), selected.uuid(), selected.name());
        saved = true;
        dispose();
    }

    public boolean isSaved() {
        return saved;
    }

    // ── Static helpers ───────────────────────────────────────────────────────

    public static void saveConfig(Preferences prefs, String token, String userid,
                                  String key, String domain,
                                  String deviceUuid, String deviceName) {
        prefs.put(PREF_TOKEN, token);
        prefs.put(PREF_USERID, userid);
        prefs.put(PREF_KEY, key);
        if (domain != null) prefs.put(PREF_DOMAIN, domain);
        prefs.put(PREF_DEVICE_UUID, deviceUuid);
        prefs.put(PREF_DEVICE_NAME, deviceName);
    }

    public static CloudConfig loadConfig(Preferences prefs) {
        String token = prefs.get(PREF_TOKEN, null);
        if (token == null) return null;
        return new CloudConfig(
                token,
                prefs.get(PREF_USERID, ""),
                prefs.get(PREF_KEY, ""),
                prefs.get(PREF_DOMAIN, null),
                prefs.get(PREF_DEVICE_UUID, ""),
                prefs.get(PREF_DEVICE_NAME, "")
        );
    }

    public static void clearConfig(Preferences prefs) {
        prefs.remove(PREF_TOKEN);
        prefs.remove(PREF_USERID);
        prefs.remove(PREF_KEY);
        prefs.remove(PREF_DOMAIN);
        prefs.remove(PREF_DEVICE_UUID);
        prefs.remove(PREF_DEVICE_NAME);
    }
}

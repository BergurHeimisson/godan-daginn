package com.example;

import com.formdev.flatlaf.FlatDarculaLaf;
import com.formdev.flatlaf.FlatLaf;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.prefs.Preferences;

public class HelloBergurApp extends JFrame {

    // ── Preferences ──────────────────────────────────────────────────────────
    private final Preferences prefs = Preferences.userNodeForPackage(HelloBergurApp.class);
    private static final String PREF_THEME  = "theme";
    private static final String PREF_WIN_X  = "win_x";
    private static final String PREF_WIN_Y  = "win_y";
    private static final String PREF_WIN_W  = "win_w";
    private static final String PREF_WIN_H  = "win_h";
    private static final String DEFAULT_THEME = "com.formdev.flatlaf.FlatDarculaLaf";

    // ── Theme registry ───────────────────────────────────────────────────────
    private static final Map<String, String> THEMES = new LinkedHashMap<>();
    static {
        THEMES.put("Flat Light",      "com.formdev.flatlaf.FlatLightLaf");
        THEMES.put("Flat Dark",       "com.formdev.flatlaf.FlatDarkLaf");
        THEMES.put("IntelliJ",        "com.formdev.flatlaf.FlatIntelliJLaf");
        THEMES.put("Darcula",         "com.formdev.flatlaf.FlatDarculaLaf");
        THEMES.put("Arc Dark",        "com.formdev.flatlaf.intellijthemes.FlatArcDarkIJTheme");
        THEMES.put("Dracula",         "com.formdev.flatlaf.intellijthemes.FlatDraculaIJTheme");
        THEMES.put("Gruvbox Dark",    "com.formdev.flatlaf.intellijthemes.FlatGruvboxDarkMediumIJTheme");
        THEMES.put("Monokai Pro",     "com.formdev.flatlaf.intellijthemes.FlatMonokaiProIJTheme");
        THEMES.put("Moonlight",       "com.formdev.flatlaf.intellijthemes.FlatMoonlightIJTheme");
        THEMES.put("Nord",            "com.formdev.flatlaf.intellijthemes.FlatNordIJTheme");
        THEMES.put("One Dark",        "com.formdev.flatlaf.intellijthemes.FlatOneDarkIJTheme");
        THEMES.put("Solarized Dark",  "com.formdev.flatlaf.intellijthemes.FlatSolarizedDarkIJTheme");
        THEMES.put("Solarized Light", "com.formdev.flatlaf.intellijthemes.FlatSolarizedLightIJTheme");
        THEMES.put("Xcode Dark",      "com.formdev.flatlaf.intellijthemes.FlatXcodeDarkIJTheme");
    }

    private JLabel tempLabel;
    private JLabel feelsLabel;
    private CoffeeStatusPanel coffeeStatusPanel;
    private final MerossCloudClient cloudClient = new MerossCloudClient(MerossCloudClient.defaultHttpTransport());
    private MerossCloudClient.ToggleState lastKnownState = MerossCloudClient.ToggleState.UNREACHABLE;

    // ── Constructor ──────────────────────────────────────────────────────────
    public HelloBergurApp() {
        setTitle("Góðan daginn");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        int w = prefs.getInt(PREF_WIN_W, 480);
        int h = prefs.getInt(PREF_WIN_H, 320);
        int x = prefs.getInt(PREF_WIN_X, -1);
        int y = prefs.getInt(PREF_WIN_Y, -1);
        setSize(w, h);
        if (x >= 0 && y >= 0) setLocation(x, y);
        else setLocationRelativeTo(null);

        addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosing(java.awt.event.WindowEvent e) {
                prefs.putInt(PREF_WIN_X, getX());
                prefs.putInt(PREF_WIN_Y, getY());
                prefs.putInt(PREF_WIN_W, getWidth());
                prefs.putInt(PREF_WIN_H, getHeight());
            }
        });

        initComponents();
        setJMenuBar(createMenuBar());
        fetchTemperature();

        // First-run: if no coffee device configured, open setup after window is visible
        if (CoffeeSettingsDialog.loadConfig(prefs) == null) {
            SwingUtilities.invokeLater(() -> {
                if (isVisible()) {
                    openCoffeeSettings();
                }
            });
        } else {
            refreshCoffeeStatus();
        }
    }

    // ── UI ───────────────────────────────────────────────────────────────────
    private void initComponents() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(40, 40, 40, 40));

        JLabel greeting = new JLabel("Hello Bergur. What a nice day.");
        greeting.setFont(new Font("SansSerif", Font.PLAIN, 26));
        greeting.setAlignmentX(Component.CENTER_ALIGNMENT);

        tempLabel = new JLabel("Reykjavík: fetching temperature...");
        tempLabel.setFont(new Font("SansSerif", Font.PLAIN, 18));
        tempLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        feelsLabel = new JLabel("");
        feelsLabel.setFont(new Font("SansSerif", Font.PLAIN, 15));
        feelsLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

        panel.add(Box.createVerticalGlue());
        panel.add(greeting);
        panel.add(Box.createRigidArea(new Dimension(0, 24)));
        panel.add(tempLabel);
        panel.add(Box.createRigidArea(new Dimension(0, 8)));
        panel.add(feelsLabel);
        panel.add(Box.createRigidArea(new Dimension(0, 24)));

        coffeeStatusPanel = new CoffeeStatusPanel();
        coffeeStatusPanel.setAlignmentX(Component.CENTER_ALIGNMENT);
        coffeeStatusPanel.getToggleButton().addActionListener(e -> toggleCoffeeMachine());
        panel.add(coffeeStatusPanel);

        panel.add(Box.createVerticalGlue());

        setContentPane(panel);
    }

    // ── Weather fetch ────────────────────────────────────────────────────────
    private void fetchTemperature() {
        new SwingWorker<int[], Void>() {
            @Override
            protected int[] doInBackground() throws Exception {
                // Open-Meteo — free, no API key, Reykjavík coords
                String endpoint = "https://api.open-meteo.com/v1/forecast"
                        + "?latitude=64.1355&longitude=-21.8954"
                        + "&current=temperature_2m,apparent_temperature";
                HttpURLConnection conn = (HttpURLConnection) new URL(endpoint).openConnection();
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(8000);
                conn.setRequestProperty("User-Agent", "HelloBergurApp/1.0");
                try (BufferedReader reader = new BufferedReader(
                        new InputStreamReader(conn.getInputStream()))) {
                    StringBuilder sb = new StringBuilder();
                    String line;
                    while ((line = reader.readLine()) != null) sb.append(line);
                    String json = sb.toString();
                    // Anchor to "current":{ to skip the "current_units" object
                    int anchor = json.indexOf("\"current\":{");
                    if (anchor == -1) anchor = json.indexOf("\"current\": {");
                    int temp   = parseField(json, "\"temperature_2m\":", anchor);
                    int feels  = parseField(json, "\"apparent_temperature\":", anchor);
                    return new int[]{temp, feels};
                }
            }

            private int parseField(String json, String key, int searchFrom) {
                int idx = json.indexOf(key, searchFrom);
                if (idx == -1) throw new IllegalStateException("Field not found: " + key);
                int start = idx + key.length();
                int end = json.indexOf(",", start);
                if (end == -1) end = json.indexOf("}", start);
                return (int) Math.round(Double.parseDouble(json.substring(start, end).trim()));
            }

            @Override
            protected void done() {
                try {
                    int[] vals = get();
                    tempLabel.setText("Reykjavík right now: " + vals[0] + " °C");
                    feelsLabel.setText("Feels like: " + vals[1] + " °C");
                } catch (Exception ex) {
                    tempLabel.setText("Reykjavík: could not fetch temperature");
                }
            }
        }.execute();
    }

    // ── Appearance menu ──────────────────────────────────────────────────────
    private JMenuBar createMenuBar() {
        JMenuBar bar = new JMenuBar();
        JMenu appearance = new JMenu("Appearance");
        JMenu themeMenu  = new JMenu("Theme");

        String current = prefs.get(PREF_THEME, DEFAULT_THEME);
        ButtonGroup group = new ButtonGroup();
        for (Map.Entry<String, String> e : THEMES.entrySet()) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(e.getKey());
            item.setSelected(e.getValue().equals(current));
            item.addActionListener(ev -> switchTheme(e.getValue()));
            group.add(item);
            themeMenu.add(item);
        }
        appearance.add(themeMenu);
        bar.add(appearance);

        JMenu settingsMenu = new JMenu("Settings");
        JMenuItem coffeeItem = new JMenuItem("Coffee Machine");
        coffeeItem.addActionListener(e -> openCoffeeSettings());
        settingsMenu.add(coffeeItem);
        JMenuItem refreshItem = new JMenuItem("Refresh Coffee Status");
        refreshItem.addActionListener(e -> refreshCoffeeStatus());
        settingsMenu.add(refreshItem);
        bar.add(settingsMenu);

        return bar;
    }

    // ── Coffee machine ─────────────────────────────────────────────────────
    private void openCoffeeSettings() {
        CoffeeSettingsDialog dialog = new CoffeeSettingsDialog(this, prefs, cloudClient);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            refreshCoffeeStatus();
        }
    }

    private void toggleCoffeeMachine() {
        CoffeeSettingsDialog.CloudConfig config = CoffeeSettingsDialog.loadConfig(prefs);
        if (config == null) {
            coffeeStatusPanel.updateStatus("", MerossCloudClient.ToggleState.UNREACHABLE);
            return;
        }
        coffeeStatusPanel.setLoading(true);
        var auth = new MerossCloudClient.AuthCredentials(config.token(), config.userid(), config.key(), config.domain());
        String deviceUuid = config.deviceUuid();
        String deviceName = config.deviceName();
        boolean turnOn = lastKnownState != MerossCloudClient.ToggleState.ON;

        new SwingWorker<MerossCloudClient.ToggleState, Void>() {
            @Override
            protected MerossCloudClient.ToggleState doInBackground() {
                return cloudClient.toggleDevice(auth, deviceUuid, turnOn);
            }

            @Override
            protected void done() {
                try {
                    MerossCloudClient.ToggleState state = get();
                    lastKnownState = state;
                    coffeeStatusPanel.updateStatus(deviceName, state);
                } catch (Exception ex) {
                    lastKnownState = MerossCloudClient.ToggleState.UNREACHABLE;
                    coffeeStatusPanel.updateStatus(deviceName, MerossCloudClient.ToggleState.UNREACHABLE);
                }
                coffeeStatusPanel.setLoading(false);
            }
        }.execute();
    }

    private void refreshCoffeeStatus() {
        CoffeeSettingsDialog.CloudConfig config = CoffeeSettingsDialog.loadConfig(prefs);
        if (config == null) {
            coffeeStatusPanel.updateStatus("", MerossCloudClient.ToggleState.UNREACHABLE);
            return;
        }
        coffeeStatusPanel.setLoading(true);
        var auth = new MerossCloudClient.AuthCredentials(config.token(), config.userid(), config.key(), config.domain());
        String deviceUuid = config.deviceUuid();
        String deviceName = config.deviceName();

        new SwingWorker<MerossCloudClient.ToggleState, Void>() {
            @Override
            protected MerossCloudClient.ToggleState doInBackground() {
                return cloudClient.queryStatus(auth, deviceUuid);
            }

            @Override
            protected void done() {
                try {
                    MerossCloudClient.ToggleState state = get();
                    lastKnownState = state;
                    coffeeStatusPanel.updateStatus(deviceName, state);
                } catch (Exception ex) {
                    lastKnownState = MerossCloudClient.ToggleState.UNREACHABLE;
                    coffeeStatusPanel.updateStatus(deviceName, MerossCloudClient.ToggleState.UNREACHABLE);
                }
                coffeeStatusPanel.setLoading(false);
            }
        }.execute();
    }

    private void switchTheme(String className) {
        prefs.put(PREF_THEME, className);
        try {
            UIManager.setLookAndFeel((LookAndFeel) Class.forName(className)
                    .getDeclaredConstructor().newInstance());
            FlatLaf.updateUI();
        } catch (Exception ex) {
            // stay on current theme
        }
    }

    // ── Entry point ──────────────────────────────────────────────────────────
    public static void main(String[] args) {
        Preferences prefs = Preferences.userNodeForPackage(HelloBergurApp.class);
        try {
            String theme = prefs.get(PREF_THEME, DEFAULT_THEME);
            UIManager.setLookAndFeel((LookAndFeel) Class.forName(theme)
                    .getDeclaredConstructor().newInstance());
        } catch (Exception e) {
            FlatDarculaLaf.setup();
        }
        SwingUtilities.invokeLater(() -> {
            HelloBergurApp app = new HelloBergurApp();
            app.setVisible(true);
            app.toFront();
            app.requestFocus();
        });
    }
}

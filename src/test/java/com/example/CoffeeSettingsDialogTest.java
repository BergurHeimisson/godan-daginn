package com.example;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.prefs.Preferences;

import static org.assertj.core.api.Assertions.assertThat;

class CoffeeSettingsDialogTest {

    private Preferences prefs;

    @BeforeEach
    void setUp() {
        prefs = Preferences.userRoot().node("/com/example/test_coffee_settings");
    }

    @AfterEach
    void tearDown() throws Exception {
        prefs.removeNode();
    }

    @Test
    void savesCloudConfigToPreferences() {
        CoffeeSettingsDialog.saveConfig(prefs, "abc-token", "user42", "secretkey",
                "eu-iot.meross.com", "device-uuid-1", "Coffee Plug");

        assertThat(prefs.get("coffee.meross.token", "")).isEqualTo("abc-token");
        assertThat(prefs.get("coffee.meross.userid", "")).isEqualTo("user42");
        assertThat(prefs.get("coffee.meross.key", "")).isEqualTo("secretkey");
        assertThat(prefs.get("coffee.device.uuid", "")).isEqualTo("device-uuid-1");
        assertThat(prefs.get("coffee.device.name", "")).isEqualTo("Coffee Plug");
    }

    @Test
    void loadsCloudConfigFromPreferences() {
        prefs.put("coffee.meross.token", "abc-token");
        prefs.put("coffee.meross.userid", "user42");
        prefs.put("coffee.meross.key", "secretkey");
        prefs.put("coffee.device.uuid", "device-uuid-1");
        prefs.put("coffee.device.name", "Coffee Plug");

        CoffeeSettingsDialog.CloudConfig config = CoffeeSettingsDialog.loadConfig(prefs);

        assertThat(config).isNotNull();
        assertThat(config.token()).isEqualTo("abc-token");
        assertThat(config.userid()).isEqualTo("user42");
        assertThat(config.key()).isEqualTo("secretkey");
        assertThat(config.deviceUuid()).isEqualTo("device-uuid-1");
        assertThat(config.deviceName()).isEqualTo("Coffee Plug");
    }

    @Test
    void returnsNullConfig_whenNoTokenSaved() {
        CoffeeSettingsDialog.CloudConfig config = CoffeeSettingsDialog.loadConfig(prefs);

        assertThat(config).isNull();
    }

    @Test
    void clearConfig_removesAllKeys() {
        CoffeeSettingsDialog.saveConfig(prefs, "token", "userid", "key", null, "uuid", "name");
        CoffeeSettingsDialog.clearConfig(prefs);

        assertThat(CoffeeSettingsDialog.loadConfig(prefs)).isNull();
    }
}

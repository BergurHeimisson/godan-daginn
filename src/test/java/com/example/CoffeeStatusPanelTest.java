package com.example;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.awt.*;

import static org.assertj.core.api.Assertions.assertThat;

class CoffeeStatusPanelTest {

    private CoffeeStatusPanel panel;

    @BeforeEach
    void setUp() {
        panel = new CoffeeStatusPanel();
    }

    @Test
    void displaysGreenText_whenDeviceIsOn() {
        panel.updateStatus("MSS310", MerossCloudClient.ToggleState.ON);

        assertThat(panel.getStatusText()).contains("MSS310").contains("turned on");
        assertThat(panel.getStatusColor()).isEqualTo(new Color(0, 180, 0));
    }

    @Test
    void displaysRedText_whenDeviceIsOff() {
        panel.updateStatus("MSS310", MerossCloudClient.ToggleState.OFF);

        assertThat(panel.getStatusText()).contains("MSS310").contains("turned off");
        assertThat(panel.getStatusColor()).isEqualTo(new Color(220, 0, 0));
    }

    @Test
    void displaysGrayText_whenDeviceIsUnreachable() {
        panel.updateStatus("MSS310", MerossCloudClient.ToggleState.UNREACHABLE);

        assertThat(panel.getStatusText()).isEqualTo("Coffee machine unreachable");
        assertThat(panel.getStatusColor()).isEqualTo(Color.GRAY);
    }

    @Test
    void toggleButtonDisablesDuringLoading() {
        panel.setLoading(true);

        assertThat(panel.getStatusText()).isEqualTo("Checking...");
        assertThat(panel.getToggleButton().isEnabled()).isFalse();
    }

    @Test
    void toggleButtonReEnablesAfterLoading() {
        panel.setLoading(true);
        panel.setLoading(false);

        assertThat(panel.getToggleButton().isEnabled()).isTrue();
    }

    @Test
    void toggleButtonShowsSlökkva_whenDeviceIsOn() {
        panel.updateStatus("MSS310", MerossCloudClient.ToggleState.ON);

        assertThat(panel.getToggleButton().getText()).isEqualTo("Slökkva");
    }

    @Test
    void toggleButtonShowsKveikja_whenDeviceIsOff() {
        panel.updateStatus("MSS310", MerossCloudClient.ToggleState.OFF);

        assertThat(panel.getToggleButton().getText()).isEqualTo("Kveikja");
    }

    @Test
    void toggleButtonShowsKveikja_whenDeviceIsUnreachable() {
        panel.updateStatus("MSS310", MerossCloudClient.ToggleState.UNREACHABLE);

        assertThat(panel.getToggleButton().getText()).isEqualTo("Kveikja");
    }
}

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
    void refreshButtonDisablesDuringLoading() {
        panel.setLoading(true);

        assertThat(panel.getStatusText()).isEqualTo("Checking...");
        assertThat(panel.getRefreshButton().isEnabled()).isFalse();
    }

    @Test
    void refreshButtonReEnablesAfterLoading() {
        panel.setLoading(true);
        panel.setLoading(false);

        assertThat(panel.getRefreshButton().isEnabled()).isTrue();
    }
}

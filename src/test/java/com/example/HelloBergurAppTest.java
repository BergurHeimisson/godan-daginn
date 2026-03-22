package com.example;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.swing.*;
import java.awt.*;

import static org.assertj.core.api.Assertions.assertThat;

class HelloBergurAppTest {

    private HelloBergurApp app;

    @BeforeAll
    static void initLaf() throws Exception {
        UIManager.setLookAndFeel(new com.formdev.flatlaf.FlatDarculaLaf());
    }

    @BeforeEach
    void setUp() {
        app = new HelloBergurApp();
    }

    @Test
    void mainScreenContainsCoffeeStatusPanel() {
        CoffeeStatusPanel found = findComponent(app.getContentPane(), CoffeeStatusPanel.class);
        assertThat(found).isNotNull();
    }

    @Test
    void menuBarContainsCoffeeSettingsItem() {
        JMenuBar menuBar = app.getJMenuBar();
        boolean found = false;
        for (int i = 0; i < menuBar.getMenuCount(); i++) {
            JMenu menu = menuBar.getMenu(i);
            if (menu == null) continue;
            for (int j = 0; j < menu.getItemCount(); j++) {
                JMenuItem item = menu.getItem(j);
                if (item != null && item.getText() != null
                        && item.getText().toLowerCase().contains("coffee")) {
                    found = true;
                    break;
                }
            }
        }
        assertThat(found).as("Expected a menu item containing 'coffee'").isTrue();
    }

    @SuppressWarnings("unchecked")
    private static <T> T findComponent(Container container, Class<T> type) {
        for (Component c : container.getComponents()) {
            if (type.isInstance(c)) return (T) c;
            if (c instanceof Container) {
                T result = findComponent((Container) c, type);
                if (result != null) return result;
            }
        }
        return null;
    }
}

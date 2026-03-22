package com.example;

import java.util.List;

/**
 * Legacy stub — kept temporarily so existing code (CoffeeStatusPanel, HelloBergurApp)
 * compiles during the cloud API migration. Will be deleted once all references
 * are migrated to MerossCloudClient.
 */
public class MerossDevice {

    public enum ToggleState { ON, OFF, UNREACHABLE }

    public record DeviceInfo(String uuid, String name, String model, String ip, int port) {}

    @FunctionalInterface
    public interface MdnsProvider {
        List<DeviceInfo> discover(int timeoutMs);
    }

    private final MdnsProvider mdnsProvider;

    public MerossDevice() {
        this(timeout -> List.of());
    }

    public MerossDevice(MdnsProvider mdnsProvider) {
        this.mdnsProvider = mdnsProvider;
    }

    public List<DeviceInfo> discover(int timeoutMs) {
        return List.of();
    }

    public List<String> scanNetwork() {
        return List.of();
    }

    public ToggleState queryStatus(String ip, int port, String deviceKey) {
        return ToggleState.UNREACHABLE;
    }
}

package com.example;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class MerossCloudClient {

    public enum ToggleState { ON, OFF, UNREACHABLE }

    public record AuthCredentials(String token, String userid, String key, String domain) {}

    public record DeviceInfo(String uuid, String name, String model, boolean online) {}

    public static class MerossApiException extends RuntimeException {
        private final int apiStatus;
        public MerossApiException(int apiStatus, String message) {
            super(message);
            this.apiStatus = apiStatus;
        }
        public int getApiStatus() { return apiStatus; }
    }

    @FunctionalInterface
    public interface HttpTransport {
        String post(String url, String body, Map<String, String> headers) throws Exception;
    }

    @FunctionalInterface
    public interface MqttTransport {
        String queryDevice(String broker, AuthCredentials auth, String deviceUuid, String namespace) throws Exception;

        default String sendCommand(String broker, AuthCredentials auth, String deviceUuid,
                                   String namespace, String method, String payload) throws Exception {
            throw new UnsupportedOperationException("sendCommand not implemented");
        }
    }

    private static final Gson GSON = new Gson();
    private static final String MQTT_BROKER = "ssl://mqtt-eu.meross.com:2001";
    private static final String API_BASE = "https://iotx-eu.meross.com";
    private static final String APP_SECRET = "23x17ahWarFH6w29";

    private final HttpTransport http;
    private final MqttTransport mqtt;

    public static HttpTransport defaultHttpTransport() {
        return (url, body, headers) -> {
            HttpURLConnection conn = (HttpURLConnection) URI.create(url).toURL().openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(10_000);
            conn.setReadTimeout(10_000);
            for (var entry : headers.entrySet()) {
                conn.setRequestProperty(entry.getKey(), entry.getValue());
            }
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = reader.readLine()) != null) sb.append(line);
                return sb.toString();
            }
        };
    }

    public static MqttTransport defaultMqttTransport() {
        return new MqttTransport() {
            @Override
            public String queryDevice(String broker, AuthCredentials auth,
                                      String deviceUuid, String namespace) throws Exception {
                return sendCommand(broker, auth, deviceUuid, namespace, "GET", null);
            }

            @Override
            public String sendCommand(String broker, AuthCredentials auth, String deviceUuid,
                                      String namespace, String method, String payload) throws Exception {
                String md5Hash = md5(auth.userid() + auth.key());
                String clientId = "app:" + md5Hash;
                String username = auth.userid();
                String password = md5Hash;

                String subscribeTopic = "/app/" + auth.userid() + "-" + md5Hash + "/subscribe";
                String publishTopic = "/appliance/" + deviceUuid + "/subscribe";

                var mqttClient = new org.eclipse.paho.client.mqttv3.MqttClient(
                        broker, clientId, new org.eclipse.paho.client.mqttv3.persist.MemoryPersistence());

                var connOpts = new org.eclipse.paho.client.mqttv3.MqttConnectOptions();
                connOpts.setUserName(username);
                connOpts.setPassword(password.toCharArray());
                connOpts.setConnectionTimeout(10);
                connOpts.setKeepAliveInterval(30);
                connOpts.setCleanSession(true);

                var responseHolder = new java.util.concurrent.CompletableFuture<String>();

                try {
                    mqttClient.connect(connOpts);
                    mqttClient.subscribe(subscribeTopic, 1, (topic, msg) -> {
                        String msgPayload = new String(msg.getPayload(), StandardCharsets.UTF_8);
                        if (!responseHolder.isDone()) {
                            responseHolder.complete(msgPayload);
                        }
                    });

                    Thread.sleep(500);

                    String messageId = UUID.randomUUID().toString().replace("-", "");
                    long timestamp = System.currentTimeMillis() / 1000;
                    String sign = md5(messageId + auth.key() + timestamp);

                    JsonObject header = new JsonObject();
                    header.addProperty("from", subscribeTopic);
                    header.addProperty("messageId", messageId);
                    header.addProperty("method", method);
                    header.addProperty("namespace", namespace);
                    header.addProperty("payloadVersion", 1);
                    header.addProperty("sign", sign);
                    header.addProperty("timestamp", timestamp);

                    JsonObject request = new JsonObject();
                    request.add("header", header);
                    if (payload != null) {
                        request.add("payload", GSON.fromJson(payload, JsonObject.class));
                    } else {
                        request.add("payload", new JsonObject());
                    }

                    var mqttMsg = new org.eclipse.paho.client.mqttv3.MqttMessage(
                            GSON.toJson(request).getBytes(StandardCharsets.UTF_8));
                    mqttMsg.setQos(1);
                    mqttClient.publish(publishTopic, mqttMsg);

                    return responseHolder.get(10, java.util.concurrent.TimeUnit.SECONDS);
                } finally {
                    try { mqttClient.disconnect(1000); } catch (Exception ignored) {}
                    try { mqttClient.close(); } catch (Exception ignored) {}
                }
            }
        };
    }

    public MerossCloudClient(HttpTransport http) {
        this(http, defaultMqttTransport());
    }

    public MerossCloudClient(HttpTransport http, MqttTransport mqtt) {
        this.http = http;
        this.mqtt = mqtt;
    }

    public AuthCredentials login(String email, String password) {
        try {
            String encodedParams = buildSignedParams(
                    GSON.toJson(Map.of("email", email, "password", password))
            );
            String response = http.post(
                    API_BASE + "/v1/Auth/signIn",
                    encodedParams,
                    Map.of("Content-Type", "application/x-www-form-urlencoded")
            );
            JsonObject json = GSON.fromJson(response, JsonObject.class);
            int apiStatus = json.get("apiStatus").getAsInt();
            if (apiStatus != 0) {
                String info = json.has("info") ? json.get("info").getAsString() : "Login failed";
                throw new MerossApiException(apiStatus, info);
            }
            JsonObject data = json.getAsJsonObject("data");
            String domain = data.has("mqttDomain") ? data.get("mqttDomain").getAsString() : null;
            return new AuthCredentials(
                    data.get("token").getAsString(),
                    data.get("userid").getAsString(),
                    data.get("key").getAsString(),
                    domain
            );
        } catch (MerossApiException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Login failed", e);
        }
    }

    public List<DeviceInfo> listDevices(AuthCredentials auth) {
        try {
            String encodedParams = buildSignedParams("{}");
            String response = http.post(
                    API_BASE + "/v1/Device/devList",
                    encodedParams,
                    Map.of("Content-Type", "application/x-www-form-urlencoded",
                           "Authorization", "Basic " + auth.token())
            );
            JsonObject json = GSON.fromJson(response, JsonObject.class);
            int apiStatus = json.get("apiStatus").getAsInt();
            if (apiStatus != 0) {
                String info = json.has("info") ? json.get("info").getAsString() : "API error";
                throw new MerossApiException(apiStatus, info);
            }
            JsonArray data = json.getAsJsonArray("data");
            List<DeviceInfo> devices = new ArrayList<>();
            for (var element : data) {
                JsonObject dev = element.getAsJsonObject();
                devices.add(new DeviceInfo(
                        dev.get("uuid").getAsString(),
                        dev.get("devName").getAsString(),
                        dev.get("deviceType").getAsString(),
                        dev.get("onlineStatus").getAsInt() == 1
                ));
            }
            return devices;
        } catch (MerossApiException e) {
            throw e;
        } catch (Exception e) {
            throw new RuntimeException("Failed to list devices", e);
        }
    }

    public ToggleState toggleDevice(AuthCredentials auth, String deviceUuid, boolean turnOn) {
        try {
            String broker = MQTT_BROKER;
            if (auth.domain() != null && !auth.domain().isEmpty()) {
                broker = "ssl://" + auth.domain() + ":2001";
            }
            String payload = "{\"togglex\":{\"channel\":0,\"onoff\":" + (turnOn ? 1 : 0) + "}}";
            mqtt.sendCommand(broker, auth, deviceUuid, "Appliance.Control.ToggleX", "SET", payload);
            return queryStatus(auth, deviceUuid);
        } catch (Exception e) {
            return ToggleState.UNREACHABLE;
        }
    }

    public ToggleState queryStatus(AuthCredentials auth, String deviceUuid) {
        try {
            String broker = MQTT_BROKER;
            if (auth.domain() != null && !auth.domain().isEmpty()) {
                broker = "ssl://" + auth.domain() + ":2001";
            }
            String response = mqtt.queryDevice(
                    broker, auth, deviceUuid, "Appliance.System.All"
            );
            JsonObject json = GSON.fromJson(response, JsonObject.class);
            JsonObject payload = json.getAsJsonObject("payload");
            JsonObject all = payload.getAsJsonObject("all");
            JsonObject digest = all.getAsJsonObject("digest");
            JsonArray togglex = digest.getAsJsonArray("togglex");
            int onoff = togglex.get(0).getAsJsonObject().get("onoff").getAsInt();
            return onoff == 1 ? ToggleState.ON : ToggleState.OFF;
        } catch (Exception e) {
            return ToggleState.UNREACHABLE;
        }
    }

    // ── Meross API signing protocol ──────────────────────────────────────────

    private static String buildSignedParams(String paramsJson) {
        String nonce = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        long timestamp = System.currentTimeMillis() / 1000;
        String encodedParams = Base64.getEncoder().encodeToString(
                paramsJson.getBytes(StandardCharsets.UTF_8));
        String sign = md5(APP_SECRET + timestamp + nonce + encodedParams);

        return "params=" + encodedParams
                + "&sign=" + sign
                + "&timestamp=" + timestamp
                + "&nonce=" + nonce;
    }

    static String md5(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}

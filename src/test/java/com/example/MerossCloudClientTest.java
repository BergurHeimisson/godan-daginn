package com.example;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

class MerossCloudClientTest {

    @Test
    void login_returnsCredentialsFromSuccessfulResponse() {
        // Fake HTTP transport that returns a canned Meross login response
        MerossCloudClient.HttpTransport fakeHttp = (url, body, headers) ->
                """
                {
                  "apiStatus": 0,
                  "data": {
                    "token": "abc123token",
                    "userid": "user42",
                    "key": "secretkey99"
                  }
                }
                """;

        MerossCloudClient client = new MerossCloudClient(fakeHttp);
        MerossCloudClient.AuthCredentials creds = client.login("test@example.com", "password123");

        assertThat(creds.token()).isEqualTo("abc123token");
        assertThat(creds.userid()).isEqualTo("user42");
        assertThat(creds.key()).isEqualTo("secretkey99");
    }

    @Test
    void login_throwsOnInvalidCredentials() {
        MerossCloudClient.HttpTransport fakeHttp = (url, body, headers) ->
                """
                {
                  "apiStatus": 1022,
                  "info": "Wrong password"
                }
                """;

        MerossCloudClient client = new MerossCloudClient(fakeHttp);

        assertThatThrownBy(() -> client.login("test@example.com", "wrong"))
                .isInstanceOf(MerossCloudClient.MerossApiException.class)
                .hasMessageContaining("Wrong password");
    }

    @Test
    void listDevices_parsesDeviceArrayFromResponse() {
        MerossCloudClient.HttpTransport fakeHttp = (url, body, headers) ->
                """
                {
                  "apiStatus": 0,
                  "data": [
                    {
                      "uuid": "device-uuid-1",
                      "devName": "Coffee Plug",
                      "deviceType": "mss310",
                      "onlineStatus": 1
                    },
                    {
                      "uuid": "device-uuid-2",
                      "devName": "Lamp",
                      "deviceType": "mss110",
                      "onlineStatus": 0
                    }
                  ]
                }
                """;

        MerossCloudClient client = new MerossCloudClient(fakeHttp);
        var auth = new MerossCloudClient.AuthCredentials("token", "userid", "key", null);
        List<MerossCloudClient.DeviceInfo> devices = client.listDevices(auth);

        assertThat(devices).hasSize(2);
        assertThat(devices.get(0).uuid()).isEqualTo("device-uuid-1");
        assertThat(devices.get(0).name()).isEqualTo("Coffee Plug");
        assertThat(devices.get(0).model()).isEqualTo("mss310");
        assertThat(devices.get(0).online()).isTrue();
        assertThat(devices.get(1).online()).isFalse();
    }

    @Test
    void queryStatus_returnsOnWhenDeviceToggleIsOn() {
        MerossCloudClient.HttpTransport fakeHttp = (url, body, headers) -> "";
        MerossCloudClient.MqttTransport fakeMqtt = (broker, auth, deviceUuid, namespace) ->
                """
                {
                  "header": {"namespace": "Appliance.System.All"},
                  "payload": {
                    "all": {
                      "digest": {
                        "togglex": [{"channel": 0, "onoff": 1}]
                      }
                    }
                  }
                }
                """;

        MerossCloudClient client = new MerossCloudClient(fakeHttp, fakeMqtt);
        var auth = new MerossCloudClient.AuthCredentials("token", "userid", "key", null);

        assertThat(client.queryStatus(auth, "device-uuid-1"))
                .isEqualTo(MerossCloudClient.ToggleState.ON);
    }

    @Test
    void queryStatus_returnsOffWhenDeviceToggleIsOff() {
        MerossCloudClient.HttpTransport fakeHttp = (url, body, headers) -> "";
        MerossCloudClient.MqttTransport fakeMqtt = (broker, auth, deviceUuid, namespace) ->
                """
                {
                  "header": {"namespace": "Appliance.System.All"},
                  "payload": {
                    "all": {
                      "digest": {
                        "togglex": [{"channel": 0, "onoff": 0}]
                      }
                    }
                  }
                }
                """;

        MerossCloudClient client = new MerossCloudClient(fakeHttp, fakeMqtt);
        var auth = new MerossCloudClient.AuthCredentials("token", "userid", "key", null);

        assertThat(client.queryStatus(auth, "device-uuid-1"))
                .isEqualTo(MerossCloudClient.ToggleState.OFF);
    }

    @Test
    void queryStatus_returnsUnreachableWhenMqttFails() {
        MerossCloudClient.HttpTransport fakeHttp = (url, body, headers) -> "";
        MerossCloudClient.MqttTransport fakeMqtt = (broker, auth, deviceUuid, namespace) -> {
            throw new Exception("Connection refused");
        };

        MerossCloudClient client = new MerossCloudClient(fakeHttp, fakeMqtt);
        var auth = new MerossCloudClient.AuthCredentials("token", "userid", "key", null);

        assertThat(client.queryStatus(auth, "device-uuid-1"))
                .isEqualTo(MerossCloudClient.ToggleState.UNREACHABLE);
    }

    @Test
    void toggleDevice_turnsOnAndReturnsOnAfterVerification() {
        MerossCloudClient.HttpTransport fakeHttp = (url, body, headers) -> "";
        MerossCloudClient.MqttTransport fakeMqtt = new MerossCloudClient.MqttTransport() {
            @Override
            public String queryDevice(String broker, MerossCloudClient.AuthCredentials auth,
                                      String deviceUuid, String namespace) {
                return """
                    {
                      "header": {"namespace": "Appliance.System.All"},
                      "payload": {
                        "all": {
                          "digest": {
                            "togglex": [{"channel": 0, "onoff": 1}]
                          }
                        }
                      }
                    }
                    """;
            }

            @Override
            public String sendCommand(String broker, MerossCloudClient.AuthCredentials auth,
                                      String deviceUuid, String namespace, String method,
                                      String payload) {
                return "{}";
            }
        };

        MerossCloudClient client = new MerossCloudClient(fakeHttp, fakeMqtt);
        var auth = new MerossCloudClient.AuthCredentials("token", "userid", "key", null);

        assertThat(client.toggleDevice(auth, "device-uuid-1", true))
                .isEqualTo(MerossCloudClient.ToggleState.ON);
    }

    @Test
    void toggleDevice_turnsOffAndReturnsOffAfterVerification() {
        MerossCloudClient.HttpTransport fakeHttp = (url, body, headers) -> "";
        MerossCloudClient.MqttTransport fakeMqtt = new MerossCloudClient.MqttTransport() {
            @Override
            public String queryDevice(String broker, MerossCloudClient.AuthCredentials auth,
                                      String deviceUuid, String namespace) {
                return """
                    {
                      "header": {"namespace": "Appliance.System.All"},
                      "payload": {
                        "all": {
                          "digest": {
                            "togglex": [{"channel": 0, "onoff": 0}]
                          }
                        }
                      }
                    }
                    """;
            }

            @Override
            public String sendCommand(String broker, MerossCloudClient.AuthCredentials auth,
                                      String deviceUuid, String namespace, String method,
                                      String payload) {
                return "{}";
            }
        };

        MerossCloudClient client = new MerossCloudClient(fakeHttp, fakeMqtt);
        var auth = new MerossCloudClient.AuthCredentials("token", "userid", "key", null);

        assertThat(client.toggleDevice(auth, "device-uuid-1", false))
                .isEqualTo(MerossCloudClient.ToggleState.OFF);
    }

    @Test
    void toggleDevice_returnsUnreachableWhenMqttFails() {
        MerossCloudClient.HttpTransport fakeHttp = (url, body, headers) -> "";
        MerossCloudClient.MqttTransport fakeMqtt = new MerossCloudClient.MqttTransport() {
            @Override
            public String queryDevice(String broker, MerossCloudClient.AuthCredentials auth,
                                      String deviceUuid, String namespace) {
                throw new RuntimeException("Connection refused");
            }

            @Override
            public String sendCommand(String broker, MerossCloudClient.AuthCredentials auth,
                                      String deviceUuid, String namespace, String method,
                                      String payload) throws Exception {
                throw new Exception("Connection refused");
            }
        };

        MerossCloudClient client = new MerossCloudClient(fakeHttp, fakeMqtt);
        var auth = new MerossCloudClient.AuthCredentials("token", "userid", "key", null);

        assertThat(client.toggleDevice(auth, "device-uuid-1", true))
                .isEqualTo(MerossCloudClient.ToggleState.UNREACHABLE);
    }
}

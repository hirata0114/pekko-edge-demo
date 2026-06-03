package com.example.demo;

import com.typesafe.config.Config;
import com.typesafe.config.ConfigFactory;

public final class AppConfig {
    private AppConfig() {}

    public static Config remoteConfig(int port) {
        String canonicalHost = envOrDefault("PEKKO_HOST", "127.0.0.1");
        String bindHost = envOrDefault("PEKKO_BIND_HOST", canonicalHost);

        String config = """
                pekko {
                  actor {
                    provider = remote
                    serialization-bindings {
                      "com.example.demo.CborSerializable" = jackson-cbor
                    }
                  }

                  remote.artery {
                    transport = tcp
                    canonical.hostname = "%s"
                    canonical.port = %d
                    bind.hostname = "%s"
                    bind.port = %d
                  }
                }
                """.formatted(canonicalHost, port, bindHost, port);

        return ConfigFactory.parseString(config).withFallback(ConfigFactory.load());
    }

    private static String envOrDefault(String key, String defaultValue) {
        String value = System.getenv(key);
        return value == null || value.isBlank() ? defaultValue : value;
    }
}

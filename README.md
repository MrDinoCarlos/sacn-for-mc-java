# sacn-for-mc-java

![Java 17](https://img.shields.io/badge/Java-17-blue)
![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)
![CI](https://github.com/MrDinoCarlos/sacn-for-mc-java/actions/workflows/ci.yml/badge.svg)

A small, dependency-free Java 17 library for receiving and parsing sACN / ANSI E1.31 DMX data packets.

The project is intentionally Minecraft-free at the library level, so it can be reused by mods, bridge tools, standalone utilities, and server-side integrations. It is designed with Minecraft lighting workflows in mind and optimized for use with **Theatrical: Realistic Pack**.

## Features

- Parses sACN / ANSI E1.31 data packets.
- Supports DMX start code `0x00`.
- Exposes universe, source CID, source name, priority, sequence, options, and DMX slot data.
- Calculates standard sACN multicast addresses.
- Provides a UDP multicast receiver for E1.31 universes on port `5568`.
- Uses Java 17 and has no runtime dependencies.

## Installation

### JitPack

After this repository is published on GitHub and tagged, it can be consumed through JitPack.

```gradle
repositories {
    maven { url "https://jitpack.io" }
}

dependencies {
    implementation "com.github.MrDinoCarlos:sacn-for-mc-java:v0.1.0"
}
```

This assumes the GitHub release/tag is named `v0.1.0`.

### Local Maven

```bash
./gradlew publishToMavenLocal
```

```gradle
repositories {
    mavenLocal()
}

dependencies {
    implementation "es.mrdino:sacn-for-mc-java:0.1.0"
}
```

## Usage

```java
import es.mrdino.sacn.SacnReceiver;

import java.util.Set;

public final class Example {
    public static void main(String[] args) throws Exception {
        try (SacnReceiver receiver = new SacnReceiver((packet, address, port) -> {
            if (!packet.isDmxStartCode()) {
                return;
            }

            int universe = packet.universe();
            byte[] dmx = packet.dmxData();

            System.out.println("Universe " + universe + " received " + dmx.length + " slots");
        })) {
            receiver.start(Set.of(1, 2, 3));
            Thread.currentThread().join();
        }
    }
}
```

## API Overview

`SacnPacketParser` parses raw UDP packet bytes into `SacnPacket` values.

```java
SacnPacket packet = SacnPacketParser.parse(data, length);
```

`SacnReceiver` joins multicast groups for selected universes and forwards valid packets to a listener.

```java
SacnReceiver receiver = new SacnReceiver(listener, errorHandler);
receiver.start(Set.of(1));
```

Passing an empty universe set keeps the receiver open without joining specific multicast groups.

`SacnMulticastAddress` calculates the standard multicast group for a universe.

```java
InetAddress address = SacnMulticastAddress.forUniverse(300);
```

## Build

```bash
./gradlew clean check
```

The test suite is dependency-free and runs through the `sacnSelfTest` Gradle task.

## Scope

This library currently focuses on receiving and parsing E1.31 DMX data packets. It does not yet implement packet transmission, discovery, synchronization handling, or Minecraft-specific APIs.

## Version

Current version: `0.1.0`

The API is considered stable for the current receiver/parser scope.

## Author

Created by **MrDino**.

Discord: <https://discord.gg/ddyfucfZpy>

## License

This project is licensed under the MIT License. See [LICENSE](LICENSE).

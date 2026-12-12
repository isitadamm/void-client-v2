# Void Client for Minecraft 1.21.11

Fabric client mod source ported from the supplied 1.21.4 project.

## Build

- Install JDK 21 and Gradle 8.14 or newer.
- From this directory run `gradle build`.
- The mod JAR will be created under `build/libs/`.

Dependencies are declared in `build.gradle` (Fabric Loom 1.14, Fabric Loader 0.18.1, Fabric API 0.141.1+1.21.11).

This is a source port; launch it in a 1.21.11 Fabric client and verify each module in-game before relying on it. The original project was written for 1.21.4, and this environment did not have Java 21/Gradle available to compile and launch the port.

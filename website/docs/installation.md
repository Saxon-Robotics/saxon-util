---
title: Installation
---

# Installation

saxon-util isn't published to a Maven repository yet, so you build the jar yourself and add it to your robot project.

## Requirements

| Dependency | Version used by saxon-util 3.2.2 |
|---|---|
| Java | 25 |
| GradleRIO / WPILib | 2027.0.0-alpha-8 |

Your robot project also needs the same vendor libraries. Copy any you're missing from saxon-util's [`vendordeps` folder](https://github.com/Saxon-Robotics/saxon-util/tree/main/vendordeps) into your own:

- AdvantageKit
- Commands v3 (it can't be installed alongside Commands v2)
- Phoenix 6
- REVLib

## Add the jar

1. Clone saxon-util and build it:

   ```bash
   git clone https://github.com/Saxon-Robotics/saxon-util.git
   cd saxon-util
   ./gradlew jar
   ```

2. Copy the jar from `build/libs/` into a `libs/` folder in your robot project.

3. Add it to the `dependencies` block of your robot project's `build.gradle`:

   ```groovy
   dependencies {
       implementation fileTree(dir: 'libs', include: ['*.jar'])
   }
   ```

:::warning
The standard WPILib `.gitignore` ignores `*.jar`. Run `git add -f libs/<jar name>` so your teammates get the file too.
:::

## Set up AdvantageKit

The mechanism classes log through AdvantageKit, so your `Robot` class must extend `LoggedRobot` and start the `Logger`. Follow the [AdvantageKit documentation](https://docs.advantagekit.org/) if your project doesn't do this yet.

Next: [build your first subsystem](getting-started.md).

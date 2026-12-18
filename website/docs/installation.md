---
title: Installation
---

# Installation

saxon-util is installed by building the library and adding the resulting JAR file to your robot project. It is not currently available as a vendordep.

## Prerequisites

Before installing saxon-util, make sure that your robot project uses the following versions:

| Dependency | Version |
|---|---|
| Java | 25 |
| GradleRIO / WPILib | 2027.0.0-alpha-8 |

The following vendor libraries are also required:

- AdvantageKit
- Commands v3
- Phoenix 6
- REVLib

We recommend using the same versions as saxon-util, which can be found in its [`vendordeps` folder](https://github.com/Saxon-Robotics/saxon-util/tree/main/vendordeps). Copy any missing files to the `vendordeps` folder of your robot project.

:::warning
Commands v3 cannot be installed in the same project as Commands v2. Remove `CommandsV2.json` from your `vendordeps` folder before continuing.
:::

## Building the Library

Clone the repository and build the JAR file by running the commands below:

```bash
git clone https://github.com/Saxon-Robotics/saxon-util.git
cd saxon-util
./gradlew jar
```

The JAR file is saved to the `build/libs` folder.

## Adding the Library to Your Project

Create a folder called `libs` in your robot project and copy the JAR file into it. Next, add the following line to the `build.gradle` file. Note that it should be combined with the existing `dependencies` block.

```groovy
dependencies {
    // ...
    implementation fileTree(dir: 'libs', include: ['*.jar'])
}
```

:::warning
The default `.gitignore` in WPILib projects excludes JAR files. Run `git add -f libs/` to make sure that the library is included in your repository.
:::

## Configuring AdvantageKit

All mechanisms in saxon-util log data using AdvantageKit. The main `Robot` class **must inherit from `LoggedRobot`**, and the `Logger` must be configured and started in its constructor. Refer to the [AdvantageKit documentation](https://docs.advantagekit.org/getting-started/installation/existing-projects) for details.

## Next Steps

Once the project builds successfully, continue to [Your First Subsystem](getting-started.mdx).

# SmpRules

A Paper plugin holding the custom rules for my SMP. Currently: **only one Mace can ever be crafted.**

## Requirements
- Java 25 (Minecraft 26.1+ / Paper require it)
- A Paper server (26.1.2 stable as of June 2026)

## Build

Easiest: open the folder in **IntelliJ IDEA** with the *Minecraft Development* plugin installed. It sets up Gradle automatically. Then use the Gradle panel → `build`.

From a terminal (if you have Gradle, or after `gradle wrapper`):

```
gradle build
```

The finished plugin jar lands in `build/libs/SmpRules-1.0.0.jar`.

## Install
1. Drop `build/libs/SmpRules-1.0.0.jar` into your server's `plugins/` folder.
2. Restart the server.
3. A `plugins/SmpRules/config.yml` appears after first run.

## Match your server version
In `build.gradle.kts`, the dependency line:

```
compileOnly("io.papermc.paper:paper-api:26.1.2.build.+")
```

Set `26.1.2` to whatever version your server runs. Keep `.build.+` on the end so Gradle pulls the latest build of that exact version. Also bump `api-version` in `src/main/resources/plugin.yml` to match.

## Adding more rules
Each rule is a `Listener` class in `me.hkxzr.smprules.rules`. Write the class, then register it with one line in `SmpRulesPlugin#onEnable()`:

```java
getServer().getPluginManager().registerEvents(new YourRuleListener(this), this);
```

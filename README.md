<div align="center">

<img src=".github/header.png" alt="Ainulindalë: Lost Tales">

# Ainulindalë: Lost Tales

<a href="https://discord.com/invite/usgvW2t6qY"><img src="https://img.shields.io/badge/Discord-join-5865F2?style=flat&logo=discord&logoColor=ffffff&labelColor=2d1e2f" alt="Discord"></a>
<a href="https://github.com/NiNuNas-MC-Atelier/ainulindale-lost-tales"><img src="https://img.shields.io/github/stars/NiNuNas-MC-Atelier/ainulindale-lost-tales?style=flat&labelColor=2d1e2f&color=8a6fa8" alt="Stars"></a>
<img src="https://img.shields.io/badge/Minecraft-1.7.10-6b8f3a?style=flat&labelColor=2d1e2f" alt="Minecraft 1.7.10">
<img src="https://img.shields.io/badge/Forge-10.13.4.1614-c86432?style=flat&labelColor=2d1e2f" alt="Forge 10.13.4.1614">
<img src="https://img.shields.io/badge/requires-LOTR%20Legacy%20v36.15-c8a04a?style=flat&labelColor=2d1e2f" alt="Requires LOTR Legacy v36.15">
<a href="https://github.com/NiNuNas-MC-Atelier/ainulindale-lost-tales/releases/latest"><img src="https://img.shields.io/github/v/release/NiNuNas-MC-Atelier/ainulindale-lost-tales?sort=semver&label=version&style=flat&labelColor=2d1e2f&color=8a6fa8" alt="Latest version"></a>

</div>

An add-on for **The Lord of the Rings Mod: Legacy** on Minecraft 1.7.10.

Lost Tales is built for roleplay servers. It adds characters you create and play as,
fellowships, quests, a chat system with channels, map and HUD tools, an accessory slot,
a third-person camera, and some Middle-earth content of its own.

Still in alpha. Features and behaviour can change between releases, and an update can need a
new world.

## Requirements

- Minecraft 1.7.10
- Forge 10.13.4.1614
- LOTR Mod: Legacy, Update v36.15 (the coremod is tied to this version)
- GeckoLib 3.0.40 or newer

Both LOTR and GeckoLib are hard dependencies. The game will not start without them.

## Building

- **Java 8.** Gradle 4.6 and ForgeGradle 1.2 do not run on a newer JDK, so point `JAVA_HOME`
  at a JDK 8 before calling the wrapper.
- **Two jars in `libs/`**, which the build reads from there:
  - `LOTRMod v36.15-deobf.jar`, a deobfuscated build of LOTR Legacy Update v36.15;
  - `geckolib-unofficial-1.7.10-1.0.4-deobf.jar`, a deobfuscated build of GeckoLib.

  They belong to their authors. `libs/` is ignored by git, and neither jar is ever committed
  or redistributed with this mod.
- **Gradle tasks**, through the wrapper (`gradlew` or `gradlew.bat`):
  - `setupDecompWorkspace` once, to prepare the Forge dev environment;
  - `build` for the mod's jar in `build/libs/`, `assemble` for the jar alone, `test` for the
    unit tests;
  - `runClient` and `runServer` to play from the sources, in `eclipse/` (the server needs its
    EULA accepted there). `-PrunArgs="--username <name>"` picks the account.
- **The coremod in a dev run.** A classes directory has no jar manifest, so the coremod loads
  only with `-Dfml.coreMods.load=com.ninuna.losttales.core.LostTalesCorePlugin`. The Gradle run
  tasks add it; a run configuration of your own needs it as a JVM argument.

## Continuous integration

`.github/workflows/build.yml` builds the mod and runs the tests on every push to `main`, every
pull request and on demand. Then `.github/scripts/server-start-check.py` starts a dedicated
server with the mod and stops it again. The run fails if the server crashes, isn't loaded within
15 minutes, doesn't stop cleanly or Lost Tales logs a warning or an error. This only tests the
server, so screens and other client stuff still need a test in game. Test reports and server logs
of a failed run, or the jar of a passed one, are kept for 14 days.

The two jars come from a private repository (`NiNuNas-MC-Atelier/losttales-build-libs`, or the
one in the repository variable `LIBS_REPOSITORY`) through a read-only deploy key in the secret
`LIBS_SSH_KEY`. They are never committed, cached or uploaded. Pull requests from forks can't
read the secret, so they skip the build.

## Versions and releases

Versions follow X.Y.Z. X goes to 1 when the mod leaves beta, Y goes up for bigger updates and Z
for small changes and fixes. Until 1.0.0 anything can still change.

Releases are made from git tags (`v0.2.0`). Builds in between are dev builds like
`0.2.1-dev.3+1a2b3c4`.

Every change goes into `main` through a pull request.

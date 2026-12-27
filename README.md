# The Last Council

The Last Council is a Chronicle companion for political council play: players negotiate, deliberate, and resolve succession through a shared in-game council.

- Minecraft 1.21.1 and 1.21.10, Fabric Loader 0.19.5, Java 21. Fabric API is pinned separately for each target.
- Version: `0.4.2` with Core `0.4.2`.
- Source: `src/main` (common/server), `src/client` (client-only), tests under `src/test`.
- Build: `./gradlew build` or Windows `./gradlew.bat build`.
- Optional helper: `.\dev.ps1 -Task build -Offline`.

Fresh checkout: clone [Chronicle Core](https://github.com/Blunthorn-Modding/Chronicles) beside this repository, run `cd ../Chronicle; .\gradlew.bat publishMavenJavaPublicationToWorkspaceRepository`, then return here and run `.\gradlew.bat build`. For a hosted artifact, configure `-Pchronicle_maven_url`; no hosted artifact is assumed.

Requires separately installed Core `io.github.chronicle:chronicle_core-mc<minecraft>:0.4.2`; Core is not bundled. Install the matching Core version on clients and servers. The dependency is intentionally pinned and upgrades require explicit compatibility verification. See [`docs/README.md`](docs/README.md) and [`docs/MIGRATION.md`](docs/MIGRATION.md).

New Council maps register ordinary respawn with a permanent-death rule for fatal banquet poisoning. The game master can edit this rule in Chronicle's Death page. A changed outcome that allows return clears the fatal illness, while previously excluded characters retain their recorded outcomes.

[Chronicle Core](https://github.com/Blunthorn-Modding/Chronicles) · [The Quiet Below](https://github.com/Blunthorn-Modding/Chronicles-The-Quite-Below) · [Journey](https://github.com/Blunthorn-Modding/Chronicles-Journey)

The assigned Chancellor can use **Countdown** beside Close in Council proceedings or press **U** to open the shared timer controls. See [the countdown design](docs/work-packages/last-council/CHANCELLOR_COUNTDOWN_UI.md).

[Automated releases](docs/AUTOMATED_RELEASES.md): publish this mod independently for both Minecraft targets. [Release-note guidelines](docs/RELEASE_NOTES.md).

[Contribution workflow](CONTRIBUTING.md): use pull requests into `main` and delete merged branches.

[Installing multiple companions](docs/SCENARIO_SELECTION.md): select the campaign before creating its world.

[Release changelog](docs/releases/0.4.2/CHANGELOG.md) and [Modrinth upload guide](docs/releases/0.4.2/PUBLISHING.md).

## Multi-version development

Both Minecraft targets live in this repository. `src/` holds shared source and the 1.21.10 baseline. `versions/1.21.1/src/` overrides only files that require older Minecraft/Fabric APIs; `versions/<minecraft>/gradle.properties` pins target dependencies. `gradle/minecraft.gradle` configures both Loom subprojects. Mod versions are declared once in root `gradle.properties` and stay the same between Minecraft releases.

- `./gradlew build`: build and test both targets.
- `./gradlew :1.21.1:build`: build and test Minecraft 1.21.1.
- `./gradlew :1.21.10:build`: build and test Minecraft 1.21.10.
- `./gradlew buildAndCollect`: collect Minecraft-qualified release and source jars in `build/libs`.
- Core only: `./gradlew publishMavenJavaPublicationToWorkspaceRepository` stages both matching Maven artifacts; `:1.21.1:publishMavenJavaPublicationToWorkspaceRepository` stages one.

Companions resolve `io.github.chronicle:chronicle_core-mc<minecraft>:0.4.2` from the staged repository. Install matching Minecraft targets for Core and every companion. Existing 1.21.10 release jars and their staged artifact remain available.

Use a fresh 1.21.1 world or a verified 1.21.1 backup. Minecraft 1.21.10 worlds are not a supported downgrade path. See [multi-version architecture](docs/MULTIVERSION.md).

[Minecraft 1.21.1 release notes](docs/releases/0.4.2/mc-1.21.1/CHANGELOG.md) and [upload settings](docs/releases/0.4.2/mc-1.21.1/PUBLISHING.md).

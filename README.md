# The Last Council

The Last Council is a Chronicle companion for political council play: players negotiate, deliberate, and resolve succession through a shared in-game council.

- Minecraft 1.21.10, Fabric Loader 0.19.5, Fabric API 0.138.4+1.21.10, Java 21.
- Version: `0.4.1` with Core `0.4.1`.
- Source: `src/main` (common/server), `src/client` (client-only), tests under `src/test`.
- Build: `./gradlew build` or Windows `./gradlew.bat build`.
- Optional helper: `.\dev.ps1 -Task build -Offline`.

Fresh checkout: clone [Chronicle Core](https://github.com/Blunthorn-Modding/Chronicles) beside this repository, run `cd ../Chronicle; .\gradlew.bat publishMavenJavaPublicationToWorkspaceRepository`, then return here and run `.\gradlew.bat build`. For a hosted artifact, configure `-Pchronicle_maven_url`; no hosted artifact is assumed.

Requires separately installed Core `io.github.chronicle:chronicle_core:0.4.1`; Core is not bundled. Install the matching Core version on clients and servers. The dependency is intentionally pinned and upgrades require explicit compatibility verification. See [`docs/README.md`](docs/README.md) and [`docs/MIGRATION.md`](docs/MIGRATION.md).

New Council maps register ordinary respawn with a permanent-death rule for fatal banquet poisoning. The game master can edit this rule in Chronicle's Death page. A changed outcome that allows return clears the fatal illness, while previously excluded characters retain their recorded outcomes.

[Chronicle Core](https://github.com/Blunthorn-Modding/Chronicles) · [The Quiet Below](https://github.com/Blunthorn-Modding/Chronicles-The-Quite-Below) · [Journey](https://github.com/Blunthorn-Modding/Chronicles-Journey)

The assigned Chancellor can use **Countdown** beside Close in Council proceedings or press **U** to open the shared timer controls. See [the countdown design](docs/work-packages/last-council/CHANCELLOR_COUNTDOWN_UI.md).

[Contribution workflow](CONTRIBUTING.md): use pull requests into `main` and delete merged branches.

[Installing multiple companions](docs/SCENARIO_SELECTION.md): select the campaign before creating its world.

[Release changelog](docs/releases/0.4.1/CHANGELOG.md) and [Modrinth upload guide](docs/releases/0.4.1/PUBLISHING.md).

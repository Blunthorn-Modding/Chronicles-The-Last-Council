# The Last Council 0.4.0

For Minecraft Java 1.21.10 and Fabric. This is a beta release.

## Changes since public 0.3.0

- Require exactly Chronicle Core 0.4.0 on the server and every client. Install the matching Core release alongside this jar; Core is not bundled.
- Register Council setup controls only when Council mechanics are selected, allowing other Chronicle companions to be installed without exhausting Core's setup-tool registry.
- Deliver Council from its independent source repository, including common/client sources and a source-tracking check for reproducible checkouts.
- Synchronize installation, migration and verification documentation with the Core 0.4.0 baseline.
- Replace the temporary migration version suffix with the normal 0.4.0 compatibility release number.

The existing House papers, preparation, motions, ballots, succession, treaties, conflicts, rebellion, optional banquet and Event systems remain the campaign's gameplay foundation. This release does not add the deferred Chancellor countdown.

## Installation and review status

Requires Chronicle Core 0.4.0, Fabric API, Fabric Loader 0.19.5+ and Java 21+. The tested Fabric API is 0.138.4+1.21.10. Simple Voice Chat is optional for configured Voice rooms.

The current systems have automated/native development coverage and compatibility checks. A palace-map group rehearsal, live microphone/remote voice checks, final content/pacing and representative-load review remain outstanding. Back up the entire campaign save and configuration before upgrading; do not reset issued papers or journals to upgrade.

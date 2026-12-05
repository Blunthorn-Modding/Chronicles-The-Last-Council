# Chronicle Core 0.3.3

Built for Minecraft 1.21.10 with Fabric. Requires Fabric API.

- A player’s saved character name now appears above their head and in regular chat. Name changes update for connected players as soon as the card is saved.
- Players seated with Sit by bl4ckscor3 stay in their Voice room when the chair is inside the Region. Scenarios can use the same seat-aware Region check for activities such as voting.
- Scenario mods can check whether their setup is ready before play starts. The Session editor and `/chronicle session start` both show the scenario’s reason if it needs more setup.

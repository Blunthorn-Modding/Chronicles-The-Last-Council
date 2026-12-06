# Selecting a scenario

If several companion mods are installed, choose the scenario before creating
the world. For Last Council, create `config/chronicle/scenario-selection.json`:

```json
{"schema":1,"scenarioId":"last_council:scenario"}
```

The saved world retains this identity. Core rejects a conflicting selection
instead of changing an existing world into another campaign.

Only the selected scenario's setup controls are registered. Last Council's
source catalogue remains available when Council mechanics are active, including
custom profiles that select those mechanics. Inactive companions do not consume
Core's bounded setup-tool registry. This fixes multi-mod startup without raising
Core's limits or changing its compatibility version.

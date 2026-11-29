# MultiTiers

A client-side Fabric mod that shows Minecraft PvP tiers from seven tier lists, on nametags, in the tab list and in a
glass-style menu.

**Lists:** MCTiers, PvPTiers, SubTiers, MCPVP, PVPHQ, TierTests and Mace Submodes.

## Features

- **Nametags and tab list** with each player's tiers, switching to the kit they're using when it can be detected.
- **`/tiers`**: your tiers on every list, best first, with titles, points and your skin posing for your title.
- **`/tiers <player>`**: the same for anyone.
- **Opponent card**: when a duel starts, a small card shows their tier in the current kit against yours. It leaves on
  the first hit.
- **Points planner**: which test in each kit would add the most points.
- **PVPHQ progress**: how close each kit is to its next tier, including promotion and defense series.
- **Share**: copies your tiers as text and saves them as an image in your `screenshots` folder.
- **Tier predictor**: a guess at where older tiers might be now. It is an estimate, not anything official.

Everything can be turned on or off under **Settings** in the `/tiers` menu.

## Requirements

- Minecraft 1.21.11
- Fabric Loader 0.17 or newer
- Fabric API
- Java 21

## What it sends over the network

To look tiers up, the mod sends the **ids or names of players you see or search for** to the tier lists you have
enabled: `mctiers.net`, `pvptiers.com`, `subtiers.net`, `mcpvp.com`, `pvphq.com`, `api.tiertests.com` and
`msm.macepvp.site`. Finding a player by name or skin also uses Mojang's services, and may fall back to `playerdb.co`.

Answers are cached for up to an hour in memory. The last good answer is also kept for a week in
`config/multitiers-cache`, for when a list is unreachable. Requests are spaced out, and the mod backs off when a site
says it is busy.

## How points are counted

Worked out from each site's own totals (November 2026), as most don't publish the rule:

| List | What scores |
| --- | --- |
| MCTiers, SubTiers, PvPTiers | Peak tier (PvPTiers uses slightly different values) |
| Mace Submodes | The better of current and peak |
| PVPHQ, TierTests | Current tier |
| MCPVP | Your best nine kits |

## Building

```
./gradlew build
```

The jar is written to `build/libs`. The build also runs the tests.

## License

GPL 3.0, see [LICENSE](LICENSE). The repository also carries TierTagger's notice under the Mozilla Public License 2.0,
see [LICENSE-TierTagger-MPL](LICENSE-TierTagger-MPL). The Inter font is under the SIL Open Font License, see
[OFL.txt](src/main/resources/assets/multitiers/fonts/OFL.txt).

MultiTiers is not affiliated with Mojang, Microsoft or any of the tier lists.

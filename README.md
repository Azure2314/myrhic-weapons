# ElementalMythics (Paper 1.21.11)

A server-side Java plugin for three unique mythic weapons. The plugin uses Paper's item-model component for the custom artwork; players do **not** need a client mod. The optional resource pack is required to see the custom weapon textures.

## Build with GitHub Actions

1. Create a new GitHub repository.
2. Upload/push the contents of this folder to the repository root.
3. Open **Actions** and allow the workflow to run (or choose **Build ElementalMythics** → **Run workflow**).
4. Open the completed workflow run and download the artifact named `ElementalMythics-<commit>`.
5. The artifact contains `ElementalMythics.jar` and `ElementalMythics-ResourcePack.zip`.

The workflow builds on Java 21 and uses Paper's published `1.21.11-R0.1-SNAPSHOT` API. Creating a Git tag such as `v1.0.0` also attaches both files to a GitHub Release.

## Install

1. Make sure the server is **Paper 1.21.11** and runs **Java 21**.
2. Put `ElementalMythics.jar` in the server's `plugins/` folder.
3. Start the server once. The plugin creates `plugins/ElementalMythics/config.yml` and `data.yml`.
4. Stop the server before editing the config, then start it again or run `/frostmourne reload`.
5. Upload `ElementalMythics-ResourcePack.zip` to a direct-download HTTPS host. Put that URL in `server.properties`:

   ```properties
   resource-pack=https://your-host.example/ElementalMythics-ResourcePack.zip
   require-resource-pack=true
   ```

   Replace the example URL with your actual direct ZIP link. Restart the server. The plugin still runs without the pack, but the custom item models will not render correctly. Keep `require-resource-pack=true` so players receive the matching artwork.

## Controls

| Weapon | Input | Effect |
|---|---|---|
| Frostmourne | F (swap offhand) | Frost Aura: 5-block snowstorm, Slowness II, Weakness I, Blindness |
| Frostmourne | Shift + F | Summon 5 Frost Guardians for 10 seconds; grants Speed III |
| Infernal Axe | Right-click | Infernal Circle: fixed 6-block circle of Nether terrain for 5.5 seconds |
| Infernal Axe | Shift + right-click | Ember Dash: 5 blocks; passes through cobwebs; hits deal 5 damage (2.5 hearts) |
| Frost Mace | Right-click | Gale Dash: up to 11 blocks; two uses before its 100-second cooldown |
| Frost Mace | Shift + right-click | Arms Igloo Slam; the next falling smash against an enemy player raises the 10-second igloo |

Frostmourne's F key is implemented through the vanilla offhand-swap event. The axe and mace use right-click and Shift + right-click because their prompt did not specify a button.

## Weapon effects

### Frostmourne

- Frozen Touch: enemy players are rooted/slowed for 3 seconds; 35-second per-attacker cooldown.
- Frost Aura: 5-second snowstorm aura, 5-block range, configurable effects and 45-second cooldown.
- Frozen Guardians: 5 invulnerable, non-collidable Snow Golems target the nearest non-trusted players in range, throw snowballs that apply Frostbite, and despawn after 10 seconds. Guardian snowballs cannot affect their owner or trusted players.
- Frostbite: 5 seconds of Slowness IV; jumping is blocked, while slow movement remains possible.
- Speed I is continuously maintained while Frostmourne is anywhere in the holder's inventory.

### Infernal Axe

- Wither Touch: Wither I for 2.5 seconds; 20-second cooldown.
- Fire passive: Fire Resistance is maintained while the axe is in the inventory. Being on fire or touching fire-like blocks grants Regeneration I; touching lava grants Regeneration II and Strength II.
- Infernal Circle: the ground in a fixed 6-block circle is temporarily changed to a mix of Nether blocks. Enemy-placed water and water flowing into the circle are converted to lava. The captured block data is restored when the 5.5-second effect ends.
- Ember Dash: 5-block dash. Cobwebs and bubble columns do not stop the dash. A player hit by the dash takes 5 damage (2.5 hearts). Cooldown: 80 seconds.

### Frost Mace

- Spiky Traps passive: land 3 player hits to charge it; the next player hit applies Slowness III for 3 seconds. Cooldown: 40 seconds after triggering.
- Gale Dash: 11-block directional dash, two charges, then a 100-second recharge cooldown. Snow particles show the path.
- Igloo Slam: Shift + right-click arms the next falling smash against an enemy player. Density II is temporarily replaced with Breach II. Both players are enclosed in a snow/ice igloo for 10 seconds and receive Resistance II. The igloo blocks are protected from breaking/explosions and are restored when the effect ends; Density II is then restored.
- Speed I is continuously maintained while the mace is anywhere in the holder's inventory.

## Enchantments

- Frostmourne: Sharpness V, Looting III, Knockback II, Sweeping Edge III, Unbreaking III, Mending I; no Fire Aspect.
- Infernal Axe: Sharpness V, Efficiency V, Looting III, Fortune III, Fire Aspect II, Unbreaking III, Mending I.
- Frost Mace: Density II and Wind Burst I. During Igloo Slam, Density II is temporarily swapped to Breach II and restored when the trap ends.

## Commands

| Command | Permission | Purpose |
|---|---|---|
| `/frostmourne give <player>` | `elementalmythics.command.give` (op) | Admin grant of the unique Frostmourne; this bypasses the crafting ritual |
| `/frostmourne reload` | `elementalmythics.command.reload` (op) | Reload config and re-register recipes |
| `/frostmourne recipe` | none | Open the recipe menu |
| `/recipes` | none | Open the recipe menu for all three weapons |
| `/editrecipe <frostmourne\|infernal_axe\|frost_mace>` | `elementalmythics.recipe.edit` (op) | Open the in-game 3x3 recipe editor |
| `/trust <player>` | none | Prevent your mythic abilities from affecting that player |
| `/untrust <player>` | none | Remove a trusted player |
| `/trustlist` | none | List your trusted players |
| `/wielders` | `elementalmythics.command.wielders` (default true) | Show online holders and registered owners |

The recipe editor writes the new pattern/materials to `config.yml` and immediately re-registers that recipe. Each occupied grid cell consumes one item.

## Ritual and unique-weapon rules

- Craft in a normal crafting table using the configured recipe.
- Starting a ritual consumes the ingredients and starts a 20-minute timer.
- The crafter must remain in the exact same block. Moving or disconnecting cancels the ritual and refunds the ingredients. A graceful plugin/server shutdown also refunds unfinished rituals.
- Only one of each mythic weapon can be claimed per server. The claim is persisted in `plugins/ElementalMythics/data.yml`; losing or destroying the weapon does not automatically free the claim.
- Cooldown end timestamps, charge counters, trust lists, and claims are persisted in `data.yml`.

## Configuration

`config.yml` contains weapon display names/lore, all passive and ability durations/cooldowns/ranges/effects, the Frostbite tuning, the ritual duration, and each shaped recipe. The in-game editor is the easiest way to change a recipe. Restart or use `/frostmourne reload` after editing other values.

## Notes

- The plugin is server-side; the resource pack only changes the appearance of the three items.
- Snow Golems are made invulnerable and non-collidable, their incoming damage and Paper knockback events are cancelled, and their targets are filtered against owner/trust lists.
- Active terrain snapshots, scheduled tasks, temporary status effects, golems, dash tasks, and igloo blocks are cleaned up on normal plugin shutdown.
- The 20-minute crafting timer is intentionally configured as a real timer. For quick testing, temporarily set `ritual.duration-seconds` to a smaller number in `config.yml`.

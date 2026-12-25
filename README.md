# Needy CratesCore

A fully standalone crate plugin for Paper 1.21.x. **No SMP core, EssentialsX, economy plugin or permission plugin required.**
Vault is an optional soft-dependency (only used for money rewards), detected via reflection at runtime.

## Build

Requires JDK 21 and Gradle 8+ (run `gradle wrapper` once if you want a wrapper).

    gradle build          # -> build/libs/NeedyCratesCore-1.0.0.jar

Drop the jar into `plugins/`. Paper's bundled SQLite/MySQL JDBC drivers are used, nothing is shaded.

## Commands (alias: /crate, /ncc)

| Command | Description | Permission |
|---|---|---|
| `/crates` | Crate browser GUI | needycrates.use |
| `/crates preview <crate> [player]` | Reward preview GUI | needycrates.preview (admin for others) |
| `/crates stats [player]` | Opens + key balances | needycrates.use / needycrates.stats.others |
| `/crates givekey <player\|all> <crate> [amount] [physical\|virtual]` | Give keys | needycrates.admin |
| `/crates give <player> <crate> [amount]` | Grant rolled rewards directly, no key needed | needycrates.admin |
| `/crates create <id> [display name]` | New crate | needycrates.admin |
| `/crates delete <id> [confirm]` | Delete crate | needycrates.admin |
| `/crates setlocation <crate>` / `removelocation` | Bind / unbind the block you look at | needycrates.admin |
| `/crates editor [crate]` | Management GUI / reward editor | needycrates.admin |
| `/crates reload` | Reload config.yml + crates.yml | needycrates.admin |

Using crates: right-click a crate block with a key (physical keys first, then virtual). Left-click previews rewards.
Shift-right-click opens up to `multi-open` crates at once (no animation) where configured.

## Features

- Unlimited crates (`crates.yml` or the in-game editor), any number of locations per crate
- Physical keys (NBT-tagged, unique token each) and optional virtual keys (global switch + per-crate switch)
- Animations: `ROULETTE`, `SHUFFLE`, `SPIRAL`, `NONE`
- Weighted rewards; item rewards, command rewards (`[console]` default, `[player]`, `[message]`, `[broadcast]`), Vault money
- Permission rewards: `permission` (must have) and `exclude-permission` (must not have - ideal for one-time permission grants)
- Duplicate handling for `unique` rewards: `ALLOW`, `REROLL`, `COMPENSATE` (duplicate-commands / duplicate-money)
- Preview GUI (shows the real per-player chances), management GUI, reward editor GUI (weights, items, commands, permissions, flags)
- Per-player stats, global announcements, MiniMessage everywhere, every message/title/filler/nav item configurable

## Security design

- **Key duplication**: each physical key has a random token. A token is recorded forever the first time it is redeemed; copies are destroyed on sight. Keys cannot be placed as blocks.
- **Reward duplication / exploits**: keys are consumed and the reward is rolled *before* the animation starts; the animation is cosmetic. One opening per player at a time. All plugin GUIs cancel every click/drag/shift-move.
- **Disconnect / crash safety**: rolled rewards are written to a persistent pending list and removed only after delivery. Closing the GUI, quitting or server shutdown delivers instantly; anything left over is delivered on next join.
- **Reward validation**: reward commands are validated against `security.blocked-commands` at load, in the editor and again at execution. Items are validated at load. Keys used as reward items are re-minted with fresh tokens.
- **Inventory safety**: optional refusal when the inventory is full; otherwise overflow is dropped at the player's feet (owner-protected). Crate blocks are protected from breaking, explosions and pistons.

## Storage

`storage.type` = `YAML` (default), `SQLITE` or `MYSQL`. Reads come from memory, writes are persisted asynchronously.
MySQL is meant for a single server (data is cached in memory at startup).
Crate definitions always live in `crates.yml`. Note: comments in `crates.yml` are lost when the plugin re-saves after in-game edits.

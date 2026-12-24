# World change riders

Paper refuses an API teleport (`Player#teleport`, `teleportAsync`, so also `/mv teleport` and plugin portals) of a
player to another world while anything rides them: `CraftPlayer#teleport0` returns false before any event fires,
so no plugin can make room for it. SneakyCharacterManager's nameplate rides its player, so every player with a
nameplate was stuck in their world ("The teleport was rejected.").

This patch injects at the `HEAD` of `CraftPlayer#teleport0`. When the target world differs, every rider carrying the
scoreboard tag `teleport.dismount` is taken off (`Player#removePassenger`, which fires `EntityDismountEvent`). Paper's
own check then runs as before, so a player with any other rider is still refused.

The plugin that owns a tagged rider puts it back. SneakyCharacterManager tags its nameplate and remounts it a tick
after the dismount: in the new world it builds the plate again there; when the teleport was refused or cancelled it
goes back on the player where they are.

- Teleports within one world, vanilla commands (`/tp`, `/execute in`), portals and respawns don't go through this
  method and are unchanged.
- Riders without the tag are never touched. A plugin opts in by adding the tag to its rider.
- If a listener cancels the `EntityDismountEvent`, the rider stays and Paper refuses the teleport as before.

The injection uses `require = 1` and `allow = 1`. `PaperTargetTest` reads the pinned Paper classes and fails if
`teleport0` changes its signature, stops checking for riders, or is no longer what the async teleport calls.

## Server acceptance checklist

- A player whose only rider is a SneakyCharacterManager nameplate: `/mv tp <world>` and a SneakyHoldover Portals page
  trip to another world arrive, with one nameplate on the player afterwards.
- A teleport cancelled by a `PlayerTeleportEvent` listener leaves the player where they were, with their plate back.
- A player carrying an untagged rider (a cosmetic) is still refused, and keeps both riders.
- Teleports within the same world don't take the plate off.

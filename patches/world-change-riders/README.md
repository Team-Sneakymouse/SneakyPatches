# World change riders

Paper-only. A player who changes world takes everything riding them along, still mounted on arrival. On any teleport,
riders stay hidden from whoever they were hidden from.

## Behavior

Paper refuses an API teleport (`Player#teleport`, `teleportAsync`) of a player to another world while anything rides
them, before any event fires. Commands (`/tp`, `/execute in ... run tp`) and portals do let the player go, but drop
the riders in the old world. Every other vehicle takes its passengers along.

With this patch all of these ways take the riders along, as Paper does it for other vehicles. A plugin calls
`player.teleport(location)` and needs no flag, eject or remount.

- Any rider comes: displays, armor stands, mobs, other players, Citizens NPCs, each with whatever rides it in turn.
- A rider is the same to plugins afterwards: same UUID, same Bukkit object, same data, still non-persistent if it was,
  still hidden from (or shown only to) the same players. Only its entity id changes, as for every entity that changes
  world.
- A rider keeps its yaw and pitch, whichever way the player faces on arrival, and so does whatever rides it. Other
  vehicles turn their passengers with them when they change world; within a world Paper doesn't turn a player's riders
  either. A riding player keeps their own view: their client is told to turn by nothing.
- The riders are back on before `PlayerChangedWorldEvent`.
- The state after `PlayerTeleportEvent` counts. A cancelled trip leaves everything mounted, without a dismount. A
  listener that sends the player to a third world sends the riders there; one that keeps them in their world gets
  Paper's ordinary same-world teleport.
- A rider that can't come (its own teleport event is cancelled or sends it to a third world, a listener removes it or
  cancels its mount) is left where it is, off the player. The player and the other riders go on. Its own riders stay on
  it, except on a hostile mob on the way to a Peaceful world: as with any other vehicle, they arrive without it.
- A player in a vehicle gets off it and leaves it behind, as in Paper, and their riders come along. When the vehicle
  itself is teleported to another world, the player on it and their riders all go.
- A world change without riders costs one check.

A teleport within one world works as in Paper, except for hiding. Paper lets the player go into a chunk that isn't
loaded without waiting for it. The riders go with them and are out of the world until it is, for some ticks or part of
one (`EntityRemoveFromWorldEvent`, then `EntityAddToWorldEvent`). Paper then forgets `hideEntity` and `showEntity` for
them, which shows a hidden rider to everyone. With this patch nobody forgets while an entity rides a player, directly
or on top of something else. No chunk is loaded for it.

Hiding is still forgotten when an entity is removed, also when that happens while it is out of the world, and when it
leaves the world without a player, as on a chunk unload. So nothing is remembered about an entity that no longer exists.

## Events

For a player with riders A and B, in this order:

1. `PlayerTeleportEvent` for the player, with the riders still on. Cancelled: nothing else happens.
2. `EntityDismountEvent` for B, then A. Not cancellable: the player is leaving.
3. For A: `EntityTeleportEvent` (cancellable), `EntityRemoveFromWorldEvent` in the old world, `EntityAddToWorldEvent`
   in the new one. Then the same for B. There is no `EntityRemoveEvent`.
4. `EntityRemoveFromWorldEvent` and `EntityAddToWorldEvent` for the player.
5. `EntityMountEvent` for A, then B, on the player in the new world. Cancelled: that rider stays there, off the player.
6. `PlayerChangedWorldEvent` for the player, with the riders on.

Things that ride a rider go through Paper's own version of this inside step 3; their dismounts are cancellable, unless
the rider they are on is a player. A player as rider gets a `PlayerTeleportEvent` (the traveller's cause) in place of the `EntityTeleportEvent`, and their
`PlayerChangedWorldEvent` comes at the end of their own trip, before the player they ride has left.

A listener that teleports the travelling player from a rider's event in step 2 or 3 doesn't redirect the trip: it still
ends at its own destination, and riders can be dropped on the way. Redirect in step 1.

All of it happens in one tick. A plugin that puts a rider back a tick after its dismount finds it already mounted. One
that deletes its rider in the dismount event loses it, as on any other vehicle.

This differs from Paper's other vehicles in two places. The dismount can't be cancelled, so no rider is left attached
to a player in another world. And a living rider isn't first moved to a spot next to the vehicle, so it keeps its seat
and a riding player gets no extra teleport event with the cause `DISMOUNT`.

## Not covered

A player who goes on to another world while their riders are still out of the world, waiting for the chunk of a teleport
just before, leaves them behind, off the player: Paper doesn't let such an entity change world.

Respawning after death doesn't go through a teleport: Paper takes the player out of the world, which drops the riders
where the player died (`EntityDismountEvent` after `PlayerRespawnEvent`), also when they respawn in the same world.
Leaving the End through the credits is a respawn too, and drops the riders in the End.

Paper doesn't let anyone through the End's exit portal while a player who hasn't seen the credits rides them.

## Targets

- `CraftPlayer#teleport0`: its one `isVehicle()` call, the refusal, answers false.
- `ServerPlayer#teleport(TeleportTransition)`, which every way of changing world runs through: the riders leave where
  it sets `isChangingDimension`, the first thing it does once the trip to another world is certain, and mount after
  `addDuringTeleport`.
- `Entity#calculatePassengerTransition`: the game's own calculation of where a passenger goes, called for each rider
  with a relative rotation of nothing, which it passes on to the rider's own passengers.
- `ServerLevel$EntityCallbacks#onTrackingEnd`, where an entity leaves the world: its one `getPlayers()` call, the
  players who forget the entity, answers nobody for a rider that waits with its player.
- `Entity#setRemoved`: after the world was told, a rider that was still waiting is forgotten. It left the world before,
  so `onTrackingEnd` doesn't run for it.

The arrival chunk is loaded on the server thread, which waits for it (and for its generation, if nobody has been there;
`teleportAsync` loads it beforehand). It gets the game's `PLAYER_SPAWN` ticket for 20 ticks. The player's own chunk loading holds
that chunk only after two or three ticks. Until then the riders, unlike the player, would leave and re-enter the world
with it.

`PaperTargetTest` checks that the refusal is still one check that every API teleport runs through, the order of events
and steps in `ServerPlayer#teleport` around both hooks, that a listener's destination replaces the method's parameter,
that Paper still carries other vehicles' passengers this way, that a rotation is read as relative all the way, that an
entity changing world keeps its Bukkit object and stays hidden, and that hiding is forgotten in one place. A failure
after a Paper upgrade means: reread those methods before shipping.

## Server acceptance checklist

Run on 2026-12-24 on Paper 26.2 build 116 through Ignite 1.2.1, with protocol bots as players and SneakyCharacterManager
and SneakyCosmetics installed. Not yet run with a vanilla client. With two players, one watching at the destination:

- A player with a nameplate and a worn item: `/mv tp <world>`, `/execute in <dimension> run tp`, and a nether portal.
  They arrive with one of each, and nothing is left at the start.
- The same to a place nobody has loaded: a display hidden from its wearer stays hidden.
- A long teleport within the world to a place nobody has loaded, then the second player comes to look: a display hidden
  from them stays hidden, one shown only to someone else too.
- A trip that ends facing another way (`/execute in <dimension> run tp <player> <x> <y> <z> 135 30`, also `~40 ~-15`):
  the worn item sits as it did before.
- A teleport cancelled by a `PlayerTeleportEvent` listener leaves the player where they were, with everything on.
- A player riding a player comes along, and can get off afterwards.

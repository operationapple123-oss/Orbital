# Orbital (Fabric, Minecraft 1.21.11)

**Status: not yet compiled or tested in game.**

## Build the .jar
Option A, on your PC: install JDK 21 and Gradle 9.2.1, open a terminal in this folder, run `gradle build`.
The mod is `build/libs/orbital-1.0.0.jar` (not the `-sources` one).

Option B, no installs: upload the contents of this folder (including the hidden `.github` folder)
to a new GitHub repository, open the Actions tab, run "Build mod", download the `orbital-mod` artifact.

## Install
Put the jar and Fabric API (for 1.21.11) in `mods`. Requires Fabric Loader 0.18.1+.
Works in singleplayer (enable cheats) and on servers; players joining a server do not need it.

## Commands
    /orbital give <name> <type> [infinity]
    /orbital link <type> [infinity]     turn the fishing rod you hold into that type
    /orbital unlink
    /orbital infinity true|false        for the item you hold
    /orbital station set|use|delete <station>
    /orbital station list
    /oconfig                            show settings
    /oconfig set <key> <value>
    /oconfig reload
    /oconfig immortality <name> [true|false]   toggles if no value is given
    /oconfig immortality list

Everything needs operator permission except `station use` and `station list`.

## Rods: cast, then reel in. The rod breaks unless it has infinity.
| type | effect at the hook |
|---|---|
| boss | summons wardens |
| nuke | rings of TNT fall from above |
| stab | drills a shaft down to bedrock |
| railgun | kills everything along the line to the hook and around it |
| mafia | kills everything around the hook |
| thorns | repeated thorns damage |
| wolf | your wolves with Strength II, Speed II, Resistance II, Fire Resistance |
| stasis_rod | sets your Stasis Totem destination |
| null_rod | ties nearby players to your Null Totem |

## Totems: hold in either hand
| type | effect |
|---|---|
| stasis | on a lethal hit: survive and teleport to your destination (last station or stasis rod) |
| null | on a lethal hit: survive, and tied players (attackers and null rod targets) drop into the void |
| immortality | you stop at half a heart |

`/kill` and void damage always kill. Creative and spectator players are never targeted.

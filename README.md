# Lucky Orbitals (Fabric, Minecraft 1.21.11)

Press **J** in game to open a lucky-roll menu. It rolls a random Orbital+ weapon
(Stab Shots, Nuke Shot, Wolf Cannon, Railgun, Boss Cannon, Mafia Rod,
Orbital Wither Cannon, ...). Then pick:

- **Keep**: runs `/orbital give @s <type> 1 false` for you and closes the menu.
- **Reject & Reroll**: throws it away and rolls again.

Rarity odds: Common 50%, Uncommon 25%, Rare 14%, Epic 8%, Legendary 3%
(Orbital Wither Cannon is the Legendary).

## Requirements
- Minecraft Java 1.21.11, Fabric Loader 0.18+, Fabric API
- Orbital+ (https://modrinth.com/mod/orbital-plus) installed where you play
- You must be OP, or trusted with `/orbital permissions trust <you>`
  (singleplayer needs cheats enabled), because Keep runs the `/orbital give` command

This mod is client-side. Orbital+ has no public API that I could find, so it
talks to Orbital+ through its commands. On a server, Orbital+ only needs to be
on the server; this mod only needs to be on your client.

## Build
1. Install JDK 21.
2. In this folder run `gradle wrapper` once (or open it in IntelliJ), then `./gradlew build`.
3. The jar is in `build/libs/lucky-orbitals-1.0.0.jar`. Drop it into `mods/`.

## Customising
- Add/remove orbitals or change rarity: `Orbital.java`
- Roll animation length and colours: `LuckyRollScreen.java`
- Default key: `LuckyOrbitalsClient.java` (also rebindable in Controls)

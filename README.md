# Lucky Orbitals (Fabric, Minecraft 1.21.11)

Press **J** in game to open the Lucky Orbitals menu. Roll for a random
[Orbital+](https://modrinth.com/mod/orbital-plus) weapon (Stab Shots, Nuke Shot,
Stasis Rod, Orbital Wolf Cannon, Thorns Machine, Railgun, Boss Cannon, Mafia Rod,
Orbital Wither Cannon), then decide what to do with it. Spend rods you bank in
the Vault to unlock upgrades.

## How it works

The menu has two tabs: **Roll** and **Upgrades**.

### Rolling
1. Open the **Roll** tab and press **Roll!**. The card spins, then reveals your orbital.
2. Choose one of:
   - **Claim**: runs `/orbital give @s <type> 1 false` for you and closes the menu.
   - **Vault**: banks the rod instead of giving it to you. Banked rods pay for upgrades.
   - **Reroll**: throws the roll away and rolls again.
3. You get **3 rerolls** per roll. After the last one, the final roll is gifted to you
   no matter what: the Reroll and Vault buttons disappear, and it is claimed
   automatically a moment after the reveal (closing the menu doesn't skip it).
4. Closing and reopening the menu with J keeps your current roll and reroll count.

### Rarity and cutscenes
Odds: Common 50%, Uncommon 25%, Rare 14%, Epic 8%, Legendary 3%
(Orbital Wither Cannon is the Legendary).

Rare, Epic and Legendary rolls get their own reveal cutscene and sounds:
- **Rare**: blue expanding rings.
- **Epic**: purple beams, a dark vignette and a screen shake.
- **Legendary**: the screen darkens, a gold light beam rises with sparkles, then a flash and thunder.

### Upgrades
Open the **Upgrades** tab and spend rods from your Vault.

| Upgrade | Needs | Cost | Effect |
|---|---|---|---|
| Roll Speed I | none | 2 Stab, 1 Nuke | Faster spins and cutscenes |
| Roll Speed II | Roll Speed I | 2 Wolf, 1 Thorns | Even faster |
| Roll Speed III | Roll Speed II | 1 Railgun, 2 Stasis | Fastest |
| Two Rolls at Once | Roll Speed I | 2 Mafia, 1 Boss, 1 Wither | 2 cards per roll (both are yours) and 6 rerolls instead of 3 |

With Two Rolls at Once, one Claim or Vault press applies to both cards, a reroll
re-rolls both cards and counts as two uses with two cards, and it does lowest rarity to the best being last.

Upgrades and the Vault are **session-only**: they reset when you close the game.

## Requirements
- Minecraft Java 1.21.11, Fabric Loader 0.18+, Fabric API
- [Orbital+](https://modrinth.com/mod/orbital-plus), installed on your client too,
  because this mod lists it as a required dependency (`orbital`)
- You must be OP, or trusted with `/orbital permissions trust <you>`
  (singleplayer needs cheats enabled), because Claim runs the `/orbital give` command

This mod is client-side. Orbital+ has no public API that I could find, so it talks
to Orbital+ through its commands. If the `/orbital` command isn't available, the
mod tells you in chat instead of giving anything.

### Hosting with e4all / e4mc
It works when you host your own world with e4all: turn on **Allow Cheats** when you
open to LAN. Friends can join without installing anything, but only players who
install this mod (and Orbital+) get the menu, and they need permission from you
(`/orbital permissions trust <name>` or OP).

## Build
1. Install JDK 21.
2. In this folder run `gradle wrapper` once (or open it in IntelliJ), then `./gradlew build`.
3. The jar is in `build/libs/lucky-orbitals-3.0.0.jar`. Drop it into `mods/`.

## Download
Grab the latest jar from the [Releases](../../releases) page, then put it in your
`mods` folder along with Fabric API and Orbital+. You don't need to build anything. But you can if you want.

## Customising
- Add/remove orbitals or change rarity: `Orbital.java`
- Cutscene looks and lengths: `Cutscenes.java`
- Roll screen layout and colours: `LuckyRollScreen.java`
- Upgrade names, costs and requirements: `Upgrade.java`
- Roll speed factors, reroll counts and the Vault: `Progress.java`
- Default key: `LuckyOrbitalsClient.java` (also rebindable in Controls)

Not affiliated with Orbital+, Mojang or Microsoft.

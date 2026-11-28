package com.luckyorbitals;

/**
 * Roll progress that survives closing the menu, so closing and reopening
 * with J can't be used to dodge a bad roll or get free rerolls.
 */
public final class RollState {
	/** The orbitals currently on offer (1 or 2), or null when no roll is in progress. */
	public static Orbital[] current;
	/** How many rerolls have been used. */
	public static int rejects;
	/** Rerolls allowed for this roll (fixed when the roll starts). */
	public static int maxRejects = 3;
	/** True once the last reroll is used: the current roll is gifted no matter what. */
	public static boolean forced;
	/** True once the current roll's animation/cutscene has fully played. */
	public static boolean revealed;

	private RollState() {}

	/** Starts a fresh roll using the player's current upgrades. */
	public static void begin() {
		maxRejects = Progress.maxRejects();
		rejects = 0;
		forced = false;
		revealed = false;
		current = rollAll(Progress.slots());
	}

	public static void rerollAll() {
		current = rollAll(current.length);
	}

	private static Orbital[] rollAll(int n) {
		Orbital[] result = new Orbital[n];
		for (int i = 0; i < n; i++) result[i] = Orbital.roll();
		return result;
	}

	public static int rerollsLeft() {
		return maxRejects - rejects;
	}

	/** Highest rarity among the current cards (decides which cutscene plays). */
	public static Orbital.Rarity topRarity() {
		Orbital.Rarity best = Orbital.Rarity.COMMON;
		if (current != null) {
			for (Orbital o : current) {
				if (o.rarity.ordinal() > best.ordinal()) best = o.rarity;
			}
		}
		return best;
	}

	public static void reset() {
		current = null;
		rejects = 0;
		maxRejects = 3;
		forced = false;
		revealed = false;
	}
}

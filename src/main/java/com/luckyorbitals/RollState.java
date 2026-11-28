package com.luckyorbitals;

/**
 * Roll progress that survives closing the menu, so closing and reopening
 * with J can't be used to dodge a bad roll or get free rerolls.
 */
public final class RollState {
	public static final int MAX_REJECTS = 3;

	/** The orbital currently on offer, or null when no roll is in progress. */
	public static Orbital current;
	/** How many rerolls have been used (0..MAX_REJECTS). */
	public static int rejects;
	/** True once the last reroll is used: the current roll is gifted no matter what. */
	public static boolean forced;
	/** True once the current roll's animation/cutscene has fully played. */
	public static boolean revealed;

	private RollState() {}

	public static int rerollsLeft() {
		return MAX_REJECTS - rejects;
	}

	public static void reset() {
		current = null;
		rejects = 0;
		forced = false;
		revealed = false;
	}
}

package com.luckyorbitals;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;

/**
 * Session-only progress: the Vault and owned upgrades. Everything here resets
 * when the game is closed (nothing is saved to disk).
 */
public final class Progress {
	private static final EnumMap<Orbital, Integer> VAULT = new EnumMap<>(Orbital.class);
	private static final EnumSet<Upgrade> OWNED = EnumSet.noneOf(Upgrade.class);

	private static final double[] SPIN_FACTORS = {1.0, 0.7, 0.45, 0.2};
	private static final double[] CUTSCENE_FACTORS = {1.0, 0.8, 0.55, 0.3};

	private Progress() {}

	// ---- vault ----

	public static int vaultCount(Orbital o) {
		return VAULT.getOrDefault(o, 0);
	}

	public static void bank(Orbital o) {
		VAULT.merge(o, 1, Integer::sum);
	}

	public static String vaultSummary() {
		StringBuilder sb = new StringBuilder();
		for (Orbital o : Orbital.values()) {
			int n = vaultCount(o);
			if (n > 0) {
				if (sb.length() > 0) sb.append(", ");
				sb.append(n).append(' ').append(shortName(o));
			}
		}
		return sb.length() == 0 ? "empty" : sb.toString();
	}

	public static String shortName(Orbital o) {
		return switch (o) {
			case STAB -> "Stab";
			case NUKE -> "Nuke";
			case STASIS -> "Stasis";
			case WOLF -> "Wolf";
			case THORNS -> "Thorns";
			case RAILGUN -> "Railgun";
			case BOSS -> "Boss";
			case MAFIA -> "Mafia";
			case WITHER -> "Wither";
		};
	}

	// ---- upgrades ----

	public static boolean owns(Upgrade u) {
		return OWNED.contains(u);
	}

	public static boolean unlocked(Upgrade u) {
		return u.requires == null || owns(u.requires);
	}

	public static boolean canAfford(Upgrade u) {
		for (Map.Entry<Orbital, Integer> e : u.cost.entrySet()) {
			if (vaultCount(e.getKey()) < e.getValue()) return false;
		}
		return true;
	}

	public static boolean canBuy(Upgrade u) {
		return !owns(u) && unlocked(u) && canAfford(u);
	}

	public static boolean buy(Upgrade u) {
		if (!canBuy(u)) return false;
		for (Map.Entry<Orbital, Integer> e : u.cost.entrySet()) {
			VAULT.merge(e.getKey(), -e.getValue(), Integer::sum);
		}
		OWNED.add(u);
		return true;
	}

	// ---- effects ----

	public static int speedLevel() {
		int level = 0;
		if (owns(Upgrade.SPEED_1)) level++;
		if (owns(Upgrade.SPEED_2)) level++;
		if (owns(Upgrade.SPEED_3)) level++;
		return level;
	}

	public static double spinFactor() {
		return SPIN_FACTORS[speedLevel()];
	}

	public static double cutsceneFactor() {
		return CUTSCENE_FACTORS[speedLevel()];
	}

	public static boolean hasDoubleRoll() {
		return owns(Upgrade.DOUBLE_ROLL);
	}

	/** Cards shown per roll. */
	public static int slots() {
		return hasDoubleRoll() ? 2 : 1;
	}

	/** Rerolls allowed per roll set. */
	public static int maxRejects() {
		return hasDoubleRoll() ? 6 : 3;
	}
}

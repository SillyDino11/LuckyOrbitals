package com.luckyorbitals;

import java.util.List;
import java.util.Random;

/**
 * The roll pool. {@code type} is the exact type string Orbital+ expects in
 * "/orbital give <targets> <type> <amount> <infinite>".
 */
public enum Orbital {
	STAB("stab", "Stab Shots", "Drops a column of TNT from sky to bedrock.", Rarity.COMMON),
	NUKE("nuke", "Nuke Shot", "Ringed orbital TNT bombardment.", Rarity.COMMON),
	STASIS("stasis", "Stasis Rod", "Teleports you to coordinates saved on the rod.", Rarity.COMMON),
	WOLF("wolf", "Orbital Wolf Cannon", "Summons a pack of wolves on target.", Rarity.UNCOMMON),
	THORNS("thorns", "Thorns Machine", "Continuous thorns damage on linked players.", Rarity.UNCOMMON),
	RAILGUN("railgun", "Railgun", "High-velocity arrows that one-shot anything.", Rarity.RARE),
	BOSS("boss", "Boss Cannon", "Summons Wardens, Withers or Creakings.", Rarity.EPIC),
	MAFIA("mafia", "Mafia Rod", "Hook a player and send them to the void.", Rarity.EPIC),
	WITHER("wither", "Orbital Wither Cannon", "A skull storm straight from the Unstable SMP.", Rarity.LEGENDARY);

	public final String type;
	public final String displayName;
	public final String description;
	public final Rarity rarity;

	Orbital(String type, String displayName, String description, Rarity rarity) {
		this.type = type;
		this.displayName = displayName;
		this.description = description;
		this.rarity = rarity;
	}

	public String giveCommand() {
		return "orbital give @s " + type + " 1 false";
	}

	public enum Rarity {
		COMMON("Common", 50, 0xFFB0B8C4),
		UNCOMMON("Uncommon", 25, 0xFF5EE08A),
		RARE("Rare", 14, 0xFF4DA3FF),
		EPIC("Epic", 8, 0xFFB26BFF),
		LEGENDARY("Legendary", 3, 0xFFFFB02E);

		public final String label;
		public final int weight;
		public final int color;

		Rarity(String label, int weight, int color) {
			this.label = label;
			this.weight = weight;
			this.color = color;
		}
	}

	private static final Random RANDOM = new Random();

	/** Weighted random pick: each orbital's weight is its rarity weight split among its rarity tier. */
	public static Orbital roll() {
		List<Orbital> all = List.of(values());
		double total = 0;
		for (Orbital o : all) total += o.weightValue(all);
		double r = RANDOM.nextDouble() * total;
		for (Orbital o : all) {
			r -= o.weightValue(all);
			if (r <= 0) return o;
		}
		return all.get(all.size() - 1);
	}

	/** Any orbital, uniformly, used only for the slot-machine spin animation. */
	public static Orbital randomForSpin() {
		Orbital[] v = values();
		return v[RANDOM.nextInt(v.length)];
	}

	private double weightValue(List<Orbital> all) {
		long sameTier = all.stream().filter(o -> o.rarity == rarity).count();
		return (double) rarity.weight / sameTier;
	}
}

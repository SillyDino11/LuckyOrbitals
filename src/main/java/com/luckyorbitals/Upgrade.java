package com.luckyorbitals;

import java.util.LinkedHashMap;
import java.util.Map;

/** The upgrade tree. Costs are paid with rods banked in the Vault. */
public enum Upgrade {
	SPEED_1("Roll Speed I", "Faster spins and cutscenes.", null,
		cost(Orbital.STAB, 2, Orbital.NUKE, 1)),
	SPEED_2("Roll Speed II", "Even faster rolls.", SPEED_1,
		cost(Orbital.WOLF, 2, Orbital.THORNS, 1)),
	SPEED_3("Roll Speed III", "Lightning-fast rolls.", SPEED_2,
		cost(Orbital.RAILGUN, 1, Orbital.STASIS, 2)),
	DOUBLE_ROLL("Two Rolls at Once", "2 cards per roll, both yours. 6 rerolls.", SPEED_1,
		cost(Orbital.MAFIA, 2, Orbital.BOSS, 1, Orbital.WITHER, 1));

	public final String label;
	public final String description;
	/** Upgrade that must be owned first, or null. */
	public final Upgrade requires;
	public final Map<Orbital, Integer> cost;

	Upgrade(String label, String description, Upgrade requires, Map<Orbital, Integer> cost) {
		this.label = label;
		this.description = description;
		this.requires = requires;
		this.cost = cost;
	}

	private static Map<Orbital, Integer> cost(Object... pairs) {
		Map<Orbital, Integer> map = new LinkedHashMap<>();
		for (int i = 0; i < pairs.length; i += 2) {
			map.put((Orbital) pairs[i], (Integer) pairs[i + 1]);
		}
		return map;
	}
}

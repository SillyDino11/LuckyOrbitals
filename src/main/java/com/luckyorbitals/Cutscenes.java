package com.luckyorbitals;

import net.minecraft.client.gui.DrawContext;

/** Reveal cutscenes for Rare, Epic and Legendary rolls. Drawn with plain fills only. */
public final class Cutscenes {
	private static final int BLUE = 0x4DA3FF;
	private static final int PURPLE = 0xB26BFF;
	private static final int GOLD = 0xFFB02E;

	public static final long POST_FLASH_MS = 500;

	private Cutscenes() {}

	public static long durationMs(Orbital.Rarity r) {
		return switch (r) {
			case RARE -> 1500;
			case EPIC -> 2400;
			case LEGENDARY -> 3600;
			default -> 0;
		};
	}

	private static double flashPeak(Orbital.Rarity r) {
		return switch (r) {
			case RARE -> 90;
			case EPIC -> 170;
			case LEGENDARY -> 255;
			default -> 0;
		};
	}

	private static int argb(double alpha, int rgb) {
		int a = (int) Math.max(0, Math.min(255, alpha));
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	private static void ring(DrawContext c, int cx, int cy, int r, int th, int color) {
		if (r < th * 2) return;
		c.fill(cx - r, cy - r, cx + r, cy - r + th, color);
		c.fill(cx - r, cy + r - th, cx + r, cy + r, color);
		c.fill(cx - r, cy - r + th, cx - r + th, cy + r - th, color);
		c.fill(cx + r - th, cy - r + th, cx + r, cy + r - th, color);
	}

	/**
	 * @param p        cutscene progress 0..1
	 * @param timeMs   wall-clock ms, used for pulsing and particles
	 */
	public static void draw(DrawContext c, int w, int h, int cx, int cy, Orbital.Rarity rarity, double p, long timeMs) {
		switch (rarity) {
			case RARE -> drawRare(c, cx, cy, p);
			case EPIC -> drawEpic(c, w, h, cx, cy, p, timeMs);
			case LEGENDARY -> drawLegendary(c, w, h, cx, cy, p, timeMs);
			default -> { }
		}
		// build-up flash right before the reveal
		if (p > 0.88) {
			double a = (p - 0.88) / 0.12 * flashPeak(rarity);
			c.fill(0, 0, w, h, argb(a, 0xFFFFFF));
		}
	}

	/** White flash that fades out right after the reveal. */
	public static void drawPostFlash(DrawContext c, int w, int h, Orbital.Rarity rarity, long sinceRevealMs) {
		if (sinceRevealMs < 0 || sinceRevealMs >= POST_FLASH_MS) return;
		double a = flashPeak(rarity) * (1.0 - (double) sinceRevealMs / POST_FLASH_MS);
		if (a > 0) c.fill(0, 0, w, h, argb(a, 0xFFFFFF));
	}

	private static void drawRare(DrawContext c, int cx, int cy, double p) {
		for (int k = 0; k < 3; k++) {
			double pk = p * 1.3 - k * 0.2;
			if (pk > 0 && pk < 1) {
				ring(c, cx, cy, (int) (pk * 110), 3, argb((1 - pk) * 220, BLUE));
			}
		}
		int s = (int) (4 + p * 26);
		c.fill(cx - s, cy - s, cx + s, cy + s, argb(40 + p * 120, BLUE));
	}

	private static void drawEpic(DrawContext c, int w, int h, int cx, int cy, double p, long t) {
		int vt = 80;
		int vign = argb(p * 150, 0x2A0A4A);
		c.fill(0, 0, w, vt, vign);
		c.fill(0, h - vt, w, h, vign);
		c.fill(0, vt, vt, h - vt, vign);
		c.fill(w - vt, vt, w, h - vt, vign);

		int len = (int) (Math.min(p / 0.7, 1.0) * Math.max(w, h) * 0.5);
		c.fill(cx - len, cy - 2, cx + len, cy + 2, argb(200, PURPLE));
		c.fill(cx - 2, cy - len, cx + 2, cy + len, argb(200, PURPLE));
		for (int i = 0; i < len / 6; i++) {
			int d = i * 6;
			int col = argb(Math.max(40, 230 - i * 3), PURPLE);
			c.fill(cx + d, cy + d, cx + d + 4, cy + d + 4, col);
			c.fill(cx - d - 4, cy + d, cx - d, cy + d + 4, col);
			c.fill(cx + d, cy - d - 4, cx + d + 4, cy - d, col);
			c.fill(cx - d - 4, cy - d - 4, cx - d, cy - d, col);
		}

		for (int k = 0; k < 3; k++) {
			double pk = p * 1.2 - k * 0.25;
			if (pk > 0 && pk < 1) {
				ring(c, cx, cy, (int) (pk * 140), 4, argb((1 - pk) * 230, PURPLE));
			}
		}

		int s = (int) (6 + Math.abs(Math.sin(t / 80.0)) * 10);
		c.fill(cx - s, cy - s, cx + s, cy + s, argb(230, 0xE6D0FF));
	}

	private static void drawLegendary(DrawContext c, int w, int h, int cx, int cy, double p, long t) {
		c.fill(0, 0, w, h, argb(Math.min(p / 0.25, 1.0) * 215, 0x000000));

		double grow = Math.min(p / 0.6, 1.0);
		int half = (int) (grow * h * 0.6);
		double pulse = Math.sin(t / 60.0) * 3;
		int bw = (int) (4 + p * p * 70 + pulse);
		c.fill(cx - bw * 2, cy - half, cx + bw * 2, cy + half, argb(60, GOLD));
		c.fill(cx - bw, cy - half, cx + bw, cy + half, argb(130, GOLD));
		int core = Math.max(2, bw / 3);
		c.fill(cx - core, cy - half, cx + core, cy + half, argb(230, 0xFFF4C2));

		for (int k = 0; k < 3; k++) {
			double pk = (p - 0.45 - k * 0.12) / 0.4;
			if (pk > 0 && pk < 1) {
				ring(c, cx, cy, (int) (pk * 170), 4, argb((1 - pk) * 230, GOLD));
			}
		}

		for (int i = 0; i < 40; i++) {
			int bx = cx + ((i * 97) % 260) - 130;
			double speed = 0.12 + (i % 7) * 0.045;
			int y = (int) ((h + 20) - ((t * speed + i * 61) % (h + 40)));
			int s = 2 + (i % 3);
			int col = argb(120 + ((i * 37) % 135), (i % 2 == 0) ? 0xFFE27A : 0xFFFFFF);
			c.fill(bx, y, bx + s, y + s, col);
		}
	}
}

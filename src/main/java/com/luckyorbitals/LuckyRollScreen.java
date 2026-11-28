package com.luckyorbitals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.Random;

public class LuckyRollScreen extends Screen {
	private static final int BASE_SPIN_MS = 1300;
	private static final long FORCED_CLAIM_DELAY_MS = 1800;

	private static final int PANEL_W = 340;
	private static final int PANEL_H = 220;

	private static final int BG_DIM = 0xB0000000;
	private static final int PANEL_BG = 0xF0141821;
	private static final int PANEL_BORDER = 0xFF2A3142;
	private static final int ROW_BG = 0xFF1B202B;
	private static final int LOCKED = 0xFF4A5164;
	private static final int TEXT_MAIN = 0xFFFFFFFF;
	private static final int TEXT_MUTED = 0xFF8A93A6;
	private static final int GREEN = 0xFF5EE08A;
	private static final int RED = 0xFFFF6B6B;
	private static final int GOLD = 0xFFFFD60A;

	private final Random shakeRandom = new Random();

	/** 0 = Roll tab, 1 = Upgrades tab. */
	private int tab;
	private boolean started;

	// ---- animation timeline: spin, then one cutscene stage per card (lowest rarity first) ----
	private long rollStart;
	private long spinMs;
	private long totalMs;
	/** order[k] = index of the card revealed in stage k. */
	private final int[] order = new int[2];
	private final long[] stageDur = new long[2];
	private final boolean[] startSounded = new boolean[2];
	private final boolean[] revealSounded = new boolean[2];
	/** When each card (by card index) was revealed, or -1. */
	private final long[] cardRevealedAt = {-1, -1};
	private boolean allRevealedFired;

	private long claimAt = -1;
	private boolean missingWarned;

	private final Orbital[] spinFaces = new Orbital[2];
	private long lastFaceSwap;

	private ButtonWidget tabRollBtn;
	private ButtonWidget tabUpgBtn;
	private ButtonWidget rollBtn;
	private ButtonWidget claimBtn;
	private ButtonWidget vaultBtn;
	private ButtonWidget rejectBtn;
	private final ButtonWidget[] buyBtns = new ButtonWidget[Upgrade.values().length];

	public LuckyRollScreen() {
		super(Text.literal("Lucky Orbitals"));
	}

	@Override
	protected void init() {
		int x = (width - PANEL_W) / 2;
		int y = (height - PANEL_H) / 2;
		int by = y + PANEL_H - 34;
		int bw = (PANEL_W - 24 - 12) / 3;

		tabRollBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Roll"), b -> { tab = 0; updateButtons(); })
			.dimensions(x + 12, y + 8, 64, 16).build());
		tabUpgBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Upgrades"), b -> { tab = 1; updateButtons(); })
			.dimensions(x + 80, y + 8, 80, 16).build());

		rollBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Roll!"), b -> startSet())
			.dimensions(x + 12, by, PANEL_W - 24, 22).build());
		claimBtn = addDrawableChild(ButtonWidget.builder(Text.literal("✔ Claim"), b -> claim())
			.dimensions(x + 12, by, bw, 22).build());
		vaultBtn = addDrawableChild(ButtonWidget.builder(Text.literal("Vault"), b -> vault())
			.dimensions(x + 12 + bw + 6, by, bw, 22).build());
		rejectBtn = addDrawableChild(ButtonWidget.builder(Text.literal("↻ Reroll"), b -> reject())
			.dimensions(x + 12 + 2 * (bw + 6), by, bw, 22).build());

		Upgrade[] ups = Upgrade.values();
		for (int i = 0; i < ups.length; i++) {
			final Upgrade u = ups[i];
			int ry = y + 34 + i * 38;
			buyBtns[i] = addDrawableChild(ButtonWidget.builder(Text.literal("Buy"), b -> buy(u))
				.dimensions(x + PANEL_W - 12 - 64, ry + 6, 64, 22).build());
		}

		if (!started) {
			started = true;
			if (RollState.current != null) {
				if (RollState.revealed) {
					// reopened after the reveal already played: show it immediately, no replay
					long now = System.currentTimeMillis();
					computeTimings();
					rollStart = now - totalMs - 1;
					Arrays.fill(startSounded, true);
					Arrays.fill(revealSounded, true);
					Arrays.fill(cardRevealedAt, now - 10_000);
					allRevealedFired = true;
					if (RollState.forced) claimAt = now + 800;
				} else {
					beginAnimation();
				}
			}
		}
		updateButtons();
	}

	// ---- roll flow ----

	/** Builds the timeline: spin, then each card's own cutscene, lowest rarity first. */
	private void computeTimings() {
		final Orbital[] cur = RollState.current;
		int n = cur.length;

		Integer[] idx = new Integer[n];
		for (int i = 0; i < n; i++) idx[i] = i;
		Arrays.sort(idx, Comparator.comparingInt(i -> cur[i].rarity.ordinal()));

		spinMs = Math.max(150L, (long) (BASE_SPIN_MS * Progress.spinFactor()));
		totalMs = spinMs;
		for (int k = 0; k < n; k++) {
			order[k] = idx[k];
			stageDur[k] = (long) (Cutscenes.durationMs(cur[order[k]].rarity) * Progress.cutsceneFactor());
			totalMs += stageDur[k];
		}
	}

	private void beginAnimation() {
		computeTimings();
		rollStart = System.currentTimeMillis();
		claimAt = -1;
		allRevealedFired = false;
		Arrays.fill(startSounded, false);
		Arrays.fill(revealSounded, false);
		Arrays.fill(cardRevealedAt, -1);
		for (int i = 0; i < spinFaces.length; i++) spinFaces[i] = Orbital.randomForSpin();
		lastFaceSwap = rollStart;
	}

	private void startSet() {
		RollState.begin();
		beginAnimation();
		updateButtons();
	}

	private boolean isRevealed() {
		return RollState.current != null && System.currentTimeMillis() - rollStart >= totalMs;
	}

	/** -1 = spinning, 0..n-1 = that stage's cutscene is playing, n = everything revealed. */
	private int stageAt(long el) {
		if (el < spinMs) return -1;
		long t = el - spinMs;
		long acc = 0;
		int n = RollState.current.length;
		for (int k = 0; k < n; k++) {
			if (t < acc + stageDur[k]) return k;
			acc += stageDur[k];
		}
		return n;
	}

	private double stageProgress(long el, int stage) {
		long t = el - spinMs;
		for (int k = 0; k < stage; k++) t -= stageDur[k];
		if (stageDur[stage] <= 0) return 0;
		return Math.max(0.0, Math.min(1.0, (double) t / stageDur[stage]));
	}

	private void reject() {
		if (RollState.current == null || RollState.forced) return;
		// a reroll uses one reroll per card, so Two Rolls at Once costs 2
		int cost = RollState.current.length;
		if (RollState.rejects + cost > RollState.maxRejects) return;
		RollState.rejects += cost;
		RollState.rerollAll();
		RollState.revealed = false;
		if (RollState.rejects >= RollState.maxRejects) {
			RollState.forced = true; // last roll: gifted regardless
		}
		beginAnimation();
		updateButtons();
	}

	private void claim() {
		giveCurrent();
		close();
	}

	private void vault() {
		if (RollState.current == null || RollState.forced) return;
		StringBuilder names = new StringBuilder();
		for (Orbital o : RollState.current) {
			Progress.bank(o);
			if (names.length() > 0) names.append(", ");
			names.append(o.displayName);
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player != null) {
			mc.player.sendMessage(Text.literal("§b[Lucky Orbitals] §fBanked in your Vault: §e" + names), false);
		}
		RollState.reset();
		claimAt = -1;
		playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.7f, 1.0f);
		updateButtons();
	}

	private void buy(Upgrade u) {
		if (Progress.buy(u)) {
			playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.3f, 0.8f);
		}
		updateButtons();
	}

	/** Runs /orbital give for every current card. Returns true if the roll was consumed. */
	private boolean giveCurrent() {
		MinecraftClient mc = MinecraftClient.getInstance();
		Orbital[] cur = RollState.current;
		if (mc.player == null || cur == null) return false;

		boolean orbitalLoaded = mc.getNetworkHandler() != null
			&& mc.getNetworkHandler().getCommandDispatcher().getRoot().getChild("orbital") != null;

		if (!orbitalLoaded) {
			if (!missingWarned) {
				missingWarned = true;
				mc.player.sendMessage(Text.literal(
					"§c[Lucky Orbitals] Orbital+ commands were not found on this server/world. Is Orbital+ installed, and are you OP or trusted?"), false);
			}
			return false;
		}

		StringBuilder names = new StringBuilder();
		for (Orbital o : cur) {
			mc.player.networkHandler.sendChatCommand(o.giveCommand());
			if (names.length() > 0) names.append(", ");
			names.append(o.displayName);
		}
		mc.player.sendMessage(Text.literal("§a[Lucky Orbitals] §fYou got: §e" + names), false);
		RollState.reset();
		return true;
	}

	@Override
	public void removed() {
		// Closing the menu on the final roll can't dodge it: it is gifted regardless.
		if (RollState.forced && RollState.current != null) {
			giveCurrent();
		}
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	// ---- buttons ----

	private void updateButtons() {
		if (tabRollBtn == null || buyBtns[buyBtns.length - 1] == null) return;

		int x = (width - PANEL_W) / 2;
		int bw = (PANEL_W - 24 - 12) / 3;

		boolean onRoll = tab == 0;
		boolean active = RollState.current != null;
		boolean ready = isRevealed();
		boolean forced = active && RollState.forced;
		int n = active ? RollState.current.length : 1;

		tabRollBtn.active = tab != 0;
		tabUpgBtn.active = tab != 1;

		rollBtn.visible = onRoll && !active;
		rollBtn.active = true;

		claimBtn.visible = onRoll && active;
		claimBtn.active = ready;
		vaultBtn.visible = onRoll && active && !forced;
		vaultBtn.active = ready;
		rejectBtn.visible = onRoll && active && !forced;
		rejectBtn.active = ready && RollState.rejects + n <= RollState.maxRejects;

		claimBtn.setX(x + 12);
		if (forced) {
			claimBtn.setWidth(PANEL_W - 24);
			claimBtn.setMessage(Text.literal(n > 1 ? "✔ Claim final rolls" : "✔ Claim final roll"));
		} else {
			claimBtn.setWidth(bw);
			claimBtn.setMessage(Text.literal(n > 1 ? "✔ Claim both" : "✔ Claim"));
		}
		vaultBtn.setMessage(Text.literal(n > 1 ? "Vault both" : "Vault"));
		rejectBtn.setMessage(Text.literal("↻ Reroll (" + (active ? RollState.rerollsLeft() : 0) + ")"));

		Upgrade[] ups = Upgrade.values();
		for (int i = 0; i < ups.length; i++) {
			Upgrade u = ups[i];
			buyBtns[i].visible = tab == 1;
			String label = Progress.owns(u) ? "Owned" : (!Progress.unlocked(u) ? "Locked" : "Buy");
			buyBtns[i].setMessage(Text.literal(label));
			buyBtns[i].active = Progress.canBuy(u);
		}
	}

	// ---- sounds ----

	private void playSound(SoundEvent sound, float pitch, float volume) {
		MinecraftClient mc = MinecraftClient.getInstance();
		mc.getSoundManager().play(PositionedSoundInstance.master(sound, pitch, volume));
	}

	private void playCutsceneStartSound(Orbital.Rarity r) {
		switch (r) {
			case RARE -> playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.2f, 0.8f);
			case EPIC -> playSound(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.9f);
			case LEGENDARY -> playSound(SoundEvents.BLOCK_BEACON_ACTIVATE, 0.8f, 1.0f);
			default -> { }
		}
	}

	private void playRevealSound(Orbital.Rarity r) {
		switch (r) {
			case RARE -> playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.6f, 0.7f);
			case EPIC -> playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.9f, 1.0f);
			case LEGENDARY -> {
				playSound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 0.6f);
				playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.7f, 1.0f);
			}
			default -> { }
		}
	}

	private void onAllRevealed(long now) {
		RollState.revealed = true;
		if (RollState.forced) claimAt = now + FORCED_CLAIM_DELAY_MS;
		updateButtons();
	}

	/** Advances stage sounds and reveal state, even while the Upgrades tab is open. */
	private void advance(long now) {
		Orbital[] cur = RollState.current;
		if (cur == null) return;
		int n = cur.length;
		int stage = stageAt(now - rollStart);

		// stages before the current one are finished: reveal those cards
		int doneStages = stage < 0 ? 0 : Math.min(stage, n);
		for (int k = 0; k < doneStages; k++) {
			if (!revealSounded[k]) {
				revealSounded[k] = true;
				cardRevealedAt[order[k]] = now;
				playRevealSound(cur[order[k]].rarity);
			}
		}

		if (stage >= 0 && stage < n && !startSounded[stage]) {
			startSounded[stage] = true;
			playCutsceneStartSound(cur[order[stage]].rarity);
		}

		if (stage == n && !allRevealedFired) {
			allRevealedFired = true;
			onAllRevealed(now);
		}
	}

	// ---- rendering ----

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		long now = System.currentTimeMillis();
		advance(now);

		// forced final roll: auto-claim shortly after the reveal
		if (RollState.current != null && RollState.forced && claimAt > 0 && now >= claimAt && isRevealed()) {
			claim();
			return;
		}

		ctx.fill(0, 0, width, height, BG_DIM);

		int x = (width - PANEL_W) / 2;
		int y = (height - PANEL_H) / 2;

		ctx.fill(x - 1, y - 1, x + PANEL_W + 1, y + PANEL_H + 1, PANEL_BORDER);
		ctx.fill(x, y, x + PANEL_W, y + PANEL_H, PANEL_BG);

		String title = "LUCKY ORBITALS";
		ctx.drawTextWithShadow(textRenderer, Text.literal(title), x + PANEL_W - 12 - textRenderer.getWidth(title), y + 12, TEXT_MUTED);

		if (tab == 1) {
			ctx.fill(x, y, x + PANEL_W, y + 3, GOLD);
			drawUpgrades(ctx, x, y);
			updateButtons();
			super.render(ctx, mouseX, mouseY, delta);
			return;
		}

		drawRollTab(ctx, x, y, now);
		updateButtons();
		super.render(ctx, mouseX, mouseY, delta);
	}

	private void drawRollTab(DrawContext ctx, int x, int y, long now) {
		int cardX = x + 12;
		int cardY = y + 32;
		int cardW = PANEL_W - 24;
		int cardH = 92;
		int footerY = y + PANEL_H - 54;

		Orbital[] cur = RollState.current;

		if (cur == null) {
			ctx.fill(x, y, x + PANEL_W, y + 3, PANEL_BORDER);
			ctx.fill(cardX - 1, cardY - 1, cardX + cardW + 1, cardY + cardH + 1, PANEL_BORDER);
			ctx.fill(cardX, cardY, cardX + cardW, cardY + cardH, ROW_BG);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("No roll in progress"), width / 2, cardY + 26, TEXT_MAIN);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Press Roll! to try your luck."), width / 2, cardY + 44, TEXT_MUTED);
			ctx.drawCenteredTextWithShadow(textRenderer,
				Text.literal(Progress.slots() + " card(s) per roll  ·  " + Progress.maxRejects() + " rerolls"),
				width / 2, cardY + 62, TEXT_MUTED);
			ctx.drawCenteredTextWithShadow(textRenderer,
				Text.literal("Vault: " + trim(Progress.vaultSummary(), cardW - 20)), width / 2, footerY, TEXT_MUTED);
			return;
		}

		int n = cur.length;
		long el = now - rollStart;
		boolean spinning = el < spinMs;
		int stage = stageAt(el);
		boolean allDone = stage == n;
		Orbital.Rarity top = RollState.topRarity();

		// the card whose cutscene is playing right now (stages with no cutscene are skipped)
		int activeCard = (stage >= 0 && stage < n) ? order[stage] : -1;
		Orbital.Rarity activeRarity = activeCard >= 0 ? cur[activeCard].rarity : null;
		double p = activeCard >= 0 ? stageProgress(el, stage) : 0;

		// position of each card in the reveal order
		int[] pos = new int[n];
		for (int k = 0; k < n; k++) pos[order[k]] = k;

		if (spinning) {
			long gap = 50 + (el * 160 / spinMs);
			if (now - lastFaceSwap >= gap) {
				for (int i = 0; i < spinFaces.length; i++) spinFaces[i] = Orbital.randomForSpin();
				lastFaceSwap = now;
			}
		}

		int accent = PANEL_BORDER;
		if (activeRarity != null) accent = activeRarity.color;
		else if (allDone) accent = top.color;
		ctx.fill(x, y, x + PANEL_W, y + 3, accent);

		// small shake during Epic and Legendary cutscenes, on the card being revealed
		int sx = 0, sy = 0;
		if (activeRarity != null && p > 0.3
			&& (activeRarity == Orbital.Rarity.EPIC || activeRarity == Orbital.Rarity.LEGENDARY)) {
			int amp = activeRarity == Orbital.Rarity.LEGENDARY ? 3 : 2;
			sx = shakeRandom.nextInt(amp * 2 + 1) - amp;
			sy = shakeRandom.nextInt(amp * 2 + 1) - amp;
		}

		int gapPx = 8;
		int cw = (cardW - (n - 1) * gapPx) / n;
		int activeCenterX = width / 2;
		for (int i = 0; i < n; i++) {
			boolean isActive = i == activeCard;
			boolean revealed = !spinning && stage > pos[i];
			int shakeX = isActive ? sx : 0;
			int shakeY = isActive ? sy : 0;
			int cx0 = cardX + i * (cw + gapPx) + shakeX;
			int cy0 = cardY + shakeY;
			int mid = cx0 + cw / 2;
			if (isActive) activeCenterX = cardX + i * (cw + gapPx) + cw / 2;

			int border = PANEL_BORDER;
			if (revealed) border = cur[i].rarity.color;
			else if (isActive) border = cur[i].rarity.color;

			ctx.fill(cx0 - 1, cy0 - 1, cx0 + cw + 1, cy0 + cardH + 1, border);
			ctx.fill(cx0, cy0, cx0 + cw, cy0 + cardH, ROW_BG);

			if (spinning) {
				Orbital face = spinFaces[i];
				ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Rolling..."), mid, cy0 + 24, TEXT_MUTED);
				ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(face.displayName), mid, cy0 + 46, TEXT_MAIN);
			} else if (revealed) {
				Orbital o = cur[i];
				ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(o.rarity.label.toUpperCase()),
					mid, cy0 + 16, o.rarity.color);
				ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(o.displayName), mid, cy0 + 36, TEXT_MAIN);
				if (n == 1) {
					ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(o.description), mid, cy0 + 56, TEXT_MUTED);
				}
			} else if (isActive) {
				ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Something big is coming..."), mid, cy0 + 30, TEXT_MUTED);
				ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("? ? ?"), mid, cy0 + 50, cur[i].rarity.color);
			} else {
				ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Waiting..."), mid, cy0 + 30, TEXT_MUTED);
				ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("? ? ?"), mid, cy0 + 50, TEXT_MUTED);
			}
		}

		if (RollState.forced) {
			ctx.drawCenteredTextWithShadow(textRenderer,
				Text.literal(n > 1 ? "FINAL ROLL — both are yours!" : "FINAL ROLL — it's yours!"),
				width / 2, footerY, GOLD);
		} else {
			String footer = "Rerolls left: " + RollState.rerollsLeft() + " / " + RollState.maxRejects;
			if (n > 1) footer += "  (" + n + " per reroll)";
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(footer), width / 2, footerY, TEXT_MUTED);
		}

		// each card's own cutscene (centered on that card) and post-reveal flash,
		// drawn over the panel but under the buttons
		if (activeRarity != null) {
			Cutscenes.draw(ctx, width, height, activeCenterX, cardY + cardH / 2, activeRarity, p, now);
		}
		for (int i = 0; i < n; i++) {
			if (cardRevealedAt[i] > 0) {
				Cutscenes.drawPostFlash(ctx, width, height, cur[i].rarity, now - cardRevealedAt[i]);
			}
		}
	}

	private void drawUpgrades(DrawContext ctx, int x, int y) {
		Upgrade[] ups = Upgrade.values();
		for (int i = 0; i < ups.length; i++) {
			Upgrade u = ups[i];
			int ry = y + 34 + i * 38;
			boolean owned = Progress.owns(u);
			boolean unlocked = Progress.unlocked(u);
			int bar = owned ? GREEN : (unlocked ? GOLD : LOCKED);

			// tree connector back to the required upgrade
			if (u.requires != null) {
				int lx = (u == Upgrade.DOUBLE_ROLL) ? x + 3 : x + 7;
				int fromY = y + 34 + u.requires.ordinal() * 38 + 17;
				int toY = ry + 17;
				ctx.fill(lx, fromY, lx + 2, toY + 2, LOCKED);
				ctx.fill(lx, toY, x + 12, toY + 2, LOCKED);
			}

			ctx.fill(x + 12, ry, x + PANEL_W - 12, ry + 34, ROW_BG);
			ctx.fill(x + 12, ry, x + 15, ry + 34, bar);

			ctx.drawTextWithShadow(textRenderer, Text.literal(u.label), x + 22, ry + 4, owned ? GREEN : TEXT_MAIN);

			if (owned) {
				ctx.drawTextWithShadow(textRenderer, Text.literal("Owned"), x + 22, ry + 15, GREEN);
			} else {
				int cx = x + 22;
				ctx.drawTextWithShadow(textRenderer, Text.literal("Cost: "), cx, ry + 15, TEXT_MUTED);
				cx += textRenderer.getWidth("Cost: ");
				boolean first = true;
				for (Map.Entry<Orbital, Integer> e : u.cost.entrySet()) {
					if (!first) {
						ctx.drawTextWithShadow(textRenderer, Text.literal(", "), cx, ry + 15, TEXT_MUTED);
						cx += textRenderer.getWidth(", ");
					}
					first = false;
					String seg = e.getValue() + " " + Progress.shortName(e.getKey());
					int col = Progress.vaultCount(e.getKey()) >= e.getValue() ? GREEN : RED;
					ctx.drawTextWithShadow(textRenderer, Text.literal(seg), cx, ry + 15, col);
					cx += textRenderer.getWidth(seg);
				}
			}

			String line3 = unlocked ? u.description : "Requires: " + u.requires.label;
			ctx.drawTextWithShadow(textRenderer, Text.literal(trim(line3, PANEL_W - 24 - 10 - 64 - 8)),
				x + 22, ry + 25, unlocked ? TEXT_MUTED : RED);
		}

		ctx.drawTextWithShadow(textRenderer,
			Text.literal("Vault: " + trim(Progress.vaultSummary(), PANEL_W - 24 - textRenderer.getWidth("Vault: "))),
			x + 12, y + PANEL_H - 22, TEXT_MUTED);
	}

	private String trim(String s, int maxWidth) {
		if (textRenderer.getWidth(s) <= maxWidth) return s;
		String ell = "...";
		int w = Math.max(0, maxWidth - textRenderer.getWidth(ell));
		return textRenderer.trimToWidth(s, w) + ell;
	}
}

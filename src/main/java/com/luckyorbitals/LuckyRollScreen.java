package com.luckyorbitals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.Random;

public class LuckyRollScreen extends Screen {
	private static final int SPIN_MS = 1300;
	private static final long FORCED_CLAIM_DELAY_MS = 1800;

	private static final int PANEL_W = 260;
	private static final int PANEL_H = 170;

	private static final int BG_DIM = 0xB0000000;
	private static final int PANEL_BG = 0xF0141821;
	private static final int PANEL_BORDER = 0xFF2A3142;
	private static final int TEXT_MAIN = 0xFFFFFFFF;
	private static final int TEXT_MUTED = 0xFF8A93A6;

	private final Random shakeRandom = new Random();

	private boolean started;
	private long rollStart;
	private long cutMs;
	private boolean cutSoundPlayed;
	private long revealedAt = -1;
	private long claimAt = -1;
	private boolean missingWarned;

	private Orbital spinFace;
	private long lastFaceSwap;

	private ButtonWidget keepButton;
	private ButtonWidget rejectButton;

	public LuckyRollScreen() {
		super(Text.literal("Lucky Orbitals"));
	}

	@Override
	protected void init() {
		int panelX = (width - PANEL_W) / 2;
		int panelY = (height - PANEL_H) / 2;
		int btnW = (PANEL_W - 36) / 2;
		int btnY = panelY + PANEL_H - 34;

		keepButton = addDrawableChild(ButtonWidget.builder(Text.literal("✔ Keep"), b -> keep())
			.dimensions(panelX + 12, btnY, btnW, 22).build());
		rejectButton = addDrawableChild(ButtonWidget.builder(Text.literal("↻ Reject & Reroll"), b -> reject())
			.dimensions(panelX + 24 + btnW, btnY, btnW, 22).build());

		if (!started) {
			started = true;
			if (RollState.current == null) {
				RollState.current = Orbital.roll();
				RollState.revealed = false;
				beginAnimation();
			} else if (RollState.revealed) {
				// reopened after the reveal already played: show it immediately, no replay
				long now = System.currentTimeMillis();
				cutMs = Cutscenes.durationMs(RollState.current.rarity);
				rollStart = now - SPIN_MS - cutMs - 1;
				cutSoundPlayed = true;
				revealedAt = now - 10_000;
				if (RollState.forced) claimAt = now + 800;
			} else {
				beginAnimation();
			}
		}
		updateButtons();
	}

	private void beginAnimation() {
		rollStart = System.currentTimeMillis();
		cutMs = Cutscenes.durationMs(RollState.current.rarity);
		cutSoundPlayed = false;
		revealedAt = -1;
		claimAt = -1;
		spinFace = Orbital.randomForSpin();
		lastFaceSwap = rollStart;
	}

	private boolean isRevealed() {
		return System.currentTimeMillis() - rollStart >= SPIN_MS + cutMs;
	}

	private void updateButtons() {
		if (keepButton == null || rejectButton == null) return;
		boolean ready = isRevealed();
		boolean forced = RollState.forced;

		keepButton.active = ready;
		rejectButton.active = ready && !forced;
		rejectButton.visible = !forced;

		int panelX = (width - PANEL_W) / 2;
		int btnW = (PANEL_W - 36) / 2;
		if (forced) {
			keepButton.setX(panelX + 12);
			keepButton.setWidth(PANEL_W - 24);
			keepButton.setMessage(Text.literal("✔ Claim final roll"));
		} else {
			keepButton.setX(panelX + 12);
			keepButton.setWidth(btnW);
			keepButton.setMessage(Text.literal("✔ Keep"));
			rejectButton.setMessage(Text.literal("↻ Reroll (" + RollState.rerollsLeft() + " left)"));
		}
	}

	private void reject() {
		if (RollState.forced || RollState.rejects >= RollState.MAX_REJECTS) return;
		RollState.rejects++;
		RollState.current = Orbital.roll();
		RollState.revealed = false;
		if (RollState.rejects >= RollState.MAX_REJECTS) {
			RollState.forced = true; // last roll: gifted regardless
		}
		beginAnimation();
		updateButtons();
	}

	private void keep() {
		giveCurrent();
		close();
	}

	/** Runs /orbital give for the current roll. Returns true if the roll was consumed. */
	private boolean giveCurrent() {
		MinecraftClient mc = MinecraftClient.getInstance();
		Orbital orbital = RollState.current;
		if (mc.player == null || orbital == null) return false;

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

		mc.player.networkHandler.sendChatCommand(orbital.giveCommand());
		mc.player.sendMessage(Text.literal("§a[Lucky Orbitals] §fYou got: §e" + orbital.displayName), false);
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

	private void onRevealed(long now) {
		revealedAt = now;
		RollState.revealed = true;
		Orbital.Rarity r = RollState.current.rarity;
		switch (r) {
			case RARE -> playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.6f, 0.7f);
			case EPIC -> playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.9f, 1.0f);
			case LEGENDARY -> {
				playSound(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.0f, 0.6f);
				playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.7f, 1.0f);
			}
			default -> { }
		}
		if (RollState.forced) claimAt = now + FORCED_CLAIM_DELAY_MS;
		updateButtons();
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		Orbital result = RollState.current;
		if (result == null) { // roll was consumed; nothing to draw
			super.render(ctx, mouseX, mouseY, delta);
			return;
		}

		long now = System.currentTimeMillis();
		long el = now - rollStart;
		boolean spinning = el < SPIN_MS;
		boolean inCutscene = !spinning && el < SPIN_MS + cutMs;
		boolean revealed = !spinning && !inCutscene;

		if (inCutscene && !cutSoundPlayed) {
			cutSoundPlayed = true;
			playCutsceneStartSound(result.rarity);
		}
		if (revealed && revealedAt < 0) {
			onRevealed(now);
		}

		// forced final roll: auto-claim shortly after the reveal
		if (RollState.forced && revealed && claimAt > 0 && now >= claimAt) {
			keep();
			return;
		}

		ctx.fill(0, 0, width, height, BG_DIM);

		int x = (width - PANEL_W) / 2;
		int y = (height - PANEL_H) / 2;

		ctx.fill(x - 1, y - 1, x + PANEL_W + 1, y + PANEL_H + 1, PANEL_BORDER);
		ctx.fill(x, y, x + PANEL_W, y + PANEL_H, PANEL_BG);

		if (spinning) {
			long gap = 50 + (el * 160 / SPIN_MS);
			if (now - lastFaceSwap >= gap) {
				spinFace = Orbital.randomForSpin();
				lastFaceSwap = now;
			}
		}

		Orbital shown = spinning ? spinFace : result;
		int accent = (revealed || inCutscene) ? result.rarity.color : PANEL_BORDER;
		if (spinning) accent = PANEL_BORDER;

		ctx.fill(x, y, x + PANEL_W, y + 3, accent);
		ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("LUCKY ORBITAL"), width / 2, y + 12, TEXT_MUTED);

		// small shake during the big cutscenes
		int sx = 0, sy = 0;
		double p = inCutscene ? (double) (el - SPIN_MS) / cutMs : 0;
		if (inCutscene && p > 0.3
			&& (result.rarity == Orbital.Rarity.EPIC || result.rarity == Orbital.Rarity.LEGENDARY)) {
			int amp = result.rarity == Orbital.Rarity.LEGENDARY ? 3 : 2;
			sx = shakeRandom.nextInt(amp * 2 + 1) - amp;
			sy = shakeRandom.nextInt(amp * 2 + 1) - amp;
		}

		int cardX = x + 12 + sx;
		int cardY = y + 28 + sy;
		int cardW = PANEL_W - 24;
		int cardH = 76;
		ctx.fill(cardX - 1, cardY - 1, cardX + cardW + 1, cardY + cardH + 1, accent);
		ctx.fill(cardX, cardY, cardX + cardW, cardY + cardH, 0xFF1B202B);

		if (spinning) {
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Rolling..."), width / 2 + sx, cardY + 14, TEXT_MUTED);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(shown.displayName), width / 2 + sx, cardY + 34, TEXT_MAIN);
		} else if (inCutscene) {
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Something big is coming..."),
				width / 2 + sx, cardY + 24, TEXT_MUTED);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("? ? ?"),
				width / 2 + sx, cardY + 44, result.rarity.color);
		} else {
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(shown.rarity.label.toUpperCase()),
				width / 2, cardY + 10, shown.rarity.color);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(shown.displayName),
				width / 2, cardY + 28, TEXT_MAIN);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(shown.description),
				width / 2, cardY + 48, TEXT_MUTED);
		}

		// footer line: rerolls left, or the final-roll notice
		if (RollState.forced) {
			ctx.drawCenteredTextWithShadow(textRenderer,
				Text.literal("FINAL ROLL — it's yours!"), width / 2, y + PANEL_H - 50, 0xFFFFD60A);
		} else {
			ctx.drawCenteredTextWithShadow(textRenderer,
				Text.literal("Rerolls left: " + RollState.rerollsLeft() + " / " + RollState.MAX_REJECTS),
				width / 2, y + PANEL_H - 50, TEXT_MUTED);
		}

		// cutscene effects and the post-reveal flash go over the panel but under the buttons
		if (inCutscene) {
			Cutscenes.draw(ctx, width, height, width / 2, cardY + cardH / 2, result.rarity, p, now);
		} else if (revealed && revealedAt > 0) {
			Cutscenes.drawPostFlash(ctx, width, height, result.rarity, now - revealedAt);
		}

		updateButtons();
		super.render(ctx, mouseX, mouseY, delta);
	}
}

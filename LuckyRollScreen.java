package com.luckyorbitals;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class LuckyRollScreen extends Screen {
	private static final int SPIN_MS = 1300;

	private static final int PANEL_W = 260;
	private static final int PANEL_H = 170;

	private static final int BG_DIM = 0xB0000000;
	private static final int PANEL_BG = 0xF0141821;
	private static final int PANEL_BORDER = 0xFF2A3142;
	private static final int TEXT_MAIN = 0xFFFFFFFF;
	private static final int TEXT_MUTED = 0xFF8A93A6;

	private Orbital result;
	private Orbital spinFace;
	private long rollStart;
	private long lastFaceSwap;
	private int rejects;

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
		rejectButton = addDrawableChild(ButtonWidget.builder(Text.literal("↻ Reject & Reroll"), b -> reroll())
			.dimensions(panelX + 24 + btnW, btnY, btnW, 22).build());

		if (result == null) startRoll();
		updateButtons();
	}

	private void startRoll() {
		result = Orbital.roll();
		spinFace = Orbital.randomForSpin();
		rollStart = System.currentTimeMillis();
		lastFaceSwap = rollStart;
	}

	private boolean isSpinning() {
		return System.currentTimeMillis() - rollStart < SPIN_MS;
	}

	private void updateButtons() {
		boolean ready = !isSpinning();
		if (keepButton != null) keepButton.active = ready;
		if (rejectButton != null) rejectButton.active = ready;
	}

	private void reroll() {
		rejects++;
		startRoll();
		updateButtons();
	}

	private void keep() {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.player == null || result == null) return;

		boolean orbitalLoaded = mc.getNetworkHandler() != null
			&& mc.getNetworkHandler().getCommandDispatcher().getRoot().getChild("orbital") != null;

		if (!orbitalLoaded) {
			mc.player.sendMessage(Text.literal(
				"§c[Lucky Orbitals] Orbital+ commands were not found on this server/world. Is Orbital+ installed, and are you OP or trusted?"), false);
			close();
			return;
		}

		mc.player.networkHandler.sendChatCommand(result.giveCommand());
		mc.player.sendMessage(Text.literal("§a[Lucky Orbitals] §fYou kept: §e" + result.displayName), false);
		close();
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		ctx.fill(0, 0, width, height, BG_DIM);

		int x = (width - PANEL_W) / 2;
		int y = (height - PANEL_H) / 2;

		// panel + 1px border
		ctx.fill(x - 1, y - 1, x + PANEL_W + 1, y + PANEL_H + 1, PANEL_BORDER);
		ctx.fill(x, y, x + PANEL_W, y + PANEL_H, PANEL_BG);

		boolean spinning = isSpinning();
		if (spinning) {
			long now = System.currentTimeMillis();
			long elapsed = now - rollStart;
			// slow the face swapping down as the spin ends
			long gap = 50 + (elapsed * 160 / SPIN_MS);
			if (now - lastFaceSwap >= gap) {
				spinFace = Orbital.randomForSpin();
				lastFaceSwap = now;
			}
		} else {
			updateButtons();
		}

		Orbital shown = spinning ? spinFace : result;
		int accent = spinning ? PANEL_BORDER : shown.rarity.color;

		// accent bar along the top of the panel
		ctx.fill(x, y, x + PANEL_W, y + 3, accent);

		ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("LUCKY ORBITAL"), width / 2, y + 12, TEXT_MUTED);

		// result card
		int cardX = x + 12;
		int cardY = y + 28;
		int cardW = PANEL_W - 24;
		int cardH = 76;
		ctx.fill(cardX - 1, cardY - 1, cardX + cardW + 1, cardY + cardH + 1, accent);
		ctx.fill(cardX, cardY, cardX + cardW, cardY + cardH, 0xFF1B202B);

		if (spinning) {
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Rolling..."), width / 2, cardY + 14, TEXT_MUTED);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(shown.displayName), width / 2, cardY + 34, TEXT_MAIN);
		} else {
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(shown.rarity.label.toUpperCase()),
				width / 2, cardY + 10, shown.rarity.color);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(shown.displayName),
				width / 2, cardY + 28, TEXT_MAIN);
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(shown.description),
				width / 2, cardY + 48, TEXT_MUTED);
		}

		if (rejects > 0) {
			ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Rerolls used: " + rejects),
				width / 2, y + PANEL_H - 50, TEXT_MUTED);
		}

		super.render(ctx, mouseX, mouseY, delta);
	}
}

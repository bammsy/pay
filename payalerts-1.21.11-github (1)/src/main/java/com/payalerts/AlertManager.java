package com.payalerts;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.Identifier;
import org.joml.Matrix3x2fStack;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class AlertManager {
	private static final List<Popup> popups = new ArrayList<>();
	private static final ArrayDeque<BigAlert> queue = new ArrayDeque<>();
	private static BigAlert current;
	private static long currentStart;

	private AlertManager() {}

	public static void trigger(PaymentParser.Payment p) {
		int tier = Config.get().tierFor(p.amount());
		long now = System.currentTimeMillis();
		if (tier <= 2) {
			popups.add(new Popup(p, tier, now));
			sound("entity.experience_orb.pickup", 1.0f, 0.8f);
		} else if (tier == 3) queue.add(new Banner(p));
		else if (tier == 4) queue.add(new Roulette(p));
		else queue.add(new Epic(p));
	}

	public static void render(DrawContext ctx) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.textRenderer == null) return;
		long now = System.currentTimeMillis();
		int w = ctx.getScaledWindowWidth(), h = ctx.getScaledWindowHeight();

		if (current == null && !queue.isEmpty()) {
			current = queue.poll();
			currentStart = now;
		}
		if (current != null) {
			boolean alive = current.draw(ctx, mc, w, h, now - currentStart);
			if (!alive) current = null;
		}

		int y = 8;
		Iterator<Popup> it = popups.iterator();
		while (it.hasNext()) {
			Popup p = it.next();
			if (!p.draw(ctx, mc, w, y, now)) {
				it.remove();
				continue;
			}
			y += p.height() + 6;
		}
	}

	static void sound(String id, float volume, float pitch) {
		if (!Config.get().sounds) return;
		try {
			MinecraftClient mc = MinecraftClient.getInstance();
			mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvent.of(Identifier.of("minecraft", id)), pitch, volume));
		} catch (Exception ignored) {
		}
	}

	static String amountText(PaymentParser.Payment p) {
		return "+" + PaymentParser.format(p.amount()) + " " + Config.get().currencyLabel;
	}

	static PlayerListEntry entryFor(MinecraftClient mc, String name) {
		ClientPlayNetworkHandler h = mc.getNetworkHandler();
		if (h == null) return null;
		return h.getPlayerListEntry(name);
	}

	interface BigAlert {
		boolean draw(DrawContext ctx, MinecraftClient mc, int w, int h, long t);
	}

	// ---------- Stufe 1 + 2: Pop-up oben rechts ----------
	static final class Popup {
		final PaymentParser.Payment p;
		final int tier;
		final long start;

		Popup(PaymentParser.Payment p, int tier, long start) {
			this.p = p; this.tier = tier; this.start = start;
		}

		int height() {
			return 36;
		}

		boolean draw(DrawContext ctx, MinecraftClient mc, int w, int y, long now) {
			long t = now - start;
			long dur = Config.get().popupMillis;
			if (t > dur) return false;
			TextRenderer tr = mc.textRenderer;
			String amt = amountText(p);
			boolean face = true;
			int boxW = Math.max(tr.getWidth(p.name()), tr.getWidth(amt)) + 20 + (face ? 30 : 0);
			int boxH = height();
			float in = Draw.easeOutCubic(t / 350f);
			float out = t > dur - 350 ? Draw.easeOutCubic((dur - t) / 350f) : 1f;
			float slide = Math.min(in, out);
			int x = (int) (w - boxW - 8 + (1 - slide) * (boxW + 16));
			ctx.fill(x, y, x + boxW, y + boxH, 0xD0101018);
			ctx.fill(x, y, x + 3, y + boxH, 0xFFFFC53D);
			int tx = x + 10;
			if (face) {
				PlayerListEntry e = entryFor(mc, p.name());
				if (e != null) PlayerSkinDrawer.draw(ctx, e.getSkinTextures(), x + 8, y + 6, 24, 0xFFFFFFFF);
				else {
					ctx.fill(x + 8, y + 6, x + 32, y + 30, 0xFF000000 | Draw.hsv((p.name().hashCode() & 0xFFFF) / 65535f, 0.55f, 0.85f));
					Draw.centered(ctx, tr, p.name().substring(0, 1).toUpperCase(), x + 20, y + 14, 1.5f, 0xFFFFFFFF, true);
				}
				tx = x + 38;
			}
			Draw.text(ctx, tr, p.name(), tx, y + (face ? 8 : 4), 0xFFFFFFFF, true);
			Draw.text(ctx, tr, amt, tx, y + (face ? 20 : 13), 0xFF7CFF8A, false);
			return true;
		}
	}

	// ---------- Stufe 3: Banner mit Blitz und Wackeln ----------
	static final class Banner implements BigAlert {
		final PaymentParser.Payment p;
		boolean played;

		Banner(PaymentParser.Payment p) { this.p = p; }

		public boolean draw(DrawContext ctx, MinecraftClient mc, int w, int h, long t) {
			long dur = 5000;
			if (t > dur) return false;
			if (!played) { played = true; sound("entity.player.levelup", 1f, 1f); sound("entity.firework_rocket.blast", 0.8f, 1f); }
			TextRenderer tr = mc.textRenderer;
			float a = Math.min(Draw.clamp01(t / 300f), Draw.clamp01((dur - t) / 500f));
			if (t < 500) ctx.fill(0, 0, w, h, Draw.argb(0.35f * (1 - t / 500f), 0xFFFFFF));
			float ox = 0, oy = 0;
			if (Config.get().shake && t < 1200) {
				float amp = 3f * (1 - t / 1200f);
				ox = (float) Math.sin(t * 0.09) * amp;
				oy = (float) Math.cos(t * 0.11) * amp;
			}
			Matrix3x2fStack m = ctx.getMatrices();
			m.pushMatrix();
			m.translate(ox, oy);
			int cx = w / 2;
			int y0 = (int) (h * 0.25f);
			int half = (int) (w / 2f * Draw.easeOutCubic(t / 300f));
			ctx.fill(cx - half, y0, cx + half, y0 + 70, Draw.argb(0.8f * a, 0x0A0A12));
			ctx.fill(cx - half, y0, cx + half, y0 + 2, Draw.argb(a, 0xFFC53D));
			ctx.fill(cx - half, y0 + 68, cx + half, y0 + 70, Draw.argb(a, 0xFFC53D));
			Draw.centered(ctx, tr, p.name(), cx, y0 + 6, 2f, Draw.argb(a, 0xFFFFFF), true);
			Draw.centered(ctx, tr, amountText(p), cx, y0 + 30, 3f, Draw.argb(a, 0xFFD54A), true);
			for (int i = 0; i < 24; i++) {
				int sx = (i * 73 + 17) % Math.max(1, w);
				int sy = y0 - 20 + (i * 37) % 110;
				float tw = (float) (0.5 + 0.5 * Math.sin(t * 0.008 + i));
				ctx.fill(sx, sy, sx + 2, sy + 2, Draw.argb(a * tw, 0xFFE27A));
			}
			m.popMatrix();
			return true;
		}
	}

	// ---------- Stufe 4: Roulette / Jackpot ----------
	static final class Roulette implements BigAlert {
		static final String[] FILLER = {"Steve", "Alex", "Notch", "Herobrine", "Creeper", "Zombie", "Skeleton", "Diamond", "Emerald",
			"Crystal", "Lucky", "Whale", "Gold", "Enderman", "Villager", "Piglin", "Blaze", "Ghast"};
		static final int N = 48, WIN = 40, CELL = 120, CH = 36, SPIN = 4200, TOTAL = 9000;
		final PaymentParser.Payment p;
		final String[] cells = new String[N];
		final Confetti confetti;
		int lastIdx = -1;
		boolean started, revealed;

		Roulette(PaymentParser.Payment p) {
			this.p = p;
			int seed = (int) (System.nanoTime() & 0xFFFF);
			for (int i = 0; i < N; i++) cells[i] = i == WIN ? p.name() : FILLER[(i * 7 + seed) % FILLER.length];
			confetti = new Confetti(seed, 160, 0, 0, 520);
		}

		public boolean draw(DrawContext ctx, MinecraftClient mc, int w, int h, long t) {
			if (t > TOTAL) return false;
			if (!started) { started = true; sound("block.note_block.pling", 1f, 0.8f); }
			TextRenderer tr = mc.textRenderer;
			float a = Math.min(Draw.clamp01(t / 300f), Draw.clamp01((TOTAL - t) / 600f));
			ctx.fill(0, 0, w, h, Draw.argb(0.55f * a, 0x000000));
			int cx = w / 2;
			int y = (int) (h * 0.35f);
			float prog = Draw.easeOutQuint(t / (float) SPIN);
			float offset = WIN * CELL * prog;
			int idx = (int) Math.floor(offset / CELL + 0.5);
			if (t < SPIN && idx != lastIdx) {
				lastIdx = idx;
				sound("ui.button.click", 0.5f, 1.2f + 0.6f * prog);
			}
			boolean done = t >= SPIN;
			if (done && !revealed) {
				revealed = true;
				sound("entity.player.levelup", 1f, 1f);
				sound("entity.firework_rocket.twinkle", 1f, 1f);
				sound("ui.toast.challenge_complete", 1f, 1f);
			}
			String title = done ? "JACKPOT!" : "ZAHLUNG EINGEHEND...";
			Draw.centered(ctx, tr, title, cx, y - 40, 2.5f, Draw.argb(a, Draw.hsv(t * 0.0008f, 0.7f, 1f)), true);

			int half = Math.min(w - 20, 760) / 2;
			ctx.enableScissor(cx - half, y - 16, cx + half, y + CH + 16);
			for (int i = 0; i < N; i++) {
				float ccx = cx + i * CELL - offset;
				if (ccx < cx - half - CELL || ccx > cx + half + CELL) continue;
				int x1 = (int) (ccx - CELL / 2f) + 2, x2 = (int) (ccx + CELL / 2f) - 2;
				boolean win = done && i == WIN;
				ctx.fill(x1, y, x2, y + CH, win ? Draw.argb(a, 0xFFC53D) : Draw.argb(0.85f * a, (i % 2 == 0) ? 0x1C1C28 : 0x262636));
				Draw.centered(ctx, tr, cells[i], ccx, y + 14, 1f, Draw.argb(a, win ? 0x201400 : 0xFFFFFF), true);
			}
			ctx.disableScissor();
			ctx.fill(cx - 1, y - 14, cx + 1, y + CH + 14, Draw.argb(a, 0xFFC53D));

			if (done) {
				float rt = (t - SPIN) / 1000f;
				Draw.centered(ctx, tr, amountText(p), cx, y + CH + 28, 3f, Draw.argb(a, 0xFFD54A), true);
				Draw.centered(ctx, tr, p.name(), cx, y + CH + 60, 2f, Draw.argb(a, 0xFFFFFF), true);
				confetti.draw(ctx, w, h, rt, a, 0, h);
				confetti.draw(ctx, w, h, rt, a, w, h);
			}
			return true;
		}
	}

	// ---------- Stufe 5: Episch ----------
	static final class Epic implements BigAlert {
		static final int TOTAL = 10000;
		final PaymentParser.Payment p;
		final Confetti[] bursts = new Confetti[3];
		static final int[] BURST_AT = {0, 1500, 3500};
		final int[] soundAt = {0, 500, 1500, 3500};
		final String[] soundId = {"entity.ender_dragon.growl", "entity.player.levelup", "entity.firework_rocket.blast", "entity.lightning_bolt.thunder"};
		final boolean[] soundDone = new boolean[4];

		Epic(PaymentParser.Payment p) {
			this.p = p;
			for (int i = 0; i < 3; i++) bursts[i] = new Confetti(1000 + i * 77L, 220, 0, 0, 640);
		}

		public boolean draw(DrawContext ctx, MinecraftClient mc, int w, int h, long t) {
			if (t > TOTAL) return false;
			TextRenderer tr = mc.textRenderer;
			for (int i = 0; i < soundAt.length; i++) {
				if (!soundDone[i] && t >= soundAt[i]) { soundDone[i] = true; sound(soundId[i], 1f, i == 1 ? 1f : 0.9f); }
			}
			float a = Math.min(Draw.clamp01(t / 600f), Draw.clamp01((TOTAL - t) / 1000f));
			ctx.fill(0, 0, w, h, Draw.argb(0.7f * a, 0x000000));
			int cx = w / 2, cy = h / 2;

			Matrix3x2fStack m = ctx.getMatrices();
			m.pushMatrix();
			m.translate(cx, cy);
			m.rotate(t * 0.0004f);
			int len = Math.max(w, h);
			for (int i = 0; i < 18; i++) {
				ctx.fill(0, -7, len, 7, Draw.argb(0.16f * a, 0xFFD36B));
				m.rotate((float) (Math.PI * 2 / 18));
			}
			m.popMatrix();

			for (int b : BURST_AT) {
				if (t >= b && t < b + 280) ctx.fill(0, 0, w, h, Draw.argb(0.55f * (1 - (t - b) / 280f), 0xFFFFFF));
			}

			float ox = 0, oy = 0;
			if (Config.get().shake) {
				float amp = t < 2000 ? 6f * (1 - t / 2000f) : 1f;
				ox = (float) Math.sin(t * 0.07) * amp;
				oy = (float) Math.cos(t * 0.09) * amp;
			}
			m.pushMatrix();
			m.translate(ox, oy);
			float pulse = 1f + 0.08f * (float) Math.sin(t * 0.01);
			int rainbow = Draw.hsv(t * 0.0006f, 0.75f, 1f);
			Draw.centered(ctx, tr, "LEGENDARY PAYMENT", cx, h * 0.14f, 4f * pulse, Draw.argb(a, rainbow), true);
			Draw.centered(ctx, tr, p.name(), cx, h * 0.31f, 3.5f, Draw.argb(a, 0xFFFFFF), true);
			double shown = p.amount() * Draw.easeOutCubic(t / 2500f);
			String line = "+" + PaymentParser.format(shown) + " " + Config.get().currencyLabel;
			Draw.centered(ctx, tr, line, cx, h * 0.46f, 5f * pulse, Draw.argb(a, 0xFFD54A), true);
			m.popMatrix();

			for (int i = 0; i < 3; i++) {
				float sec = (t - BURST_AT[i]) / 1000f;
				bursts[i].draw(ctx, w, h, sec, a, w / 2f, h);
			}
			return true;
		}
	}
}

package com.payalerts;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.joml.Matrix3x2fStack;

final class Draw {
	private Draw() {}

	static int argb(float alpha, int rgb) {
		int a = Math.max(0, Math.min(255, (int) (alpha * 255f)));
		return (a << 24) | (rgb & 0xFFFFFF);
	}

	static float clamp01(float v) {
		return v < 0 ? 0 : Math.min(v, 1);
	}

	static float easeOutCubic(float t) {
		float u = 1 - clamp01(t);
		return 1 - u * u * u;
	}

	static float easeOutQuint(float t) {
		float u = 1 - clamp01(t);
		return 1 - u * u * u * u * u;
	}

	static int hsv(float h, float s, float v) {
		h = h - (float) Math.floor(h);
		int i = (int) (h * 6);
		float f = h * 6 - i;
		float p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
		float r, g, b;
		switch (i % 6) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
	}

	static void centered(DrawContext ctx, TextRenderer tr, String s, float cx, float y, float scale, int argb, boolean bold) {
		Text t = bold ? Text.literal(s).formatted(Formatting.BOLD) : Text.literal(s);
		int w = tr.getWidth(t);
		Matrix3x2fStack m = ctx.getMatrices();
		m.pushMatrix();
		m.translate(cx, y);
		m.scale(scale, scale);
		ctx.drawText(tr, t, -w / 2, 0, argb, true);
		m.popMatrix();
	}

	static void text(DrawContext ctx, TextRenderer tr, String s, int x, int y, int argb, boolean bold) {
		Text t = bold ? Text.literal(s).formatted(Formatting.BOLD) : Text.literal(s);
		ctx.drawText(tr, t, x, y, argb, true);
	}
}

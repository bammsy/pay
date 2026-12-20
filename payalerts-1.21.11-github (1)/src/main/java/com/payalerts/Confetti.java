package com.payalerts;

import net.minecraft.client.gui.DrawContext;

import java.util.Random;

final class Confetti {
	private final float[] x0, y0, vx, vy, size;
	private final int[] color;
	private final int n;

	Confetti(long seed, int n, float ox, float oy, float power) {
		this.n = n;
		x0 = new float[n]; y0 = new float[n]; vx = new float[n]; vy = new float[n]; size = new float[n];
		color = new int[n];
		Random r = new Random(seed);
		for (int i = 0; i < n; i++) {
			x0[i] = ox; y0[i] = oy;
			double ang = Math.toRadians(250 + r.nextDouble() * 40 - 20 + (r.nextDouble() - 0.5) * 120);
			float sp = power * (0.35f + r.nextFloat() * 0.65f);
			vx[i] = (float) Math.cos(ang) * sp;
			vy[i] = (float) Math.sin(ang) * sp;
			size[i] = 2 + r.nextInt(4);
			color[i] = Draw.hsv(r.nextFloat(), 0.8f, 1f);
		}
	}

	void draw(DrawContext ctx, int w, int h, float sec, float alpha, float ox, float oy) {
		if (sec < 0) return;
		for (int i = 0; i < n; i++) {
			float x = ox + x0[i] + vx[i] * sec;
			float y = oy + y0[i] + vy[i] * sec + 420f * sec * sec;
			if (y > h + 10 || x < -10 || x > w + 10) continue;
			int s = (int) size[i];
			ctx.fill((int) x, (int) y, (int) x + s, (int) y + s, Draw.argb(alpha, color[i]));
		}
	}
}

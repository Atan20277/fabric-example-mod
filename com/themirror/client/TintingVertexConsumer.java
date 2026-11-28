package com.themirror.client;

import net.minecraft.client.render.VertexConsumer;

/** Recolors every vertex toward dark + red before it reaches the GPU (works with any entity shader). */
final class TintingVertexConsumer implements VertexConsumer {
	private final VertexConsumer delegate;
	private final float dark;
	private final float redBoost;

	TintingVertexConsumer(VertexConsumer delegate, float dark, float redBoost) {
		this.delegate = delegate;
		this.dark = dark;
		this.redBoost = redBoost;
	}

	@Override public VertexConsumer vertex(float x, float y, float z) { delegate.vertex(x, y, z); return this; }

	@Override
	public VertexConsumer color(int red, int green, int blue, int alpha) {
		int r = Math.min(255, Math.max(0, Math.round(red * dark + redBoost * 255f)));
		int g = Math.min(255, Math.max(0, Math.round(green * dark * 0.7f)));
		int b = Math.min(255, Math.max(0, Math.round(blue * dark * 0.7f)));
		delegate.color(r, g, b, alpha);
		return this;
	}

	@Override public VertexConsumer texture(float u, float v) { delegate.texture(u, v); return this; }
	@Override public VertexConsumer overlay(int u, int v) { delegate.overlay(u, v); return this; }
	@Override public VertexConsumer light(int u, int v) { delegate.light(u, v); return this; }
	@Override public VertexConsumer normal(float x, float y, float z) { delegate.normal(x, y, z); return this; }
}

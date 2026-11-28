package com.themirror.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.themirror.block.MirrorBlock;
import com.themirror.block.entity.MirrorBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.block.entity.BlockEntityRenderer;
import net.minecraft.client.render.block.entity.BlockEntityRendererFactory;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Draws the glass: the live reflection framebuffer (real world) when available, otherwise a plain
 * dark pane. When the demon is active, also scrawls bloody text across the glass.
 */
public class MirrorBlockEntityRenderer implements BlockEntityRenderer<MirrorBlockEntity> {
	private static final double DEPTH = 1.0 / 16.0;
	private static final double RANGE = 4.5;
	private static final int STARE_THRESHOLD = 50; // ~2.5s
	private static final Identifier FRAME = Identifier.of("the_mirror", "block/mirror_frame");
	private static final String[] WORDS = { "แก", "ปีศาจ", "ฆาตกร", "ไอฆาตกร" };

	public MirrorBlockEntityRenderer(BlockEntityRendererFactory.Context ctx) {}

	@Override
	public void render(MirrorBlockEntity be, float tickDelta, MatrixStack matrices,
						VertexConsumerProvider consumers, int light, int overlay) {
		if (MirrorReflection.rendering) {
			return; // never recurse into ourselves during the reflection pass
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity player = mc.player;
		if (player == null || mc.world == null) {
			return;
		}

		BlockPos pos = be.getPos();
		Direction facing = be.getCachedState().get(MirrorBlock.FACING);
		Vec3d normal = Vec3d.of(facing.getVector());
		Vec3d planePoint = MirrorReflection.planePoint(pos, facing);
		Vec3d eye = player.getCameraPosVec(tickDelta);
		double dist = eye.subtract(planePoint).dotProduct(normal);

		boolean inRange = dist > 0 && dist <= RANGE;
		boolean facingMirror = inRange && isRoughlyFacingMirror(player, normal);
		boolean isNight = mc.world.getTimeOfDay() % 24000 >= 13000 && mc.world.getTimeOfDay() % 24000 <= 23000;

		if (isNight && facingMirror) {
			be.staringTicks = Math.min(be.staringTicks + 1, 1000);
		} else {
			be.staringTicks = Math.max(be.staringTicks - 2, 0);
		}

		boolean demon = isNight && be.staringTicks > STARE_THRESHOLD;
		float night = MathHelper.clamp((float) (mc.world.getTimeOfDay() % 24000 - 18000) / 5000f + 1f, 0.15f, 1f);
		if (mc.world.getTimeOfDay() % 24000 < 13000) {
			night = 0f;
		}

		if (inRange) {
			MirrorReflection.offer(new MirrorReflection.Target(pos, facing, dist, demon, night, be.staringTicks));
		}

		// ---- draw the glass quad ----
		matrices.push();
		matrices.translate(0.5, 0.5, 0.5);
		matrices.translate(normal.x * (0.5 - DEPTH * 1.001), normal.y * (0.5 - DEPTH * 1.001), normal.z * (0.5 - DEPTH * 1.001));

		boolean haveReflection = MirrorReflection.ready && MirrorReflection.isActive(pos);
		if (haveReflection) {
			drawReflectionQuad(matrices, facing);
		}

		if (demon) {
			drawBloodText(pos, facing, matrices, consumers, be.staringTicks, night);
		}
		matrices.pop();
	}

	private void drawReflectionQuad(MatrixStack matrices, Direction facing) {
		RenderSystem.setShaderTexture(0, MirrorReflection.framebuffer().getColorAttachment());
		RenderSystem.setShader(net.minecraft.client.gl.ShaderProgramKeys.POSITION_TEX);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableCull();

		MinecraftClient mc = MinecraftClient.getInstance();
		float sw = mc.getWindow().getFramebufferWidth();
		float sh = mc.getWindow().getFramebufferHeight();

		Matrix4f model = matrices.peek().getPositionMatrix();
		float h = 0.5f, w = 0.5f;
		Vec3d u, v;
		switch (facing.getAxis()) {
			case X -> { u = new Vec3d(0, 0, facing == Direction.EAST ? -1 : 1); v = new Vec3d(0, 1, 0); }
			default -> { u = new Vec3d(facing == Direction.NORTH ? -1 : 1, 0, 0); v = new Vec3d(0, 1, 0); }
		}

		var buf = com.mojang.blaze3d.vertex.Tessellator.getInstance().begin(
				com.mojang.blaze3d.vertex.VertexFormat.DrawMode.QUADS,
				com.mojang.blaze3d.vertex.VertexFormats.POSITION_TEXTURE);

		// Screen-space UVs from the un-clipped projection, so the image lines up with real-world sightlines.
		for (int[] corner : new int[][]{{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) {
			float cu = corner[0] * w, cv = corner[1] * h;
			Vector4f world = new Vector4f(
					(float) (u.x * cu + v.x * cv), (float) (u.y * cu + v.y * cv), (float) (u.z * cu + v.z * cv), 1f);
			Vector4f clip = MirrorReflection.PROJECTION.transform(model.transform(new Vector4f(world)));
			float sx = (clip.x / clip.w * 0.5f + 0.5f);
			float sy = (1f - (clip.y / clip.w * 0.5f + 0.5f));
			buf.vertex(model, cu, cv, 0f).texture(sx, sy);
		}
		var built = buf.end();
		com.mojang.blaze3d.systems.RenderSystem.getDevice();
		net.minecraft.client.render.BufferRenderer.drawWithGlobalProgram(built);

		RenderSystem.enableCull();
		RenderSystem.disableBlend();
	}

	private void drawBloodText(BlockPos pos, Direction facing, MatrixStack matrices,
								VertexConsumerProvider consumers, int staringTicks, float night) {
		MinecraftClient mc = MinecraftClient.getInstance();
		TextRenderer tr = mc.textRenderer;
		long t = System.currentTimeMillis();

		double intensity = MathHelper.clamp((staringTicks - STARE_THRESHOLD) / 200.0, 0.0, 1.0);
		int lines = 1 + (int) Math.round(intensity * 2 + night);

		matrices.push();
		if (facing.getAxis() == Direction.Axis.Z) {
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(facing == Direction.NORTH ? 180 : 0));
		} else {
			matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(facing == Direction.EAST ? 90 : -90));
		}
		matrices.translate(0, 0, -DEPTH * 1.2);

		for (int i = 0; i < lines; i++) {
			long seed = pos.asLong() * 31 + i * 97;
			double rx = (MirrorReflection.hash(seed) - 0.5) * 0.55;
			double ry = (MirrorReflection.hash(seed + 17) - 0.5) * 0.55 + 0.05;
			float rot = (float) ((MirrorReflection.hash(seed + 29) - 0.5) * 30);
			String word = WORDS[(int) (MirrorReflection.hash(seed + 41) * WORDS.length) % WORDS.length];

			// Flicker: each line blinks on its own cycle, faster near midnight.
			double period = 700 + MirrorReflection.hash(seed + 53) * 900 - 300 * night;
			double phase = ((t + (long) (seed % 1000)) % (long) period) / period;
			float flicker = phase < 0.65 ? 1f : 0.15f;
			int alpha = (int) (255 * flicker * (0.5 + 0.5 * intensity));
			if (alpha < 12) continue;

			matrices.push();
			matrices.translate(rx, ry, 0);
			matrices.scale(-0.012f, -0.012f, 0.012f);
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(rot));
			int color = (0xA00000) | (alpha << 24);
			Matrix4f m = matrices.peek().getPositionMatrix();
			tr.draw(word, -tr.getWidth(word) / 2f, 0, 0xFFB01010, false, m, consumers,
					TextRenderer.TextLayerType.NORMAL, 0, light15());
			matrices.pop();
		}
		matrices.pop();
	}

	private static int light15() {
		return net.minecraft.client.render.LightmapTextureManager.pack(15, 15);
	}

	private static boolean isRoughlyFacingMirror(ClientPlayerEntity player, Vec3d mirrorNormal) {
		Vec3d look = player.getRotationVec(1f);
		double dot = look.x * mirrorNormal.x + look.z * mirrorNormal.z;
		return dot < -0.3;
	}

	@Override
	public boolean rendersOutsideBoundingBox(MirrorBlockEntity be) {
		return true;
	}

	@Override
	public int getRenderDistance() {
		return 32;
	}
}

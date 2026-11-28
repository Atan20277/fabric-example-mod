package com.themirror.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.themirror.mixin.CameraAccessor;
import com.themirror.mixin.GameRendererAccessor;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexSorter;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector4f;
import org.lwjgl.opengl.GL11;

/**
 * Real planar reflection.
 *
 * Every frame (before the normal world pass) the nearest visible mirror gets its own extra world pass,
 * rendered from the player's eye reflected across the mirror plane, into an off-screen framebuffer.
 * The block entity renderer then paints that framebuffer onto the glass using screen-space projection,
 * so what you see is the actual world (blocks, mobs, weather, other players, time of day).
 *
 * Costs roughly one extra world render per frame -> heavy, as requested. Fast/Fancy graphics only
 * (not Fabulous, not shader packs).
 */
public final class MirrorReflection {
	private MirrorReflection() {}

	public static final double DEPTH = 1.0 / 16.0;

	/** What the block entity renderer saw last frame about the mirror we should render a pass for. */
	public record Target(BlockPos pos, Direction facing, double distance, boolean demon, float night, int staring) {}

	/** True only while the extra pass is running (the mirror's own renderer must skip itself then). */
	public static boolean rendering;
	/** True when {@link #framebuffer()} holds a fresh image for {@link #active()}. */
	public static boolean ready;
	/** Player projection (un-clipped) so the renderer can map glass pixels to screen UVs. */
	public static final Matrix4f PROJECTION = new Matrix4f();

	private static Target pending;
	private static Target active;
	private static SimpleFramebuffer fb;
	private static final Camera CAMERA = new Camera();
	private static boolean warned;

	// ------------------------------------------------------------------ API for the renderer

	public static void offer(Target t) {
		if (pending == null || t.distance() < pending.distance()) {
			pending = t;
		}
	}

	public static boolean isActive(BlockPos pos) {
		return ready && active != null && active.pos().equals(pos);
	}

	public static SimpleFramebuffer framebuffer() {
		return fb;
	}

	public static boolean hidePlayer(Entity e) {
		return rendering && active != null && active.demon() && e == MinecraftClient.getInstance().player;
	}

	/** A point lying on the glass plane (centre of the glass face). */
	public static Vec3d planePoint(BlockPos pos, Direction facing) {
		Vec3d n = Vec3d.of(facing.getVector());
		return new Vec3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).subtract(n.multiply(0.5 - DEPTH));
	}

	public static double hash(long x) {
		double s = Math.sin(x * 12.9898) * 43758.5453;
		return s - Math.floor(s);
	}

	// ------------------------------------------------------------------ the extra world pass

	public static void renderPass(GameRenderer gr, RenderTickCounter tc) {
		MinecraftClient mc = MinecraftClient.getInstance();
		ready = false;
		active = pending;
		pending = null;

		if (active == null || rendering || mc.world == null || mc.player == null) {
			active = null;
			return;
		}

		float td = tc.getTickDelta(false);
		ClientPlayerEntity p = mc.player;

		Vec3d n = Vec3d.of(active.facing().getVector());
		Vec3d pm = planePoint(active.pos(), active.facing());
		Vec3d eye = p.getCameraPosVec(td);
		double d = eye.subtract(pm).dotProduct(n);
		if (d <= 0.05) {
			active = null;
			return;
		}

		// Reflected eye + reflected look direction (pitch is unchanged: the plane is vertical).
		Vec3d eyeR = eye.subtract(n.multiply(2 * d));
		Vec3d f = Vec3d.fromPolar(p.getPitch(td), p.getYaw(td));
		Vec3d fR = f.subtract(n.multiply(2 * f.dotProduct(n)));
		float yawR = (float) (MathHelper.atan2(-fR.x, fR.z) * 180.0 / Math.PI);
		float pitchR = p.getPitch(td);

		int w = mc.getWindow().getFramebufferWidth();
		int h = mc.getWindow().getFramebufferHeight();
		if (fb == null || fb.textureWidth != w || fb.textureHeight != h) {
			if (fb != null) {
				fb.delete();
			}
			fb = new SimpleFramebuffer(w, h, true, MinecraftClient.IS_SYSTEM_MAC);
			fb.setTexFilter(GL11.GL_LINEAR);
		}

		Matrix4f oldProj = new Matrix4f(RenderSystem.getProjectionMatrix());
		VertexSorter oldSorter = RenderSystem.getVertexSorting();

		rendering = true;
		try {
			// A separate camera: third-person flag makes the real player show up in the reflection.
			CAMERA.update(mc.world, p, true, false, td);
			((CameraAccessor) CAMERA).themirror$setRotation(yawR, pitchR);
			((CameraAccessor) CAMERA).themirror$setPos(eyeR);

			Matrix4f rot = new Matrix4f().rotation(CAMERA.getRotation().conjugate(new Quaternionf()));
			double fov = ((GameRendererAccessor) gr).themirror$getFov(gr.getCamera(), td, true);
			Matrix4f base = gr.getBasicProjectionMatrix(fov);
			PROJECTION.set(base);

			// Oblique near plane = the mirror plane, so the wall/room behind the mirror never blocks the view.
			double planeD = eyeR.subtract(pm).dotProduct(n);
			Matrix4f obl = obliqueProjection(base, rot, n, planeD);

			fb.setClearColor(0f, 0f, 0f, 1f);
			fb.clear(MinecraftClient.IS_SYSTEM_MAC);
			fb.beginWrite(true);
			RenderSystem.setProjectionMatrix(obl, VertexSorter.BY_DISTANCE);

			mc.worldRenderer.render(tc, false, CAMERA, gr, gr.getLightmapTextureManager(), rot, obl);
			ready = true;
		} catch (Throwable t) {
			ready = false;
			if (!warned) {
				warned = true;
				com.themirror.TheMirrorMod.LOGGER.error("[The Mirror] reflection pass failed (reflection disabled this frame)", t);
			}
		} finally {
			rendering = false;
			RenderSystem.setProjectionMatrix(oldProj, oldSorter);
			mc.getFramebuffer().beginWrite(true);
		}
	}

	/** Lengyel oblique near-plane clipping. Plane keeps everything on the +normal (room) side. */
	private static Matrix4f obliqueProjection(Matrix4f proj, Matrix4f rot, Vec3d n, double planeD) {
		Vector4f nc = rot.transform(new Vector4f((float) n.x, (float) n.y, (float) n.z, 0f));
		Vector4f c = new Vector4f(nc.x, nc.y, nc.z, (float) planeD);

		Matrix4f m = new Matrix4f(proj);
		Vector4f q = new Matrix4f(m).invert().transform(new Vector4f(Math.signum(c.x), Math.signum(c.y), 1f, 1f));
		float k = 2.0f / c.dot(q);
		c.mul(k);

		m.m02(c.x - m.m03());
		m.m12(c.y - m.m13());
		m.m22(c.z - m.m23());
		m.m32(c.w - m.m33());
		return m;
	}

	// ------------------------------------------------------------------ the demon (drawn inside the pass)

	public static void renderDemon(WorldRenderContext ctx) {
		if (!rendering || active == null || !active.demon()) {
			return;
		}
		MinecraftClient mc = MinecraftClient.getInstance();
		ClientPlayerEntity p = mc.player;
		if (p == null || ctx.consumers() == null) {
			return;
		}
		float td = mc.getRenderTickCounter().getTickDelta(false);
		Vec3d n = Vec3d.of(active.facing().getVector());
		Vec3d pm = planePoint(active.pos(), active.facing());

		Vec3d pos = p.getLerpedPos(td);
		double dist = pos.subtract(pm).dotProduct(n);

		float night = active.night();
		int staring = active.staring();
		long now = System.nanoTime();
		double sec = now / 1e9;

		// Creeps closer to the glass the longer you stare.
		double creep = MathHelper.clamp((staring - 50) / 360.0, 0.0, 1.0);
		creep = creep * creep * (3 - 2 * creep);
		double approach = Math.max(0, dist - 0.45) * creep;
		Vec3d fig = pos.subtract(n.multiply(approach));

		// Shaking: constant tremble + sudden violent snaps, worse near midnight.
		double amp = 0.012 + 0.05 * night;
		double jx = (hash(now / 14_000_000L) - 0.5) * 2 * amp;
		double jy = (hash(now / 14_000_000L + 77) - 0.5) * amp;
		double jz = (hash(now / 14_000_000L + 191) - 0.5) * 2 * amp;
		boolean snap = hash(now / 170_000_000L * 7 + 3) > 0.93 - 0.05 * night;
		if (snap) {
			jx *= 9;
			jz *= 9;
		}
		fig = fig.add(jx, jy, jz);

		float roll = (float) (9 + Math.sin(sec * 3.1) * 5 + (snap ? (hash(now / 90_000_000L) - 0.5) * 40 : 0));
		float sx = 0.80f + (float) Math.sin(sec * 11) * 0.015f;
		float sy = 1.24f + (float) Math.sin(sec * 7.3) * 0.03f + (snap ? 0.12f : 0f);

		// Turn the body so it faces the glass (its reflection then stares out at the real player).
		double psi = Math.atan2(n.x, -n.z) * 180.0 / Math.PI;
		float bodyYaw = MathHelper.lerpAngleDegrees(td, p.prevBodyYaw, p.bodyYaw);
		float yawDelta = (float) (bodyYaw - psi);

		double pulsePeriodMs = 900 - 500 * night;
		float pulse = 0.5f + 0.5f * MathHelper.sin((float) ((System.currentTimeMillis() % (long) pulsePeriodMs) / pulsePeriodMs * Math.PI * 2));
		float dark = 0.38f + 0.2f * (1f - night);
		float red = 0.22f + 0.45f * night * (0.4f + 0.6f * pulse);

		VertexConsumerProvider real = ctx.consumers();
		VertexConsumerProvider tinted = layer -> new TintingVertexConsumer(real.getBuffer(layer), dark, red);

		Vec3d cp = ctx.camera().getPos();
		MatrixStack m = ctx.matrixStack();
		EntityRenderDispatcher disp = mc.getEntityRenderDispatcher();

		m.push();
		m.translate(fig.x - cp.x, fig.y - cp.y, fig.z - cp.z);
		m.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(roll));
		m.scale(sx, sy, sx);
		m.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(yawDelta));
		disp.render(p, 0, 0, 0, 0f, td, m, tinted, LightmapTextureManager.pack(2, 3));
		m.pop();
	}
}

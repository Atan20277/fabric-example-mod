package com.themirror.mixin;

import com.themirror.client.MirrorReflection;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldRenderer.class)
public abstract class WorldRendererMixin {
	/** While the demon is active the real player is hidden inside the mirror pass; the distorted copy replaces them. */
	@Inject(method = "renderEntity", at = @At("HEAD"), cancellable = true)
	private void themirror$hidePlayer(Entity entity, double cx, double cy, double cz, float tickDelta,
									  MatrixStack matrices, VertexConsumerProvider consumers, CallbackInfo ci) {
		if (MirrorReflection.hidePlayer(entity)) {
			ci.cancel();
		}
	}
}

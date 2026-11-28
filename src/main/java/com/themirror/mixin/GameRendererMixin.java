package com.themirror.mixin;

import com.themirror.client.MirrorReflection;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
	/** Render the mirror's extra world pass BEFORE the normal world pass of this frame. */
	@Inject(method = "renderWorld", at = @At("HEAD"))
	private void themirror$mirrorPass(RenderTickCounter tickCounter, CallbackInfo ci) {
		MirrorReflection.renderPass((GameRenderer) (Object) this, tickCounter);
	}
}

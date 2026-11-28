package com.themirror.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Camera.class)
public interface CameraAccessor {
	@Invoker("setRotation")
	void themirror$setRotation(float yaw, float pitch);

	@Invoker("setPos")
	void themirror$setPos(Vec3d pos);
}

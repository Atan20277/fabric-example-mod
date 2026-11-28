package com.themirror;

import net.fabricmc.api.ModInitializer;
import com.themirror.registry.ModBlockEntities;
import com.themirror.registry.ModBlocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class TheMirrorMod implements ModInitializer {
	public static final String MOD_ID = "the_mirror";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("[The Mirror] v2: real reflection + night horror");
		ModBlocks.register();
		ModBlockEntities.register();
	}
}

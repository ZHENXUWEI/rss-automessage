package cn.islys;

import net.fabricmc.api.ModInitializer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class RSsAutoMessage implements ModInitializer {
	public static final String MOD_ID = "rss-automessage";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Initializing RS's AutoMessage");
	}
}

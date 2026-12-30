package com.pugoffical.pugauction;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;

public class PugAuctionClient implements ClientModInitializer {
	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("pugauction", path);
	}

	@Override
	public void onInitializeClient() {
		KeyMapping.Category category = KeyMapping.Category.register(id("main"));
		KeyMapping open = KeyMappingHelper.registerKeyMapping(new KeyMapping(
				"key.pugauction.open", InputConstants.Type.KEYBOARD, InputConstants.KEY_N, category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (open.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) client.gui.setScreen(new AuctionScreen());
			}
			if (client.player != null) Show.tick();
			FloatingPrize.tick(client);
		});

		ClientReceiveMessageEvents.CHAT.register((message, signed, sender, type, time) ->
				Show.chatLine(message.getString(), sender == null ? null : sender.name()));
		ClientReceiveMessageEvents.GAME.register((message, overlay) -> {
			if (!overlay) Show.chatLine(message.getString(), null);
		});

		HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, id("card"), (graphics, delta) -> AuctionHud.draw(graphics));
	}
}

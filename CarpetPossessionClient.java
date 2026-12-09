package com.carpetpossession.client;

import com.carpetpossession.net.InputPayload;
import com.carpetpossession.net.StatePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

/**
 * Client side: while possessing, (1) the camera is the fake player, (2) the movement keys are read and
 * sent to the server, and (3) those keys are hidden from your real player for the tick so your body
 * does not walk away.
 */
public class CarpetPossessionClient implements ClientModInitializer {
	private static boolean active = false;
	private static int fakeEntityId = -1;
	private static float savedYaw, savedPitch;
	private static boolean[] hidden = null; // saved key states while hidden this tick

	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(StatePayload.TYPE, (payload, context) -> {
			Minecraft mc = context.client();
			if (payload.active()) {
				active = true;
				fakeEntityId = payload.entityId();
				if (mc.player != null) { savedYaw = mc.player.getYRot(); savedPitch = mc.player.getXRot(); }
				attachCamera(mc);
			} else {
				deactivate(mc);
			}
		});

		ClientTickEvents.START_CLIENT_TICK.register(mc -> {
			if (!active || mc.player == null || mc.level == null) return;
			Entity fake = mc.level.getEntity(fakeEntityId);
			if (fake == null) { // fake is outside the range your client can see
				mc.player.sendSystemMessage(Component.literal("[Carpet Possession] The fake player is out of your view range - releasing."));
				ClientPlayNetworking.send(new InputPayload(InputPayload.RELEASE, 0, 0));
				deactivate(mc);
				return;
			}
			if (mc.getCameraEntity() != fake) mc.setCameraEntity(fake);

			KeyMapping[] keys = movementKeys(mc);
			int flags = 0;
			if (keys[0].isDown()) flags |= InputPayload.FORWARD;
			if (keys[1].isDown()) flags |= InputPayload.BACK;
			if (keys[2].isDown()) flags |= InputPayload.LEFT;
			if (keys[3].isDown()) flags |= InputPayload.RIGHT;
			if (keys[4].isDown()) flags |= InputPayload.JUMP;
			if (mc.options.keyShift.isDown()) flags |= InputPayload.SNEAK;
			if (mc.options.keySprint.isDown()) flags |= InputPayload.SPRINT;
			ClientPlayNetworking.send(new InputPayload(flags, mc.player.getYRot(), mc.player.getXRot()));

			// Hide the movement keys from the real player for this tick.
			hidden = new boolean[keys.length];
			for (int i = 0; i < keys.length; i++) { hidden[i] = keys[i].isDown(); keys[i].setDown(false); }
		});

		ClientTickEvents.END_CLIENT_TICK.register(mc -> {
			if (hidden != null) { // give the keys back so the next tick reads real state
				KeyMapping[] keys = movementKeys(mc);
				for (int i = 0; i < keys.length; i++) keys[i].setDown(hidden[i]);
				hidden = null;
			}
		});
	}

	private static KeyMapping[] movementKeys(Minecraft mc) {
		return new KeyMapping[] { mc.options.keyUp, mc.options.keyDown, mc.options.keyLeft, mc.options.keyRight, mc.options.keyJump };
	}

	private static void attachCamera(Minecraft mc) {
		if (mc.level == null) return;
		Entity fake = mc.level.getEntity(fakeEntityId);
		if (fake != null) {
			mc.setCameraEntity(fake);
			if (mc.player != null) { mc.player.setYRot(fake.getYRot()); mc.player.setXRot(fake.getXRot()); }
		}
	}

	private static void deactivate(Minecraft mc) {
		active = false;
		fakeEntityId = -1;
		if (hidden != null && mc.options != null) {
			KeyMapping[] keys = movementKeys(mc);
			for (int i = 0; i < keys.length; i++) keys[i].setDown(hidden[i]);
			hidden = null;
		}
		if (mc.player != null) {
			mc.setCameraEntity(mc.player);
			mc.player.setYRot(savedYaw);
			mc.player.setXRot(savedPitch);
		}
	}
}

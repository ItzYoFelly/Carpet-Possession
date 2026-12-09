package com.carpetpossession;

import carpet.CarpetSettings;
import carpet.fakes.ServerPlayerInterface;
import carpet.helpers.EntityPlayerActionPack;
import carpet.helpers.EntityPlayerActionPack.Action;
import carpet.helpers.EntityPlayerActionPack.ActionType;
import carpet.patches.EntityPlayerMPFake;
import carpet.utils.CommandHelper;
import com.carpetpossession.net.InputPayload;
import com.carpetpossession.net.StatePayload;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public class CarpetPossession implements ModInitializer {

	private static final class Session {
		final UUID fakeId;
		InputPayload input = new InputPayload(0, 0f, 0f);
		boolean gotInput = false;
		boolean sneak, sprint, jump;
		Session(UUID fakeId) { this.fakeId = fakeId; }
	}

	private static final Map<UUID, Session> SESSIONS = new HashMap<>();

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.clientboundPlay().register(StatePayload.TYPE, StatePayload.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(InputPayload.TYPE, InputPayload.CODEC);

		ServerPlayNetworking.registerGlobalReceiver(InputPayload.TYPE, (payload, context) -> {
			ServerPlayer player = context.player();
			Session s = SESSIONS.get(player.getUUID());
			if (s == null) return;
			if (payload.has(InputPayload.RELEASE)) {
				release(player.level().getServer(), player, "Released.");
				return;
			}
			s.input = payload;
			s.gotInput = true;
		});

		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			dispatcher.register(Commands.literal("possess")
					.requires(src -> CommandHelper.canUseCommand(src, CarpetSettings.commandPlayer))
					.then(Commands.argument("name", StringArgumentType.word())
							.suggests((c, b) -> SharedSuggestionProvider.suggest(
									c.getSource().getServer().getPlayerList().getPlayers().stream()
											.filter(p -> p instanceof EntityPlayerMPFake)
											.map(p -> p.getName().getString()), b))
							.executes(c -> possess(c.getSource(), StringArgumentType.getString(c, "name")))));
			dispatcher.register(Commands.literal("unpossess")
					.requires(src -> CommandHelper.canUseCommand(src, CarpetSettings.commandPlayer))
					.executes(c -> unpossess(c.getSource())));
		});

		ServerTickEvents.START_SERVER_TICK.register(CarpetPossession::tick);
	}

	private static int possess(CommandSourceStack source, String name) throws CommandSyntaxException {
		ServerPlayer me = source.getPlayerOrException();
		MinecraftServer server = source.getServer();
		if (SESSIONS.containsKey(me.getUUID())) {
			source.sendFailure(Component.literal("You are already possessing a player. Use /unpossess first."));
			return 0;
		}
		ServerPlayer target = server.getPlayerList().getPlayerByName(name);
		if (!(target instanceof EntityPlayerMPFake)) {
			source.sendFailure(Component.literal("'" + name + "' is not a Carpet fake player. Spawn one with /player " + name + " spawn"));
			return 0;
		}
		for (Session other : SESSIONS.values()) {
			if (other.fakeId.equals(target.getUUID())) {
				source.sendFailure(Component.literal(name + " is already possessed by someone else."));
				return 0;
			}
		}
		SESSIONS.put(me.getUUID(), new Session(target.getUUID()));
		ServerPlayNetworking.send(me, new StatePayload(true, target.getId()));
		source.sendSuccess(() -> Component.literal("Possessing " + name
				+ ". Your body stays here and is NOT protected. /unpossess to return."), false);
		return 1;
	}

	private static int unpossess(CommandSourceStack source) throws CommandSyntaxException {
		ServerPlayer me = source.getPlayerOrException();
		if (!SESSIONS.containsKey(me.getUUID())) {
			source.sendFailure(Component.literal("You are not possessing anyone."));
			return 0;
		}
		release(source.getServer(), me, "Released.");
		return 1;
	}

	private static void release(MinecraftServer server, ServerPlayer me, String message) {
		Session s = SESSIONS.remove(me.getUUID());
		if (s == null) return;
		ServerPlayer fake = server.getPlayerList().getPlayer(s.fakeId);
		if (fake instanceof EntityPlayerMPFake) {
			EntityPlayerActionPack ap = ((ServerPlayerInterface) fake).getActionPack();
			ap.stopMovement();
			ap.start(ActionType.JUMP, null);
		}
		ServerPlayNetworking.send(me, new StatePayload(false, -1));
		me.sendSystemMessage(Component.literal(message));
	}

	private static void tick(MinecraftServer server) {
		if (SESSIONS.isEmpty()) return;
		for (UUID meId : java.util.List.copyOf(SESSIONS.keySet())) {
			Session s = SESSIONS.get(meId);
			ServerPlayer me = server.getPlayerList().getPlayer(meId);
			if (me == null) {
				ServerPlayer f = server.getPlayerList().getPlayer(s.fakeId);
				if (f instanceof EntityPlayerMPFake) {
					((ServerPlayerInterface) f).getActionPack().stopMovement();
					((ServerPlayerInterface) f).getActionPack().start(ActionType.JUMP, null);
				}
				SESSIONS.remove(meId);
				continue;
			}
			ServerPlayer fake = server.getPlayerList().getPlayer(s.fakeId);
			if (!(fake instanceof EntityPlayerMPFake) || fake.isRemoved()) {
				release(server, me, "The fake player is gone - possession ended.");
				continue;
			}
			if (!s.gotInput) continue;
			apply(s, fake);
		}
	}

	private static void apply(Session s, ServerPlayer fake) {
		EntityPlayerActionPack ap = ((ServerPlayerInterface) fake).getActionPack();
		InputPayload in = s.input;

		float forward = (in.has(InputPayload.FORWARD) ? 1f : 0f) - (in.has(InputPayload.BACK) ? 1f : 0f);
		float strafe = (in.has(InputPayload.LEFT) ? 1f : 0f) - (in.has(InputPayload.RIGHT) ? 1f : 0f);
		ap.setForward(forward);
		ap.setStrafing(strafe);

		boolean wantSneak = in.has(InputPayload.SNEAK);
		boolean wantSprint = in.has(InputPayload.SPRINT) && forward > 0 && !wantSneak;
		if (wantSneak != s.sneak) { ap.setSneaking(wantSneak); s.sneak = wantSneak; }
		if (wantSprint != s.sprint) { ap.setSprinting(wantSprint); s.sprint = wantSprint; }

		boolean wantJump = in.has(InputPayload.JUMP);
		if (wantJump != s.jump) {
			ap.start(ActionType.JUMP, wantJump ? Action.continuous() : null);
			s.jump = wantJump;
		}

		ap.look(in.yaw(), in.pitch());
		fake.setYHeadRot(in.yaw());
	}
                          }

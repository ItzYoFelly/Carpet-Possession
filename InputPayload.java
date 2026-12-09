package com.carpetpossession.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client -> server: current key state (bit flags) plus the player's view angles. */
public record InputPayload(int flags, float yaw, float pitch) implements CustomPacketPayload {
	public static final int FORWARD = 1, BACK = 1 << 1, LEFT = 1 << 2, RIGHT = 1 << 3,
			JUMP = 1 << 4, SNEAK = 1 << 5, SPRINT = 1 << 6, RELEASE = 1 << 7;

	public static final Identifier ID = Identifier.fromNamespaceAndPath("carpetpossession", "input");
	public static final CustomPacketPayload.Type<InputPayload> TYPE = new CustomPacketPayload.Type<>(ID);
	public static final StreamCodec<RegistryFriendlyByteBuf, InputPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.INT, InputPayload::flags,
			ByteBufCodecs.FLOAT, InputPayload::yaw,
			ByteBufCodecs.FLOAT, InputPayload::pitch,
			InputPayload::new);

	public boolean has(int flag) { return (flags & flag) != 0; }

	@Override
	public Type<? extends CustomPacketPayload> type() { return TYPE; }
}

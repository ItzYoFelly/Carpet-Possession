package com.carpetpossession.net;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server -> client: possession started (with the fake player's entity id) or ended. */
public record StatePayload(boolean active, int entityId) implements CustomPacketPayload {
	public static final Identifier ID = Identifier.fromNamespaceAndPath("carpetpossession", "state");
	public static final CustomPacketPayload.Type<StatePayload> TYPE = new CustomPacketPayload.Type<>(ID);
	public static final StreamCodec<RegistryFriendlyByteBuf, StatePayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, StatePayload::active,
			ByteBufCodecs.INT, StatePayload::entityId,
			StatePayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() { return TYPE; }
}

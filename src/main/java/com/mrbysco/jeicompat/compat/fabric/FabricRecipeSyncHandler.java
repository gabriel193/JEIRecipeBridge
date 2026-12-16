package com.mrbysco.jeicompat.compat.fabric;

import com.mrbysco.jeicompat.JEIRecipeBridgePlugin;
import com.mrbysco.jeicompat.RecipeFilter;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.HandlerNames;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.network.protocol.game.ClientboundUpdateRecipesPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeSerializer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Sends {@code fabric:recipe_sync} right before every {@link ClientboundUpdateRecipesPacket}.
 * <p>
 * Fabric API (and JEI on Fabric) only use synchronized recipes that arrive before that packet:
 * JEI starts when the client handles it and does not restart when recipes arrive later. On a
 * Fabric server the payload is sent from the same spot, so this mirrors it, including after
 * {@code /reload}.
 */
public final class FabricRecipeSyncHandler extends ChannelDuplexHandler {
	public static final String NAME = "jeirecipebridge_fabric_recipe_sync";
	private static final Identifier CHANNEL_ID = Identifier.fromNamespaceAndPath("fabric", "recipe_sync");

	private final Set<Identifier> supportedSerializers;

	private FabricRecipeSyncHandler(Set<Identifier> supportedSerializers) {
		this.supportedSerializers = supportedSerializers;
	}

	/** Installs (or replaces) the handler for a connection whose client listed the serializers it accepts. */
	public static void install(Channel channel, Set<Identifier> supportedSerializers) {
		channel.eventLoop().execute(() -> {
			if (!channel.isOpen()) {
				return;
			}
			var pipeline = channel.pipeline();
			if (pipeline.get(NAME) != null) {
				pipeline.remove(NAME);
			}
			if (supportedSerializers.isEmpty()) {
				return;
			}
			pipeline.addBefore(HandlerNames.PACKET_HANDLER, NAME, new FabricRecipeSyncHandler(supportedSerializers));
		});
	}

	public static boolean isInstalled(Channel channel) {
		return channel.pipeline().get(NAME) != null;
	}

	@Override
	public void write(ChannelHandlerContext ctx, Object msg, ChannelPromise promise) throws Exception {
		if (msg instanceof ClientboundUpdateRecipesPacket) {
			try {
				byte[] payload = encode(MinecraftServer.getServer(), this.supportedSerializers);
				if (payload != null) {
					ctx.write(new ClientboundCustomPayloadPacket(new DiscardedPayload(CHANNEL_ID, payload)), ctx.voidPromise());
					JEIRecipeBridgePlugin.LOGGER.info("Sent Fabric recipe sync ({} bytes, {} serializers accepted) to {}", payload.length, this.supportedSerializers.size(), ctx.channel().remoteAddress());
				} else {
					JEIRecipeBridgePlugin.LOGGER.info("No recipes match the {} serializers accepted by {}", this.supportedSerializers.size(), ctx.channel().remoteAddress());
				}
			} catch (RuntimeException | LinkageError exception) {
				JEIRecipeBridgePlugin.LOGGER.error("Failed to send Fabric recipe sync to {}", ctx.channel().remoteAddress(), exception);
			}
		}
		super.write(ctx, msg, promise);
	}

	/** Encodes the recipes whose serializer the client supports, or returns {@code null} if there are none. */
	public static byte[] encode(MinecraftServer server, Set<Identifier> supportedSerializers) {
		RecipeMap recipeMap = server.getRecipeManager().recipes;
		Map<RecipeSerializer<?>, List<RecipeHolder<?>>> bySerializer = new LinkedHashMap<>();
		for (RecipeHolder<?> holder : recipeMap.values()) {
			if (RecipeFilter.isHidden(holder)) {
				continue;
			}
			RecipeSerializer<?> serializer = holder.value().getSerializer();
			Identifier serializerId = BuiltInRegistries.RECIPE_SERIALIZER.getKey(serializer);
			if (serializerId != null && supportedSerializers.contains(serializerId)) {
				bySerializer.computeIfAbsent(serializer, key -> new ArrayList<>()).add(holder);
			}
		}
		if (bySerializer.isEmpty()) {
			return null;
		}

		List<FabricRecipeSyncPayload.Entry> entries = new ArrayList<>(bySerializer.size());
		bySerializer.forEach((serializer, recipes) -> entries.add(new FabricRecipeSyncPayload.Entry(serializer, recipes)));

		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
		try {
			FabricRecipeSyncPayload.CODEC.encode(buffer, new FabricRecipeSyncPayload(entries));
			byte[] bytes = new byte[buffer.writerIndex()];
			buffer.getBytes(0, bytes);
			return bytes;
		} finally {
			buffer.release();
		}
	}
}

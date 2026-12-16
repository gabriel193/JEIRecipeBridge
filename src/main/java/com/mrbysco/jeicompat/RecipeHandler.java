package com.mrbysco.jeicompat;

import com.mrbysco.jeicompat.compat.fabric.FabricRecipeSyncHandler;
import com.mrbysco.jeicompat.compat.fabric.FabricSupportedRecipeSerializersPayload;
import com.mrbysco.jeicompat.compat.neoforge.NeoforgeRecipeSyncPayload;
import io.netty.buffer.Unpooled;
import io.netty.channel.Channel;
import io.papermc.paper.connection.PaperCommonConnection;
import io.papermc.paper.connection.PlayerConfigurationConnection;
import io.papermc.paper.connection.PlayerConnection;
import io.papermc.paper.event.connection.configuration.PlayerConnectionInitialConfigureEvent;
import io.papermc.paper.event.connection.configuration.PlayerConnectionReconfigureEvent;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.network.protocol.common.custom.DiscardedPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.tags.TagNetworkSerialization;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.item.crafting.RecipeType;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;

public class RecipeHandler implements Listener, PluginMessageListener {
	private static final Field PACKET_LISTENER_FIELD = resolvePacketListenerField();

	private final JEIRecipeBridgePlugin plugin;

	public RecipeHandler(JEIRecipeBridgePlugin plugin) {
		this.plugin = plugin;
	}

	/*
	 * Paper only announces plugin channels (minecraft:register) once the player is in the PLAY
	 * phase. Fabric API only sends fabric:recipe_sync/supported_serializers during CONFIGURATION,
	 * and only if the server announced that channel, so announce it here, before the client
	 * receives ClientboundSelectKnownPacks.
	 */
	@EventHandler
	public void onInitialConfigure(PlayerConnectionInitialConfigureEvent event) {
		announceSupportedSerializersChannel(event.getConnection());
	}

	@EventHandler
	public void onReconfigure(PlayerConnectionReconfigureEvent event) {
		announceSupportedSerializersChannel(event.getConnection());
	}

	private static void announceSupportedSerializersChannel(PlayerConfigurationConnection connection) {
		try {
			ServerCommonPacketListenerImpl listener = packetListener(connection);
			if (listener != null) {
				byte[] channels = FabricSupportedRecipeSerializersPayload.CHANNEL.getBytes(StandardCharsets.UTF_8);
				listener.send(new ClientboundCustomPayloadPacket(new DiscardedPayload(ServerCommonPacketListenerImpl.CUSTOM_REGISTER, channels)));
			}
		} catch (RuntimeException | LinkageError exception) {
			JEIRecipeBridgePlugin.LOGGER.error("Failed to announce the Fabric recipe sync channel", exception);
		}
	}

	@EventHandler
	public void onJoin(PlayerJoinEvent event) {
		final Player originalPlayer = event.getPlayer();
		final ServerPlayer player = ((CraftPlayer) originalPlayer).getHandle();

		// Fabric: the recipes were already sent right before ClientboundUpdateRecipesPacket.
		if (FabricRecipeSyncHandler.isInstalled(player.connection.connection.channel)) {
			sendSyncMessage(originalPlayer);
			return;
		}

		final String brand = originalPlayer.getClientBrandName();
		if (brand == null || !brand.equalsIgnoreCase("neoforge")) {
			return; // Vanilla or unknown client: do not send any custom payload
		}

		try {
			final MinecraftServer server = player.level().getServer();
			sendNeoForgePayload(player, server, server.getRecipeManager().recipes);
			sendSyncMessage(originalPlayer);
		} catch (RuntimeException | LinkageError exception) {
			JEIRecipeBridgePlugin.LOGGER.error("Failed to sync JEI recipes to player '{}' with client brand '{}'", originalPlayer.getName(), brand, exception);
		}
	}

	@Override
	public void onPluginMessageReceived(String channel, Player player, byte[] message) {
		// Fabric sends supported serializers during the configuration phase, before a Bukkit Player exists.
	}

	@Override
	public void onPluginMessageReceived(String channel, PlayerConnection connection, byte[] message) {
		if (!FabricSupportedRecipeSerializersPayload.CHANNEL.equals(channel) || !(connection instanceof PlayerConfigurationConnection)) {
			return;
		}

		try {
			Set<Identifier> supported = FabricSupportedRecipeSerializersPayload.decode(message);
			Channel nettyChannel = nettyChannel(connection);
			if (nettyChannel != null) {
				FabricRecipeSyncHandler.install(nettyChannel, supported);
			}
		} catch (RuntimeException | LinkageError exception) {
			JEIRecipeBridgePlugin.LOGGER.error("Failed to handle Fabric supported recipe serializers", exception);
		}
	}

	private static Channel nettyChannel(PlayerConnection connection) {
		ServerCommonPacketListenerImpl listener = packetListener(connection);
		return listener == null ? null : listener.connection.channel;
	}

	private static ServerCommonPacketListenerImpl packetListener(PlayerConnection connection) {
		if (!(connection instanceof PaperCommonConnection<?> common)) {
			return null;
		}
		try {
			return (ServerCommonPacketListenerImpl) PACKET_LISTENER_FIELD.get(common);
		} catch (IllegalAccessException exception) {
			throw new IllegalStateException("Cannot access the player's connection", exception);
		}
	}

	private static Field resolvePacketListenerField() {
		try {
			Field field = PaperCommonConnection.class.getDeclaredField("packetListener");
			field.setAccessible(true);
			return field;
		} catch (NoSuchFieldException exception) {
			throw new ExceptionInInitializerError(exception);
		}
	}

	private void sendSyncMessage(Player player) {
		if (!plugin.getConfig().getBoolean("show-sync-message", false)) {
			return;
		}
		String message = plugin.getConfig().getString("sync-message", "");
		if (message != null && !message.isBlank()) {
			player.sendMessage(MiniMessage.miniMessage().deserialize(message));
		}
	}

	private static void sendNeoForgePayload(ServerPlayer player, MinecraftServer server, RecipeMap recipeMap) {
		RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), server.registryAccess());
		try {
			List<RecipeType<?>> allRecipeTypes = BuiltInRegistries.RECIPE_TYPE.stream().toList();
			var payload = NeoforgeRecipeSyncPayload.create(allRecipeTypes, recipeMap);
			NeoforgeRecipeSyncPayload.STREAM_CODEC.encode(buffer, payload);

			byte[] bytes = new byte[buffer.writerIndex()];
			buffer.getBytes(0, bytes);

			player.connection.send(new ClientboundCustomPayloadPacket(new DiscardedPayload(Identifier.fromNamespaceAndPath("neoforge", "recipe_content"), bytes)));
			player.connection.send(new ClientboundUpdateTagsPacket(TagNetworkSerialization.serializeTagsToNetwork(server.registries())));
		} finally {
			buffer.release();
		}
	}
}

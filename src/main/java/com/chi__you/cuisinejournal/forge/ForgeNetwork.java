package com.chi__you.cuisinejournal.forge;

import com.chi__you.cuisinejournal.Constants;
import com.chi__you.cuisinejournal.CuisineJournalLog;
import com.chi__you.cuisinejournal.client.ClientPacketHandler;
import com.chi__you.cuisinejournal.network.CuisineJournalPacket;
import com.chi__you.cuisinejournal.network.Network;
import com.chi__you.cuisinejournal.network.PacketFragments;
import com.chi__you.cuisinejournal.network.PacketSafety;
import com.chi__you.cuisinejournal.network.RequestBudget;
import com.chi__you.cuisinejournal.network.ServerPacketHandler;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.registration.HandlerThread;

/** NeoForge payload transport; packet IDs, safety and reassembly stay domain-owned. */
public final class ForgeNetwork implements Network.Transport {
    private static final String PROTOCOL = "1.21.1-51";
    private static final AtomicLong TRANSFERS = new AtomicLong();
    private static final RequestBudget<UUID> INBOUND = new RequestBudget<>();
    private static boolean registered;

    private ForgeNetwork() {}

    private record Envelope(ResourceLocation id, byte[] payload) implements CustomPacketPayload {
        static final Type<Envelope> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "main"));
        static final StreamCodec<FriendlyByteBuf, Envelope> CODEC = StreamCodec.of(Envelope::encode, Envelope::decode);
        private static void encode(FriendlyByteBuf buffer, Envelope envelope) {
            buffer.writeResourceLocation(envelope.id());
            buffer.writeByteArray(envelope.payload());
        }
        private static Envelope decode(FriendlyByteBuf buffer) {
            return new Envelope(buffer.readResourceLocation(), buffer.readByteArray(PacketSafety.MAX_REQUEST_BYTES));
        }
        @Override public Type<Envelope> type() { return TYPE; }
    }

    private record Fragment(PacketFragments.Frame<ResourceLocation> frame) implements CustomPacketPayload {
        static final Type<Fragment> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "fragment"));
        static final StreamCodec<FriendlyByteBuf, Fragment> CODEC = StreamCodec.of(Fragment::encode, Fragment::decode);
        private static void encode(FriendlyByteBuf buffer, Fragment value) {
            var frame = value.frame();
            frame.validate();
            buffer.writeResourceLocation(frame.key());
            buffer.writeLong(frame.transfer());
            buffer.writeVarInt(frame.totalBytes());
            buffer.writeVarInt(frame.index());
            buffer.writeByteArray(frame.data());
        }
        private static Fragment decode(FriendlyByteBuf buffer) {
            var frame = new PacketFragments.Frame<>(buffer.readResourceLocation(), buffer.readLong(),
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readByteArray(PacketFragments.CHUNK_BYTES));
            frame.validate();
            return new Fragment(frame);
        }
        @Override public Type<Fragment> type() { return TYPE; }
    }

    public static void register(IEventBus modBus) {
        if (registered) return;
        registered = true;
        modBus.addListener(ForgeNetwork::registerPayloads);
        Network.useTransport(new ForgeNetwork());
        ServerPacketHandler.install();
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(PROTOCOL).executesOn(HandlerThread.NETWORK);
        registrar.playBidirectional(Envelope.TYPE, Envelope.CODEC, ForgeNetwork::receive);
        registrar.playToClient(Fragment.TYPE, Fragment.CODEC, ForgeNetwork::receiveFragment);
    }

    private static final class ClientTransfers {
        static final PacketFragments.Receiver<ResourceLocation> RECEIVER = new PacketFragments.Receiver<>(
                () -> System.nanoTime() / 1_000_000,
                id -> {
                    CuisineJournalLog.LOGGER.warn("Journal sync incomplete: {}", id);
                    com.chi__you.cuisinejournal.client.ClientJournalState.syncFailed(id);
                });
    }

    public static void clientTick() { ClientTransfers.RECEIVER.expire(); }
    public static void clearClientTransfers() { ClientTransfers.RECEIVER.clear(); }
    public static void forgetInbound(UUID player) { INBOUND.remove(player); }
    public static void clearInbound() { INBOUND.clear(); }

    private static void receiveFragment(Fragment fragment, IPayloadContext context) {
        if (context.flow() != PacketFlow.CLIENTBOUND || FMLEnvironment.dist != Dist.CLIENT) {
            context.disconnect(Component.literal("Invalid Cuisine Journal fragment direction"));
            return;
        }
        context.enqueueWork(() -> {
            var frame = fragment.frame();
            if (!PacketSafety.allowed(frame.key(), false)) {
                context.disconnect(Component.literal("Invalid Cuisine Journal fragment ID"));
                return;
            }
            try {
                byte[] complete = ClientTransfers.RECEIVER.accept(frame);
                if (complete == null) return;
                var buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(complete), context.player().registryAccess());
                try {
                    var packet = Network.decode(frame.key(), buffer);
                    if (packet == null || buffer.isReadable()) {
                        com.chi__you.cuisinejournal.client.ClientJournalState.syncFailed(frame.key());
                        return;
                    }
                    ClientPacketHandler.handle(packet);
                } finally { buffer.release(); }
            } catch (RuntimeException failure) {
                CuisineJournalLog.LOGGER.warn("Discarding journal transfer {}", frame.key(), failure);
                com.chi__you.cuisinejournal.client.ClientJournalState.syncFailed(frame.key());
            }
        });
    }

    private static void receive(Envelope envelope, IPayloadContext context) {
        boolean toServer = context.flow() == PacketFlow.SERVERBOUND;
        if (!PacketSafety.allowed(envelope.id(), toServer)
                || envelope.payload().length > PacketSafety.MAX_REQUEST_BYTES) {
            context.disconnect(Component.literal("Invalid Cuisine Journal packet direction or size"));
            return;
        }
        if (toServer && (!(context.player() instanceof ServerPlayer sender)
                || !INBOUND.allow(sender.getUUID(), "queue", System.nanoTime() / 1_000_000, 0))) return;
        context.enqueueWork(() -> {
            var buffer = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(envelope.payload()), context.player().registryAccess());
            CuisineJournalPacket packet;
            try {
                packet = Network.decode(envelope.id(), buffer);
                if (buffer.isReadable()) packet = null;
            } finally { buffer.release(); }
            if (packet == null) {
                context.disconnect(Component.literal("Malformed Cuisine Journal packet"));
            } else if (toServer && context.player() instanceof ServerPlayer sender) {
                ServerPacketHandler.handle(sender, packet);
            } else if (FMLEnvironment.dist == Dist.CLIENT) {
                ClientPacketHandler.handle(packet);
            }
        });
    }

    private static Envelope wrap(CuisineJournalPacket packet, RegistryAccess registries) {
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        try {
            packet.write(buffer);
            byte[] payload = new byte[buffer.readableBytes()];
            buffer.readBytes(payload);
            return new Envelope(packet.id(), payload);
        } finally { buffer.release(); }
    }

    @Override public void toPlayer(ServerPlayer player, CuisineJournalPacket packet) {
        Envelope envelope = wrap(packet, player.registryAccess());
        if (envelope.payload().length > PacketFragments.MAX_BYTES)
            throw new IllegalArgumentException("Cuisine Journal transfer exceeds 32 MiB: " + packet.id());
        for (var frame : PacketFragments.split(envelope.id(), TRANSFERS.incrementAndGet(), envelope.payload()))
            PacketDistributor.sendToPlayer(player, new Fragment(frame));
    }

    @Override public void toServer(CuisineJournalPacket packet) {
        Envelope envelope = wrap(packet, com.chi__you.cuisinejournal.client.ClientConnectionRegistries.current());
        if (envelope.payload().length > PacketSafety.MAX_REQUEST_BYTES)
            throw new IllegalArgumentException("Cuisine Journal request exceeds supported size");
        PacketDistributor.sendToServer(envelope);
    }
}

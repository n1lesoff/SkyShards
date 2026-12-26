package dev.arsenal;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/** Пакеты: клиент просит выстрел и перезарядку, сервер всё проверяет и рассылает эффекты. */
public final class Net {
	public record Fire(float pitch, float yaw, boolean aiming) implements CustomPacketPayload {
		public static final Type<Fire> TYPE = new Type<>(Arsenal.id("fire"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Fire> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Fire::pitch, ByteBufCodecs.FLOAT, Fire::yaw, ByteBufCodecs.BOOL, Fire::aiming, Fire::new);

		@Override
		public Type<Fire> type() {
			return TYPE;
		}
	}

	public record Reload(boolean start) implements CustomPacketPayload {
		public static final Type<Reload> TYPE = new Type<>(Arsenal.id("reload"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Reload> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, Reload::start, Reload::new);

		@Override
		public Type<Reload> type() {
			return TYPE;
		}
	}

	/** Перезарядка началась (или прервана, если 0). */
	public record Reloading(int ticks) implements CustomPacketPayload {
		public static final Type<Reloading> TYPE = new Type<>(Arsenal.id("reloading"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Reloading> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Reloading::ticks, Reloading::new);

		@Override
		public Type<Reloading> type() {
			return TYPE;
		}
	}

	/** След пули от дула до точки попадания. */
	public record Tracer(float x, float y, float z, float dx, float dy, float dz) implements CustomPacketPayload {
		public static final Type<Tracer> TYPE = new Type<>(Arsenal.id("tracer"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Tracer> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Tracer::x, ByteBufCodecs.FLOAT, Tracer::y, ByteBufCodecs.FLOAT, Tracer::z,
			ByteBufCodecs.FLOAT, Tracer::dx, ByteBufCodecs.FLOAT, Tracer::dy, ByteBufCodecs.FLOAT, Tracer::dz, Tracer::new);

		public static Tracer of(Vec3 from, Vec3 to) {
			return new Tracer((float) from.x, (float) from.y, (float) from.z, (float) (to.x - from.x), (float) (to.y - from.y), (float) (to.z - from.z));
		}

		@Override
		public Type<Tracer> type() {
			return TYPE;
		}
	}

	/** 1 попадание, 2 в голову, 3 убит. */
	public record Hit(int kind) implements CustomPacketPayload {
		public static final Type<Hit> TYPE = new Type<>(Arsenal.id("hit"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Hit> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Hit::kind, Hit::new);

		@Override
		public Type<Hit> type() {
			return TYPE;
		}
	}

	/** Ослепление светошумовой гранатой, сила 0..1. */
	public record Flash(float power) implements CustomPacketPayload {
		public static final Type<Flash> TYPE = new Type<>(Arsenal.id("flash"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Flash> CODEC = StreamCodec.composite(ByteBufCodecs.FLOAT, Flash::power, Flash::new);

		@Override
		public Type<Flash> type() {
			return TYPE;
		}
	}

	private Net() {
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Fire.TYPE, Fire.CODEC);
		PayloadTypeRegistry.serverboundPlay().register(Reload.TYPE, Reload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Reloading.TYPE, Reloading.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Tracer.TYPE, Tracer.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Hit.TYPE, Hit.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(Flash.TYPE, Flash.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Fire.TYPE, (p, context) -> Shooting.fire(context.player(), p.pitch(), p.yaw(), p.aiming()));
		ServerPlayNetworking.registerGlobalReceiver(Reload.TYPE, (p, context) -> Shooting.reload(context.player()));
	}

	public static void send(ServerPlayer player, CustomPacketPayload payload) {
		if (ServerPlayNetworking.canSend(player, payload.type())) ServerPlayNetworking.send(player, payload);
	}
}

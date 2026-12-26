package dev.skyshards;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Копит осколки. Полный алтарь куёт Звёздный клинок или будит Хранителя. */
public class SkyAltarBlock extends Block {
	public static final int MAX = 8;
	public static final IntegerProperty CHARGE = IntegerProperty.create("charge", 0, MAX);
	private static final VoxelShape SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 6, 16), Block.box(2, 6, 2, 14, 14, 14), Block.box(0, 14, 0, 16, 17, 16));

	public SkyAltarBlock(Properties properties) {
		super(properties);
		registerDefaultState(defaultBlockState().setValue(CHARGE, 0));
	}

	@Override
	protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
		builder.add(CHARGE);
	}

	@Override
	protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
		return SHAPE;
	}

	@Override
	protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
		boolean shard = stack.getItem() == ModContent.STAR_SHARD;
		boolean sword = stack.getItem() == Items.DIAMOND_SWORD;
		boolean blade = stack.getItem() == ModContent.STAR_BLADE;
		if (!shard && !sword && !blade) return InteractionResult.TRY_WITH_EMPTY_HAND;
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;

		int charge = state.getValue(CHARGE);
		Vec3 top = Vec3.atBottomCenterOf(pos).add(0, 1.2, 0);
		if (shard) {
			if (charge >= MAX) {
				sp.sendOverlayMessage(Component.translatable("msg.skyshards.altar.full"));
				return InteractionResult.CONSUME;
			}
			var near = server.getPlayers(p -> !p.isSpectator() && p.isAlive() && p.distanceToSqr(top) < 64);
			boolean together = near.size() > 1;
			charge = Math.min(MAX, charge + (together ? 2 : 1));
			if (together) near.forEach(p -> SkyShards.award(p, "together"));
			stack.consume(1, player);
			server.setBlockAndUpdate(pos, state.setValue(CHARGE, charge));
			server.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.5f, 0.7f + charge * 0.1f);
			server.sendParticles(ParticleTypes.END_ROD, top.x, top.y, top.z, 6 + charge * 2, 0.4, 0.3, 0.4, 0.04);
			if (charge == MAX) server.playSound(null, pos, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.5f, 1.2f);
			sp.sendOverlayMessage(charge == MAX ? Component.translatable("msg.skyshards.altar.full") : Component.translatable("msg.skyshards.altar", charge, MAX));
			return InteractionResult.SUCCESS_SERVER;
		}
		if (charge < MAX) {
			sp.sendOverlayMessage(Component.translatable("msg.skyshards.altar.need", charge, MAX));
			return InteractionResult.CONSUME;
		}
		if (sword) {
			ItemStack result = stack.transmuteCopy(ModContent.STAR_BLADE, 1);
			result.setDamageValue(0);
			player.setItemInHand(hand, result);
			burst(server, pos, state, top);
			return InteractionResult.SUCCESS_SERVER;
		}
		if (server.getDifficulty() == Difficulty.PEACEFUL) {
			sp.sendOverlayMessage(Component.translatable("msg.skyshards.altar.peaceful"));
		} else if (!Starfall.isNight(server)) {
			sp.sendOverlayMessage(Component.translatable("msg.skyshards.altar.night"));
		} else if (KeeperEntity.isAwake(server, top)) {
			sp.sendOverlayMessage(Component.translatable("msg.skyshards.altar.busy"));
		} else {
			Vec3 away = top.subtract(player.position()).horizontal();
			away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
			if (KeeperEntity.summon(server, top.add(away.scale(7)).add(0, 2, 0)) != null) {
				burst(server, pos, state, top);
				return InteractionResult.SUCCESS_SERVER;
			}
		}
		return InteractionResult.CONSUME;
	}

	private static void burst(ServerLevel level, BlockPos pos, BlockState state, Vec3 top) {
		level.setBlockAndUpdate(pos, state.setValue(CHARGE, 0));
		level.playSound(null, pos, SoundEvents.TOTEM_USE, SoundSource.BLOCKS, 1f, 1.3f);
		level.sendParticles(ParticleTypes.END_ROD, top.x, top.y, top.z, 120, 0.3, 0.3, 0.3, 0.35);
		level.sendParticles(ParticleTypes.ELECTRIC_SPARK, top.x, top.y, top.z, 60, 0.6, 0.6, 0.6, 0.4);
	}

	@Override
	protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
		int charge = state.getValue(CHARGE);
		if (player instanceof ServerPlayer sp) {
			sp.sendOverlayMessage(charge == MAX ? Component.translatable("msg.skyshards.altar.full") : Component.translatable("msg.skyshards.altar", charge, MAX));
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
		if (random.nextInt(MAX + 1) < state.getValue(CHARGE)) {
			level.addParticle(ParticleTypes.END_ROD, pos.getX() + 0.5 + random.triangle(0, 0.5), pos.getY() + 1.15, pos.getZ() + 0.5 + random.triangle(0, 0.5), 0, 0.04, 0);
		}
	}

	public static class AltarItem extends BlockItem {
		public AltarItem(Block block, Item.Properties properties) {
			super(block, properties);
		}

		@Override
		public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
			super.appendHoverText(stack, context, display, lines, flag);
			lines.accept(Component.translatable("tooltip.skyshards.sky_altar").withStyle(ChatFormatting.GRAY));
		}
	}
}

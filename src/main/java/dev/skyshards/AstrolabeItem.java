package dev.skyshards;

import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class AstrolabeItem extends Item {
	public AstrolabeItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		player.getCooldowns().addCooldown(player.getItemInHand(hand), 30);
		BlockPos star = nearest(server, player.position());
		if (star == null) {
			sp.sendOverlayMessage(Component.translatable("msg.skyshards.astrolabe.none"));
			return InteractionResult.SUCCESS_SERVER;
		}
		Vec3 to = Vec3.atCenterOf(star).subtract(player.position());
		sp.sendOverlayMessage(Component.translatable("msg.skyshards.astrolabe", Starfall.direction(to), Math.round(to.length())).withStyle(ChatFormatting.AQUA));
		Vec3 eye = player.getEyePosition().add(0, -0.3, 0), dir = to.normalize();
		for (double d = 1; d < Math.min(9, to.length()); d += 0.35) {
			server.sendParticles(ParticleTypes.END_ROD, eye.x + dir.x * d, eye.y + dir.y * d, eye.z + dir.z * d, 1, 0, 0, 0, 0);
		}
		server.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1f, 1.4f);
		return InteractionResult.SUCCESS_SERVER;
	}

	/** Ближайшая звезда, в которой ещё остался метеорит. */
	public static BlockPos nearest(ServerLevel level, Vec3 from) {
		SkyData data = SkyData.get(level);
		for (BlockPos star : List.copyOf(data.meteors)) {
			if (!level.isLoaded(star)) continue;
			boolean left = false;
			for (BlockPos pos : BlockPos.betweenClosed(star.offset(-3, -3, -3), star.offset(3, 3, 3))) {
				if (level.getBlockState(pos).is(ModContent.METEORITE)) {
					left = true;
					break;
				}
			}
			if (!left) data.remove(star);
		}
		return data.meteors.stream().min(Comparator.comparingDouble(p -> p.distToCenterSqr(from))).orElse(null);
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.skyshards.astrolabe").withStyle(ChatFormatting.GRAY));
	}
}

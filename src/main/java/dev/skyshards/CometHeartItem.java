package dev.skyshards;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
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

public class CometHeartItem extends Item {
	private static final int COOLDOWN = 20 * 60 * 10, STARS = 4;

	public CometHeartItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
		if (level.dimension() != Level.OVERWORLD || !Starfall.isNight(server)) {
			sp.sendOverlayMessage(Component.translatable("msg.skyshards.starfall.day"));
			return InteractionResult.CONSUME;
		}
		player.getCooldowns().addCooldown(player.getItemInHand(hand), COOLDOWN);
		Starfall.shower(server, sp, STARS);
		server.getPlayers(p -> true).forEach(p -> p.sendSystemMessage(Component.translatable("msg.skyshards.starfall").withStyle(ChatFormatting.LIGHT_PURPLE)));
		server.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.5, player.getZ(), 80, 0.3, 0.5, 0.3, 0.3);
		server.playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 2f, 1.5f);
		return InteractionResult.SUCCESS_SERVER;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.skyshards.comet_heart").withStyle(ChatFormatting.GRAY));
	}
}

package dev.skyshards;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class StarBladeItem extends Item {
	private static final float NIGHT_BONUS = 3f;

	public StarBladeItem(Properties properties) {
		super(properties);
	}

	/** Рывок в сторону взгляда. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		Vec3 look = player.getLookAngle();
		player.setDeltaMovement(look.x * 1.5, Math.clamp(look.y * 1.1 + 0.25, -0.8, 1.0), look.z * 1.5);
		player.resetFallDistance();
		ItemStack stack = player.getItemInHand(hand);
		player.getCooldowns().addCooldown(stack, 50);
		if (level instanceof ServerLevel server) {
			server.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.8, player.getZ(), 24, 0.3, 0.5, 0.3, 0.08);
			server.playSound(null, player.blockPosition(), SoundEvents.TRIDENT_RIPTIDE_1.value(), SoundSource.PLAYERS, 0.8f, 1.5f);
			stack.hurtAndBreak(1, player, hand);
		}
		return InteractionResult.SUCCESS;
	}

	@Override
	public float getAttackDamageBonus(Entity target, float damage, DamageSource source) {
		return target.level() instanceof ServerLevel level && Starfall.isNight(level) ? NIGHT_BONUS : 0f;
	}

	@Override
	public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
		super.hurtEnemy(stack, target, attacker);
		if (target.level() instanceof ServerLevel level) {
			level.sendParticles(ParticleTypes.END_ROD, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 8, 0.25, 0.3, 0.25, 0.12);
		}
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.skyshards.star_blade").withStyle(ChatFormatting.GRAY));
	}
}

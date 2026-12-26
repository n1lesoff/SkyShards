package dev.arsenal;

import java.util.function.Consumer;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

/** Стрельба идёт не через обычные клики игры, а через {@link Shooting} и пакеты из {@link Net}. */
public class GunItem extends Item {
	public final Gun gun;

	public GunItem(Gun gun, Properties properties) {
		super(properties);
		this.gun = gun;
	}

	public static Gun of(ItemStack stack) {
		return stack.getItem() instanceof GunItem item ? item.gun : null;
	}

	public static int loaded(ItemStack stack) {
		return stack.getOrDefault(ModItems.LOADED, 0);
	}

	/** ПКМ прицеливается, поэтому сам предмет ничего не делает. */
	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		return InteractionResult.CONSUME;
	}

	@Override
	public boolean isBarVisible(ItemStack stack) {
		return loaded(stack) < gun.magazine;
	}

	@Override
	public int getBarWidth(ItemStack stack) {
		return Math.round(13f * loaded(stack) / gun.magazine);
	}

	@Override
	public int getBarColor(ItemStack stack) {
		return 0xF2C14E;
	}

	@Override
	public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> lines, TooltipFlag flag) {
		lines.accept(Component.translatable("tooltip.arsenal.loaded", loaded(stack), gun.magazine).withStyle(ChatFormatting.GRAY));
		lines.accept(Component.translatable("tooltip.arsenal.ammo", gun.ammo.get().getName(new ItemStack(gun.ammo.get()))).withStyle(ChatFormatting.GRAY));
		if (gun.shell == null) {
			String damage = gun.pellets > 1 ? gun.pellets + "×" + trim(gun.damage) : trim(gun.damage);
			lines.accept(Component.translatable("tooltip.arsenal.damage", damage, Math.round(1200 / gun.delay)).withStyle(ChatFormatting.DARK_GREEN));
		}
	}

	private static String trim(float value) {
		return value == Math.round(value) ? Integer.toString(Math.round(value)) : Float.toString(value);
	}
}

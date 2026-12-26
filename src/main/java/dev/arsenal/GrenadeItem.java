package dev.arsenal;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class GrenadeItem extends Item {
	public final ShellEntity.Kind kind;

	public GrenadeItem(ShellEntity.Kind kind, Properties properties) {
		super(properties);
		this.kind = kind;
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (level instanceof ServerLevel server) {
			ShellEntity.launch(server, player, kind, player.getEyePosition().add(0, -0.1, 0), player.getLookAngle().add(0, 0.12, 0).normalize());
			server.playSound(null, player.blockPosition(), ModSounds.get(kind == ShellEntity.Kind.FIRE ? "ignite" : "pin"), SoundSource.PLAYERS, 1f, 1f);
		}
		player.getCooldowns().addCooldown(stack, 18);
		stack.consume(1, player);
		return InteractionResult.SUCCESS;
	}
}

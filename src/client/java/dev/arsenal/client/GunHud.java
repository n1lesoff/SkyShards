package dev.arsenal.client;

import dev.arsenal.Arsenal;
import dev.arsenal.Gun;
import dev.arsenal.GunItem;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class GunHud {
	private static final Identifier SCOPE = Arsenal.id("textures/gui/scope.png");
	private static final int SCOPE_SIZE = 512;

	private GunHud() {
	}

	private static float partial(DeltaTracker delta) {
		return delta.getGameTimeDeltaPartialTick(false);
	}

	/** @return true, если обычный прицел рисовать не надо */
	static boolean crosshair(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		Gun gun = GunClient.held();
		if (gun == null || mc.player == null) return false;
		if (!mc.options.getCameraType().isFirstPerson()) return false;
		int cx = g.guiWidth() / 2, cy = g.guiHeight() / 2;
		float aim = GunClient.aim(partial(delta));
		if (aim < 0.5f && !mc.player.isSpectator()) {
			int gap = Math.round(2 + gun.spreadHip * 1.5f + GunClient.bloom() * 2.5f + (mc.player.isSprinting() ? 5 : 0) - (mc.player.isCrouching() ? 1 : 0)), length = 4, color = 0xE0FFFFFF, shade = 0x60000000;
			for (int i = 0; i < 2; i++) {
				int c = i == 0 ? shade : color, o = i == 0 ? 1 : 0;
				g.fill(cx - gap - length + o, cy + o, cx - gap + o, cy + 1 + o, c);
				g.fill(cx + gap + 1 + o, cy + o, cx + gap + length + 1 + o, cy + 1 + o, c);
				g.fill(cx + o, cy - gap - length + o, cx + 1 + o, cy - gap + o, c);
				g.fill(cx + o, cy + gap + 1 + o, cx + 1 + o, cy + gap + length + 1 + o, c);
			}
			g.fill(cx, cy, cx + 1, cy + 1, color);
		}
		if (GunClient.hitAge < 8) {
			int alpha = (int) (255 * (1 - GunClient.hitAge / 8f)) << 24, c = alpha | (GunClient.hitKind == 3 ? 0xFF4030 : GunClient.hitKind == 2 ? 0xFFC840 : 0xFFFFFF);
			int size = GunClient.hitKind == 3 ? 6 : 5;
			for (int i = 3; i < 3 + size; i++) {
				g.fill(cx - i, cy - i, cx - i + 1, cy - i + 1, c);
				g.fill(cx + i, cy - i, cx + i + 1, cy - i + 1, c);
				g.fill(cx - i, cy + i, cx - i + 1, cy + i + 1, c);
				g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, c);
			}
		}
		return true;
	}

	static void scope(GuiGraphicsExtractor g, DeltaTracker delta) {
		if (!GunClient.scoping() || !Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
		int w = g.guiWidth(), h = g.guiHeight(), size = Math.min(w, h), x = (w - size) / 2, y = (h - size) / 2;
		g.blit(RenderPipelines.GUI_TEXTURED, SCOPE, x, y, 0f, 0f, size, size, SCOPE_SIZE, SCOPE_SIZE, SCOPE_SIZE, SCOPE_SIZE);
		g.fill(0, 0, x, h, 0xFF000000);
		g.fill(x + size, 0, w, h, 0xFF000000);
		g.fill(x, 0, x + size, y, 0xFF000000);
		g.fill(x, y + size, x + size, h, 0xFF000000);
	}

	static void ammo(GuiGraphicsExtractor g, DeltaTracker delta) {
		Minecraft mc = Minecraft.getInstance();
		Gun gun = GunClient.held();
		if (gun == null || mc.player == null || mc.player.isSpectator()) return;
		ItemStack stack = mc.player.getMainHandItem();
		if (GunItem.of(stack) == null) return;
		int loaded = GunItem.loaded(stack), right = g.guiWidth() - 8, bottom = g.guiHeight() - 8;
		String now = Integer.toString(loaded), rest = "/ " + (mc.player.hasInfiniteMaterials() ? "∞" : Integer.toString(count(mc, gun.ammo.get())));
		int color = loaded == 0 ? 0xFFFF5040 : loaded <= gun.magazine / 4 ? 0xFFFFC040 : 0xFFFFFFFF, restWidth = mc.font.width(rest);
		g.text(mc.font, rest, right - restWidth, bottom - 8, 0xFFB8BEC8);
		var pose = g.pose();
		pose.pushMatrix();
		pose.translate(right - restWidth - 4 - mc.font.width(now) * 2, bottom - 15);
		pose.scale(2, 2);
		g.text(mc.font, now, 0, 0, color);
		pose.popMatrix();
		g.item(new ItemStack(gun.ammo.get()), right - restWidth - 26 - mc.font.width(now) * 2, bottom - 16);
		float reload = GunClient.reload(partial(delta));
		if (reload >= 0) {
			int width = 60;
			g.fill(right - width, bottom - 22, right, bottom - 20, 0x90000000);
			g.fill(right - width, bottom - 22, right - width + Math.round(width * reload), bottom - 20, 0xFFF2C14E);
		}
	}

	private static int count(Minecraft mc, Item ammo) {
		var inventory = mc.player.getInventory();
		int n = 0;
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			if (inventory.getItem(i).getItem() == ammo) n += inventory.getItem(i).getCount();
		}
		return n;
	}

	static void flash(GuiGraphicsExtractor g, DeltaTracker delta) {
		float power = GunClient.blindLeft();
		if (power > 0.01f) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Mth.clamp((int) (255 * power), 0, 255) << 24 | 0xFFFFFF);
	}
}

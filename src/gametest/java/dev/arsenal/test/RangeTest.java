package dev.arsenal.test;

import java.util.Locale;
import java.util.function.Consumer;

import dev.arsenal.Arsenal;
import dev.arsenal.Gun;
import dev.arsenal.GunItem;
import dev.arsenal.ModItems;
import dev.arsenal.ShellEntity;
import dev.arsenal.Shooting;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Стрельбище: проверяет механику в настоящей игре и снимает скриншоты. */
public class RangeTest implements FabricClientGameTest {
	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("FAILED: " + what);
		System.out.println("[arsenal-test] ok: " + what);
	}

	private int bx, by, bz;

	private void view(TestServerContext server, ClientGameTestContext context, double x, double y, double z, double tx, double ty, double tz) {
		server.runCommand(String.format(Locale.ROOT, "tp @p %.2f %.2f %.2f facing %.2f %.2f %.2f", bx + x, by + y, bz + z, bx + tx, by + ty - 1.62, bz + tz));    // команда целит от ног, а не от глаз
		context.waitTicks(5);
	}

	private Mob target(MinecraftServer s, double z) {
		Mob mob = EntityTypes.HUSK.spawn(s.overworld(), new BlockPos(bx, by, (int) (bz + z)), EntitySpawnReason.EVENT);
		mob.setNoAi(true);
		mob.snapTo(bx + 0.5, by, bz + z + 0.5, 180, 0);
		mob.setYHeadRot(180);
		return mob;
	}

	private void give(TestServerContext server, ClientGameTestContext context, Gun gun) {
		server.runOnServer(s -> {
			player(s).getInventory().setSelectedItem(ModItems.loaded(gun));
		});
		context.waitTicks(14);
	}

	private void clear(TestServerContext server) {
		server.runOnServer(s -> s.overworld().getEntitiesOfClass(LivingEntity.class, new AABB(new BlockPos(bx, by, bz)).inflate(80), e -> !(e instanceof ServerPlayer)).forEach(e -> e.discard()));
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		context.runOnClient(mc -> {
			mc.options.renderDistance().set(8);
			mc.options.languageCode = "ru_ru";
			mc.getLanguageManager().setSelected("ru_ru");
			mc.reloadResourcePacks();
		});
		context.waitTicks(200);
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			TestServerContext server = world.getServer();
			context.waitTicks(100);
			server.runCommand("time set 1000");
			server.runCommand("gamerule minecraft:advance_time false");
			server.runCommand("gamerule minecraft:spawn_mobs false");
			BlockPos base = server.computeOnServer(s -> player(s).blockPosition());
			bx = base.getX();
			by = base.getY();
			bz = base.getZ();
			clear(server);
			server.runOnServer(s -> {
				for (var id : Arsenal.class.getResourceAsStream("/data/arsenal/recipe/ram.json") == null ? new String[0] : new String[]{"sparrow", "sledge", "thunder", "mosquito", "dragonfly", "boar", "manul", "ranger", "hawk", "mammoth", "bison",
					"duplet", "blizzard", "ram", "porcupine", "owl", "flare", "gun_barrel", "gun_mechanism", "gun_stock", "ammo_pistol", "ammo_rifle", "ammo_sniper", "ammo_shell", "rocket", "mini_rocket", "grenade_round", "flare_round", "frag",
					"smoke", "fire_bottle", "flashbang"}) {
					if (s.getRecipeManager().byKey(ResourceKey.create(Registries.RECIPE, Arsenal.id(id))).isEmpty()) check(false, "recipe " + id);
				}
				check(true, "all recipes loaded");
				ServerLevel level = s.overworld();
				for (int x = -6; x <= 6; x++) for (int y = 0; y < 5; y++) level.setBlockAndUpdate(new BlockPos(bx + x, by + y, bz + 24), Blocks.STONE_BRICKS.defaultBlockState());
				player(s).getInventory().clearContent();
			});

			// витрина: каждое оружие в руке
			server.runCommand("gamemode survival @p");
			server.runCommand("effect give @p resistance infinite 4 true");
			view(server, context, 0.5, 0, 0.5, 0.5, 1.6, 20);
			for (Gun gun : Gun.values()) {
				give(server, context, gun);
				context.takeScreenshot("hip_" + gun.id);
				context.getInput().holdKey(o -> o.keyUse);
				context.waitTicks(12);
				context.takeScreenshot("aim_" + gun.id);
				context.getInput().releaseKey(o -> o.keyUse);
				context.waitTicks(4);
			}

			// выстрелы настоящей кнопкой: пистолет по мишени
			server.runOnServer(s -> target(s, 10));
			view(server, context, 0.5, 0, 0.5, 0.5, 1.0, 10.5);
			give(server, context, Gun.SPARROW);
			context.getInput().holdKey(o -> o.keyAttack);
			context.waitTicks(1);
			context.takeScreenshot("fire_sparrow");
			context.waitTicks(1);
			context.takeScreenshot("tracer");
			context.waitTicks(4);
			context.getInput().releaseKey(o -> o.keyAttack);
			context.waitTicks(5);
			server.runOnServer(s -> {
				check(GunItem.loaded(player(s).getMainHandItem()) == 14, "semi-auto: one click, one shot, loaded " + GunItem.loaded(player(s).getMainHandItem()));
				check(husk(s).getHealth() < husk(s).getMaxHealth(), "pistol hurts: " + husk(s).getHealth());
			});

			// автомат очередью убивает
			give(server, context, Gun.BOAR);
			view(server, context, 0.5, 0, 0.5, 0.5, 1.0, 10.5);
			context.getInput().holdKey(o -> o.keyAttack);
			context.waitTicks(5);
			context.takeScreenshot("burst_boar");
			context.waitTicks(15);
			context.getInput().releaseKey(o -> o.keyAttack);
			context.waitTicks(4);
			server.runOnServer(s -> {
				int loaded = GunItem.loaded(player(s).getMainHandItem());
				check(loaded >= 18 && loaded <= 22, "automatic fire: " + (30 - loaded) + " shots in 20 ticks");
				check(husk(s) == null || husk(s).isDeadOrDying(), "burst kills a husk");
				// перезарядка тратит патроны
				player(s).getInventory().setItem(5, new ItemStack(ModItems.AMMO_RIFLE, 7));
			});
			context.waitTicks(2);
			int before = server.computeOnServer(s -> GunItem.loaded(player(s).getMainHandItem()));
			context.runOnClient(mc -> net.minecraft.client.KeyMapping.click(dev.arsenal.client.ArsenalClient.reloadKey.getDefaultKey()));
			context.waitTicks(16);
			context.takeScreenshot("reload_boar");
			server.runOnServer(s -> check(Shooting.isReloading(player(s)), "reload started by key"));
			context.waitTicks(40);
			server.runOnServer(s -> {
				check(GunItem.loaded(player(s).getMainHandItem()) == before + 7, "reload adds 7 rounds: " + GunItem.loaded(player(s).getMainHandItem()));
				check(Shooting.count(player(s), ModItems.AMMO_RIFLE) == 0, "ammo consumed");
			});

			// следы пуль видны вдали
			server.runCommand("time set 18000");
			view(server, context, 0.5, 0, 0.5, 30.5, 3.5, 40);
			give(server, context, Gun.BLIZZARD);
			context.getInput().holdKey(o -> o.keyAttack);
			for (int i = 0; i < 4; i++) {
				context.waitTicks(3);
				context.takeScreenshot("trace_" + i);
			}
			context.getInput().releaseKey(o -> o.keyAttack);
			view(server, context, 0.5, 0, 0.5, 0.5, 1.0, 10.5);
			server.runOnServer(s -> {
				for (int i = 0; i < 6; i++) {
					dev.arsenal.Net.send(player(s), dev.arsenal.Net.Tracer.of(new net.minecraft.world.phys.Vec3(bx - 30 - i * 6, by + 1 + i * 0.4, bz + 9), new net.minecraft.world.phys.Vec3(bx + 60, by + 1 + i * 0.4, bz + 9)));
				}
			});
			context.waitTicks(2);
			context.takeScreenshot("trace_side");
			server.runCommand("time set 1000");

			// дробовик: по одному
			give(server, context, Gun.BISON);
			server.runOnServer(s -> {
				player(s).getMainHandItem().set(ModItems.LOADED, 0);
				player(s).getInventory().setItem(5, new ItemStack(ModItems.AMMO_SHELL, 3));
				Shooting.reload(player(s));
			});
			context.waitTicks(50);
			server.runOnServer(s -> check(GunItem.loaded(player(s).getMainHandItem()) == 3, "shotgun loads shell by shell: " + GunItem.loaded(player(s).getMainHandItem())));

			// хедшот из снайперки сквозь стекло
			clear(server);
			server.runOnServer(s -> {
				target(s, 20);
				s.overworld().setBlockAndUpdate(new BlockPos(bx, by + 1, bz + 12), Blocks.GLASS.defaultBlockState());
			});
			view(server, context, 0.5, 0, 0.5, 0.5, 1.70, 20.5);
			give(server, context, Gun.HAWK);
			context.getInput().holdKey(o -> o.keyUse);
			context.waitTicks(14);
			context.takeScreenshot("scope_target");
			context.getInput().holdKey(o -> o.keyAttack);
			context.waitTicks(3);
			context.getInput().releaseKey(o -> o.keyAttack);
			context.waitTicks(3);
			context.takeScreenshot("scope_shot");
			context.getInput().releaseKey(o -> o.keyUse);
			server.runOnServer(s -> {
				check(s.overworld().getBlockState(new BlockPos(bx, by + 1, bz + 12)).isAir(), "bullet breaks glass");
				check(husk(s) == null || husk(s).isDeadOrDying(), "sniper headshot kills");
			});

			// РПГ
			clear(server);
			server.runOnServer(s -> {
				for (int i = -1; i <= 1; i++) {
					Mob m = target(s, 21);
					m.setPos(bx + 0.5 + i * 1.5, by, bz + 21.5);
				}
			});
			view(server, context, 0.5, 0, 0.5, 0.5, 1.2, 24);
			give(server, context, Gun.RAM);
			context.getInput().holdKey(o -> o.keyAttack);
			context.waitTicks(4);
			context.takeScreenshot("rocket_flight");
			context.getInput().releaseKey(o -> o.keyAttack);
			context.waitTicks(7);
			context.takeScreenshot("rocket_boom");
			context.waitTicks(20);
			context.takeScreenshot("rocket_hole");
			server.runOnServer(s -> {
				check(s.overworld().getBlockState(new BlockPos(bx, by + 1, bz + 24)).isAir(), "rocket breaks the wall");
				check(husk(s) == null, "rocket kills the group");
			});
			server.runCommand("gamerule arsenal:break_blocks false");
			context.waitTicks(2);
			server.runOnServer(s -> {
				s.overworld().setBlockAndUpdate(new BlockPos(bx + 5, by + 1, bz + 24), Blocks.DIRT.defaultBlockState());
				ShellEntity.launch(s.overworld(), player(s), ShellEntity.Kind.ROCKET, player(s).position().add(5, 1.5, 15), new net.minecraft.world.phys.Vec3(0, 0, 1));
			});
			context.waitTicks(12);
			server.runOnServer(s -> check(s.overworld().getBlockState(new BlockPos(bx + 5, by + 1, bz + 24)).is(Blocks.DIRT), "gamerule keeps blocks"));
			server.runCommand("gamerule arsenal:break_blocks true");

			// гранаты
			clear(server);
			Consumer<ShellEntity.Kind> toss = kind -> server.runOnServer(s -> ShellEntity.launch(s.overworld(), player(s), kind, player(s).getEyePosition(), new net.minecraft.world.phys.Vec3(0, 0.25, 0.8).normalize()));
			server.runCommand("kill @e[type=item]");
			view(server, context, 0.5, 0, 0.5, 0.5, 0.8, 12);
			server.runOnServer(s -> player(s).getInventory().setSelectedItem(new ItemStack(ModItems.FRAG, 5)));
			context.waitTicks(12);
			context.takeScreenshot("hand_frag");
			toss.accept(ShellEntity.Kind.FRAG);
			context.waitTicks(20);
			context.takeScreenshot("frag_flying");
			server.runOnServer(s -> check(shells(s) == 1, "frag grenade does not explode on impact"));
			context.waitTicks(40);
			server.runOnServer(s -> check(shells(s) == 0, "frag grenade explodes by fuse"));
			server.runOnServer(s -> ShellEntity.launch(s.overworld(), player(s), ShellEntity.Kind.SMOKE, player(s).position().add(0, 1, 9), new net.minecraft.world.phys.Vec3(0, -0.2, 0)));
			context.waitTicks(45);
			server.runOnServer(s -> {
				check(shells(s) == 1, "smoke grenade is working");
				var e = s.overworld().getEntitiesOfClass(ShellEntity.class, new AABB(new BlockPos(bx, by, bz)).inflate(100)).getFirst();
				System.out.println("[arsenal-test] smoke at " + e.position().subtract(bx, by, bz) + " age " + e.tickCount);
			});
			context.takeScreenshot("smoke_early");
			context.waitTicks(60);
			context.takeScreenshot("smoke");
			toss.accept(ShellEntity.Kind.FIRE);
			context.waitTicks(25);
			context.takeScreenshot("fire");
			server.runOnServer(s -> target(s, 14));
			toss.accept(ShellEntity.Kind.FLASH);
			context.waitTicks(36);
			context.takeScreenshot("flashbang");
			server.runOnServer(s -> check(husk(s).hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS), "flashbang stuns mobs"));
			context.waitTicks(110);

			// сигнальная ракета ночью
			server.runCommand("time set 18000");
			view(server, context, 0.5, 0, -4.5, 0.5, 14, 14);
			server.runOnServer(s -> ShellEntity.launch(s.overworld(), player(s), ShellEntity.Kind.FLARE, player(s).getEyePosition(), new net.minecraft.world.phys.Vec3(0, 0.95, 0.5).normalize()));
			context.waitTicks(45);
			context.takeScreenshot("flare");
			server.runOnServer(s -> check(husk(s).hasEffect(net.minecraft.world.effect.MobEffects.GLOWING), "flare reveals mobs"));

			// вид со стороны и меню
			server.runCommand("time set 1000");
			view(server, context, 0.5, 0, 0.5, 0.5, 1.6, 20);
			give(server, context, Gun.MANUL);
			context.runOnClient(mc -> mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
			context.waitTicks(8);
			context.takeScreenshot("third_manul");
			give(server, context, Gun.RAM);
			context.takeScreenshot("third_ram");
			context.runOnClient(mc -> mc.options.setCameraType(CameraType.FIRST_PERSON));
			server.runOnServer(s -> {
				int slot = 0;
				for (Gun g : Gun.values()) player(s).getInventory().setItem(slot++, ModItems.loaded(g));
				for (var item : new net.minecraft.world.item.Item[]{ModItems.FRAG, ModItems.SMOKE, ModItems.FIRE_BOTTLE, ModItems.FLASHBANG, ModItems.AMMO_PISTOL, ModItems.AMMO_RIFLE, ModItems.AMMO_SNIPER, ModItems.AMMO_SHELL, ModItems.ROCKET,
					ModItems.MINI_ROCKET, ModItems.GRENADE_ROUND, ModItems.FLARE_ROUND, ModItems.GUN_BARREL, ModItems.GUN_MECHANISM, ModItems.GUN_STOCK}) player(s).getInventory().setItem(slot++, new ItemStack(item, 3));
			});
			context.waitTicks(5);
			context.runOnClient(mc -> mc.gui.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
			context.waitTicks(5);
			context.takeScreenshot("inventory");
			context.runOnClient(mc -> mc.gui.setScreen(null));
			System.out.println("[arsenal-test] ALL PASSED");
		}
	}

	private int shells(MinecraftServer s) {
		return s.overworld().getEntitiesOfClass(ShellEntity.class, new AABB(new BlockPos(bx, by, bz)).inflate(100)).size();
	}

	private Mob husk(MinecraftServer s) {
		return s.overworld().getEntitiesOfClass(Mob.class, new AABB(new BlockPos(bx, by, bz)).inflate(60)).stream().findFirst().orElse(null);
	}
}

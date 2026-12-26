package dev.skyshards.test;

import dev.skyshards.AstrolabeItem;
import dev.skyshards.KeeperEntity;
import dev.skyshards.ModContent;
import dev.skyshards.SkyAltarBlock;
import dev.skyshards.SkyShards;
import dev.skyshards.Starfall;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Проходит сюжет в настоящей игре и снимает скриншоты. */
public class StoryTest implements FabricClientGameTest {
	private static ServerPlayer player(MinecraftServer s) {
		return s.getPlayerList().getPlayers().getFirst();
	}

	private static void check(boolean ok, String what) {
		if (!ok) throw new AssertionError("FAILED: " + what);
		System.out.println("[skyshards-test] ok: " + what);
	}

	private static void use(ServerPlayer p, BlockPos pos, Item item) {
		p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, 1));
		BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
		p.gameMode.useItemOn(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
	}

	private static void view(TestServerContext server, ClientGameTestContext context, double x, double y, double z, double tx, double ty, double tz) {
		server.runCommand(String.format(java.util.Locale.ROOT, "tp @p %.2f %.2f %.2f facing %.2f %.2f %.2f", x, y, z, tx, ty, tz));
		context.waitTicks(25);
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
			server.runCommand("gamemode creative @p");
			server.runCommand("time set 18000");
			server.runCommand("effect give @p night_vision infinite 0 true");
			server.runCommand("gamerule minecraft:spawn_mobs false");
			BlockPos base = server.computeOnServer(s -> player(s).blockPosition());
			int bx = base.getX(), by = base.getY(), bz = base.getZ();

			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				for (String name : new String[]{"root", "witness", "shard", "astrolabe", "altar", "blade", "together", "keeper"}) {
					check(s.getAdvancements().get(SkyShards.id(name)) != null, "advancement " + name);
				}
				check(p.getInventory().contains(st -> st.getItem() == Items.WRITTEN_BOOK), "journal given");
				for (String name : new String[]{"astrolabe", "sky_altar"}) {
					check(s.getRecipeManager().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, SkyShards.id(name))).isPresent(), "recipe " + name);
				}
				for (int i = 0; i < 36; i++) {
					ItemStack st = p.getInventory().getItem(i);
					if (st.getItem() == Items.WRITTEN_BOOK) {
						p.setItemInHand(InteractionHand.MAIN_HAND, st.copy());
						break;
					}
				}
				p.gameMode.useItem(p, p.level(), p.getMainHandItem(), InteractionHand.MAIN_HAND);
			});

			context.waitTicks(20);
			context.takeScreenshot("journal");
			context.runOnClient(mc -> {
				for (int i = 1; i <= SkyShards.JOURNAL_PAGES; i++) {
					int lines = mc.font.split(net.minecraft.network.chat.Component.translatable("journal.skyshards." + i), 114).size();
					check(lines <= 14, "journal page " + i + " fits: " + lines + " lines");
				}
				mc.player.closeContainer();
				mc.gui.setScreen(null);
			});
			server.runOnServer(s -> player(s).getInventory().clearContent());

			// ночью звезда падает сама
			context.waitTicks(140);
			server.runOnServer(s -> check(dev.skyshards.SkyData.get(s.overworld()).lastNight() >= 0 && !dev.skyshards.SkyData.get(s.overworld()).meteors.isEmpty(), "a star fell on its own at night"));

			// предметы на витрине
			Item[] items = {ModContent.STAR_SHARD, ModContent.ASTROLABE, ModContent.STAR_BLADE, ModContent.COMET_HEART, ModContent.METEORITE_ITEM, ModContent.SKY_ALTAR_ITEM};
			server.runOnServer(s -> {
				for (int i = 0; i < items.length; i++) player(s).getInventory().setItem(i, new ItemStack(items[i]));
				ServerLevel level = s.overworld();
				level.setBlockAndUpdate(new BlockPos(bx, by, bz + 4), ModContent.SKY_ALTAR.defaultBlockState());
				level.setBlockAndUpdate(new BlockPos(bx + 3, by, bz + 4), ModContent.METEORITE.defaultBlockState());
			});
			view(server, context, bx + 1.5, by + 1, bz + 0.5, bx + 1.5, by + 0.6, bz + 4.5);
			for (int slot = 0; slot < 4; slot++) {
				int k = slot;
				context.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(k));
				context.waitTicks(20);
				context.takeScreenshot("hand_" + slot);
			}

			context.runOnClient(mc -> {
				mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
				mc.player.getInventory().setSelectedSlot(2);
			});
			context.waitTicks(15);
			context.takeScreenshot("third_person");
			context.runOnClient(mc -> mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON));

			// алтарь: 8 осколков, меч превращается в клинок
			BlockPos altar = new BlockPos(bx, by, bz + 4);
			server.runCommand("gamemode survival @p");
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				for (int i = 0; i < SkyAltarBlock.MAX; i++) use(p, altar, ModContent.STAR_SHARD);
				check(p.level().getBlockState(altar).getValue(SkyAltarBlock.CHARGE) == SkyAltarBlock.MAX, "altar full after 8 shards");
				check(p.getMainHandItem().isEmpty(), "shard consumed");
				use(p, altar, Items.DIAMOND_SWORD);
				check(p.getMainHandItem().getItem() == ModContent.STAR_BLADE, "diamond sword became star blade");
				check(p.level().getBlockState(altar).getValue(SkyAltarBlock.CHARGE) == 0, "altar spent");
			});
			// вдвоём: осколки считаются за два, Хранитель крепче
			server.runOnServer(s -> {
				ServerPlayer p = player(s);
				ServerLevel level = s.overworld();
				var friend = net.fabricmc.fabric.api.entity.FakePlayer.get(level);
				friend.snapTo(p.position());
				level.players().add(friend);
				try {
					for (int i = 0; i < SkyAltarBlock.MAX / 2; i++) use(p, altar, ModContent.STAR_SHARD);
					check(level.getBlockState(altar).getValue(SkyAltarBlock.CHARGE) == SkyAltarBlock.MAX, "two players: altar full after 4 shards");
					check(p.getAdvancements().getOrStartProgress(s.getAdvancements().get(SkyShards.id("together"))).isDone(), "together advancement");
					use(p, altar, ModContent.STAR_BLADE);
					KeeperEntity k = keeper(s, bx, by, bz);
					check(k.getMaxHealth() == 360, "altar wakes the keeper, health for two: " + k.getMaxHealth());
					k.discard();
				} finally {
					level.players().remove(friend);
				}
			});
			server.runCommand("gamemode spectator @p");

			// звезда падает
			server.runCommand("effect give @p resistance infinite 4 true");
			BlockPos target = new BlockPos(bx, by, bz + 34);
			server.runOnServer(s -> Starfall.launchAt(s.overworld(), target, player(s).position(), false));
			view(server, context, bx + 0.5, by + 1, bz + 1.5, bx + 0.5, by + 27, bz + 27.5);
			context.waitTicks(35);
			context.takeScreenshot("meteor_flight");
			context.waitTicks(70);
			server.runOnServer(s -> {
				BlockPos star = AstrolabeItem.nearest(s.overworld(), Vec3.atCenterOf(target));
				check(star != null, "meteor landed and is remembered");
				check(s.overworld().getBlockState(star).is(ModContent.METEORITE), "meteorite core at " + star);
				check(!s.overworld().getEntitiesOfClass(net.minecraft.world.entity.monster.Monster.class, net.minecraft.world.phys.AABB.ofSize(Vec3.atCenterOf(star), 40, 30, 40)).isEmpty(), "guards spawned");
			});
			view(server, context, bx + 0.5, by + 7, bz + 23.5, bx + 0.5, by - 1, bz + 34.5);
			context.waitTicks(30);
			context.takeScreenshot("crater");
			server.runOnServer(s -> {
				ServerLevel level = s.overworld();
				BlockPos star = AstrolabeItem.nearest(level, Vec3.atCenterOf(target));
				var drops = net.minecraft.world.level.block.Block.getDrops(level.getBlockState(star), level, star, null, player(s), new ItemStack(Items.DIAMOND_PICKAXE));
				check(drops.stream().anyMatch(d -> d.getItem() == ModContent.STAR_SHARD), "meteorite drops shards");
			});
			server.runCommand("kill @e[type=husk]");
			server.runCommand("kill @e[type=stray]");

			// Хранитель
			int kz = bz - 14;
			server.runOnServer(s -> check(KeeperEntity.summon(s.overworld(), new Vec3(bx + 0.5, by + 1, kz)) != null, "keeper summoned"));
			view(server, context, bx + 3, by + 2, kz + 7.5, bx + 0.5, by + 4, kz);
			context.takeScreenshot("keeper_idle");
			int[][] shots = {{KeeperEntity.SLAM, 15}, {KeeperEntity.SLAM, 23}, {KeeperEntity.BEAM, 28}, {KeeperEntity.STARS, 25}};
			for (int[] shot : shots) {
				server.runOnServer(s -> keeper(s, bx, by, kz).setAttack(shot[0]));
				context.waitTicks(shot[1]);
				context.takeScreenshot("keeper_attack_" + shot[0] + "_" + shot[1]);
				server.runOnServer(s -> keeper(s, bx, by, kz).setAttack(KeeperEntity.NONE));
				context.waitTicks(5);
			}

			// настоящий бой: босс должен сам атаковать и ранить
			server.runCommand("effect clear @p resistance");
			server.runCommand("gamemode survival @p");
			server.runCommand("effect give @p regeneration infinite 3 true");
			server.runCommand("attribute @p minecraft:max_health base set 200");
			server.runCommand("effect give @p instant_health 1 10 true");
			boolean[] hurt = {false};
			boolean[] seen = new boolean[4];
			for (int i = 0; i < 520; i++) {
				context.waitTick();
				server.runOnServer(s -> {
					if (player(s).hurtTime > 0) hurt[0] = true;
					seen[keeper(s, bx, by, kz).attack()] = true;
				});
			}
			context.takeScreenshot("keeper_fight");
			check(hurt[0], "keeper hurts a player who stands still");
			check(seen[1] && seen[2] && seen[3], "keeper used all three attacks");

			server.runOnServer(s -> {
				KeeperEntity k = keeper(s, bx, by, kz);
				k.hurtServer(s.overworld(), s.overworld().damageSources().playerAttack(player(s)), 10000f);
				check(k.isDeadOrDying(), "keeper can be killed");
			});
			context.waitTicks(10);
			context.takeScreenshot("keeper_death");
			context.waitTicks(30);
			server.runOnServer(s -> {
				var a = s.getAdvancements().get(SkyShards.id("keeper"));
				check(player(s).getAdvancements().getOrStartProgress(a).isDone(), "final advancement");
				boolean heart = !s.overworld().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, player(s).getBoundingBox().inflate(60), e -> e.getItem().getItem() == ModContent.COMET_HEART).isEmpty();
				check(heart || player(s).getInventory().contains(st -> st.getItem() == ModContent.COMET_HEART), "comet heart dropped");
			});
			System.out.println("[skyshards-test] ALL PASSED");
		}
	}

	private static KeeperEntity keeper(MinecraftServer s, int x, int y, int z) {
		return s.overworld().getEntitiesOfClass(KeeperEntity.class, net.minecraft.world.phys.AABB.ofSize(new Vec3(x, y, z), 160, 160, 160)).getFirst();
	}
}

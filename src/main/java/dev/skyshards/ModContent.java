package dev.skyshards;

import java.util.function.Function;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;

public final class ModContent {
	public static final ToolMaterial STAR = new ToolMaterial(BlockTags.INCORRECT_FOR_NETHERITE_TOOL, 1800, 9f, 4f, 18,
		TagKey.create(Registries.ITEM, SkyShards.id("star_repair")));

	public static final Block METEORITE = block("meteorite", MeteoriteBlock::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.COLOR_PURPLE).strength(9f, 1200f).requiresCorrectToolForDrops().sound(SoundType.AMETHYST).lightLevel(s -> 9).noOcclusion());
	public static final Block SKY_ALTAR = block("sky_altar", SkyAltarBlock::new, BlockBehaviour.Properties.of()
		.mapColor(MapColor.COLOR_BLUE).strength(5f, 1200f).sound(SoundType.LODESTONE).lightLevel(s -> 4 + s.getValue(SkyAltarBlock.CHARGE)).noOcclusion());

	public static final Item STAR_SHARD = item("star_shard", Item::new, new Item.Properties().rarity(Rarity.UNCOMMON));
	public static final Item ASTROLABE = item("astrolabe", AstrolabeItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
	public static final Item STAR_BLADE = item("star_blade", StarBladeItem::new, new Item.Properties().sword(STAR, 3f, -2.2f).rarity(Rarity.EPIC).fireResistant());
	public static final Item COMET_HEART = item("comet_heart", CometHeartItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
	public static final Item METEORITE_ITEM = item("meteorite", p -> new BlockItem(METEORITE, p), new Item.Properties().useBlockDescriptionPrefix());
	public static final Item SKY_ALTAR_ITEM = item("sky_altar", p -> new SkyAltarBlock.AltarItem(SKY_ALTAR, p), new Item.Properties().useBlockDescriptionPrefix().rarity(Rarity.RARE));

	public static final EntityType<MeteorEntity> METEOR = entity("meteor", EntityType.Builder.of(MeteorEntity::new, MobCategory.MISC)
		.sized(1.2f, 1.2f).noSave().noSummon().fireImmune().clientTrackingRange(16).updateInterval(1));
	public static final EntityType<KeeperEntity> KEEPER = entity("keeper", EntityType.Builder.of(KeeperEntity::new, MobCategory.MONSTER)
		.sized(2.4f, 5.6f).eyeHeight(4.9f).fireImmune().noLootTable().clientTrackingRange(10).updateInterval(2));

	private ModContent() {
	}

	public static void init() {
		FabricDefaultAttributeRegistry.register(KEEPER, KeeperEntity.createKeeperAttributes());
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, SkyShards.id("main"), FabricCreativeModeTab.builder()
			.title(Component.translatable("itemGroup.skyshards")).icon(() -> new ItemStack(STAR_SHARD))
			.displayItems((parameters, output) -> {
				output.accept(STAR_SHARD);
				output.accept(ASTROLABE);
				output.accept(METEORITE_ITEM);
				output.accept(SKY_ALTAR_ITEM);
				output.accept(STAR_BLADE);
				output.accept(COMET_HEART);
			}).build());
	}

	private static Block block(String name, Function<BlockBehaviour.Properties, Block> factory, BlockBehaviour.Properties properties) {
		ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, SkyShards.id(name));
		return Registry.register(BuiltInRegistries.BLOCK, key, factory.apply(properties.setId(key)));
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, SkyShards.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static <T extends Entity> EntityType<T> entity(String name, EntityType.Builder<T> builder) {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, SkyShards.id(name));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
	}
}

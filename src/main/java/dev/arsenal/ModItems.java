package dev.arsenal;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.mojang.serialization.Codec;

import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;

public final class ModItems {
	/** Патроны в магазине. */
	public static final DataComponentType<Integer> LOADED = Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, Arsenal.id("loaded"),
		new DataComponentType.Builder<Integer>().persistent(Codec.intRange(0, 1000)).networkSynchronized(ByteBufCodecs.VAR_INT).ignoreSwapAnimation().build());

	private static final List<Item> PLAIN = new ArrayList<>();
	public static final Item AMMO_PISTOL = plain("ammo_pistol", 64), AMMO_RIFLE = plain("ammo_rifle", 64), AMMO_SNIPER = plain("ammo_sniper", 32), AMMO_SHELL = plain("ammo_shell", 32);
	public static final Item ROCKET = plain("rocket", 8), MINI_ROCKET = plain("mini_rocket", 16), GRENADE_ROUND = plain("grenade_round", 16), FLARE_ROUND = plain("flare_round", 16);
	public static final Item FRAG = grenade("frag", ShellEntity.Kind.FRAG), SMOKE = grenade("smoke", ShellEntity.Kind.SMOKE), FIRE_BOTTLE = grenade("fire_bottle", ShellEntity.Kind.FIRE),
		FLASHBANG = grenade("flashbang", ShellEntity.Kind.FLASH);
	public static final Item GUN_BARREL = plain("gun_barrel", 64), GUN_MECHANISM = plain("gun_mechanism", 64), GUN_STOCK = plain("gun_stock", 64);
	/** Только для отрисовки вспышки. */
	public static final Item MUZZLE_FLASH = item("muzzle_flash", Item::new, new Item.Properties());

	public static final Map<Gun, Item> GUNS = new EnumMap<>(Gun.class);

	public static final EntityType<ShellEntity> SHELL = shell();

	private ModItems() {
	}

	public static void init() {
		for (Gun gun : Gun.values()) {
			GUNS.put(gun, item(gun.id, p -> new GunItem(gun, p), new Item.Properties().stacksTo(1).rarity(gun.scoped() || gun.shell != null ? Rarity.RARE : Rarity.UNCOMMON)));
		}
		Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, Arsenal.id("main"), FabricCreativeModeTab.builder()
			.title(Component.translatable("itemGroup.arsenal")).icon(() -> new ItemStack(GUNS.get(Gun.BOAR)))
			.displayItems((parameters, output) -> {
				for (Gun gun : Gun.values()) output.accept(loaded(gun));
				for (Item item : PLAIN) output.accept(item);
			}).build());
	}

	public static ItemStack loaded(Gun gun) {
		ItemStack stack = new ItemStack(GUNS.get(gun));
		stack.set(LOADED, gun.magazine);
		return stack;
	}

	private static Item plain(String name, int stack) {
		Item item = item(name, Item::new, new Item.Properties().stacksTo(stack));
		PLAIN.add(item);
		return item;
	}

	private static Item grenade(String name, ShellEntity.Kind kind) {
		Item item = item(name, p -> new GrenadeItem(kind, p), new Item.Properties().stacksTo(16));
		PLAIN.add(item);
		return item;
	}

	private static Item item(String name, Function<Item.Properties, Item> factory, Item.Properties properties) {
		ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, Arsenal.id(name));
		return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(properties.setId(key)));
	}

	private static EntityType<ShellEntity> shell() {
		ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, Arsenal.id("shell"));
		return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, EntityType.Builder.<ShellEntity>of(ShellEntity::new, MobCategory.MISC)
			.sized(0.3f, 0.3f).noSave().noSummon().fireImmune().clientTrackingRange(12).updateInterval(2).build(key));
	}
}

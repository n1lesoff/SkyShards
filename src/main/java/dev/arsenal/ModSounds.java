package dev.arsenal;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundEvent;

public final class ModSounds {
	private static final Map<String, SoundEvent> ALL = new HashMap<>();
	private static final String[] OTHER = {"pistol_out", "pistol_in", "pistol_slide", "dry", "rifle_out", "rifle_in", "rifle_bolt", "boar_out", "boar_in", "boar_bolt", "bolt_cycle",
		"sniper_out", "sniper_in", "pump", "shell_in", "break_open", "break_close", "cylinder_open", "cylinder_load", "cylinder_close", "tube_load", "pin", "bounce", "hit", "kill",
		"explosion", "flashbang", "ringing", "smoke", "ignite", "rocket_fly"};

	private ModSounds() {
	}

	public static void init() {
		for (String name : OTHER) register(name);
		for (Gun gun : Gun.values()) register("shot_" + gun.id);
	}

	private static void register(String name) {
		ALL.put(name, Registry.register(BuiltInRegistries.SOUND_EVENT, Arsenal.id(name), SoundEvent.createVariableRangeEvent(Arsenal.id(name))));
	}

	public static SoundEvent get(String name) {
		return ALL.get(name);
	}

	public static SoundEvent shot(Gun gun) {
		return ALL.get("shot_" + gun.id);
	}
}

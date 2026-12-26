package dev.arsenal;

import java.util.function.Supplier;

import net.minecraft.world.item.Item;

/** Характеристики оружия. Точки модели (дуло, прицел, рукоятка, цевьё) взяты из Blender, единицы 1/16 блока. */
public enum Gun {
	SPARROW("sparrow", Mode.SEMI, 6.0f, 2.5f, 15, 26, 1.7f, 0.3f, 1.5f, 1.25f, 1, 0, () -> ModItems.AMMO_PISTOL, 4.0f, null, Mechanism.PISTOL, 10.4f, 1.2f, 12.75f, 4.4f, 12.8f, 5.6f, 12.0f, 15.1f),
	SLEDGE("sledge", Mode.SEMI, 10.0f, 4.0f, 8, 28, 2.1f, 0.35f, 2.8f, 1.25f, 1, 0, () -> ModItems.AMMO_PISTOL, 5.0f, null, Mechanism.PISTOL, 10.4f, -0.4f, 13.15f, 3.8f, 13.0f, 5.4f, 12.0f, 16.0f),
	THUNDER("thunder", Mode.SEMI, 15.0f, 8.0f, 6, 52, 2.0f, 0.25f, 4.4f, 1.35f, 1, 1, () -> ModItems.AMMO_PISTOL, 6.0f, null, Mechanism.REVOLVER, 10.6f, -4.5f, 13.35f, 4.2f, 14.6f, 5.4f, 13.4f, 15.6f),
	MOSQUITO("mosquito", Mode.AUTO, 4.5f, 1.5f, 30, 34, 2.4f, 0.9f, 0.75f, 1.25f, 1, 0, () -> ModItems.AMMO_PISTOL, 4.0f, null, Mechanism.RIFLE, 10.0f, -2.0f, 14.2f, 4.8f, 16.2f, 6.2f, 5.0f, 25.0f),
	DRAGONFLY("dragonfly", Mode.AUTO, 4.0f, 1.2f, 60, 48, 3.0f, 1.3f, 0.7f, 1.2f, 1, 0, () -> ModItems.AMMO_PISTOL, 4.0f, null, Mechanism.RIFLE, 10.0f, -4.0f, 13.35f, 6.4f, 18.4f, 7.0f, 10.6f, 29.6f),
	BOAR("boar", Mode.AUTO, 8.0f, 2.0f, 30, 44, 2.8f, 0.6f, 1.55f, 1.35f, 1, 1, () -> ModItems.AMMO_RIFLE, 6.0f, null, Mechanism.BOAR, 10.0f, -15.0f, 13.65f, 4.6f, 17.4f, 8.2f, -1.0f, 30.4f),
	MANUL("manul", Mode.AUTO, 6.5f, 1.6f, 30, 38, 2.3f, 0.35f, 1.0f, 1.6f, 1, 1, () -> ModItems.AMMO_RIFLE, 6.0f, null, Mechanism.RIFLE, 10.2f, -15.0f, 14.9f, 4.4f, 17.0f, 8.6f, -1.0f, 29.6f),
	RANGER("ranger", Mode.SEMI, 15.0f, 5.0f, 12, 44, 3.0f, 0.06f, 2.4f, 4.0f, 1, 2, () -> ModItems.AMMO_RIFLE, 7.0f, null, Mechanism.BOAR, 10.2f, -15.5f, 14.4f, 6.2f, 17.6f, 8.4f, -2.0f, 31.8f),
	HAWK("hawk", Mode.BOLT, 34.0f, 30.0f, 5, 50, 5.0f, 0.01f, 5.0f, 8.0f, 1, 3, () -> ModItems.AMMO_SNIPER, 9.0f, null, Mechanism.SNIPER, 10.2f, -16.0f, 14.7f, 5.2f, 18.4f, 8.0f, 2.0f, 31.6f),
	MAMMOTH("mammoth", Mode.BOLT, 60.0f, 34.0f, 5, 64, 7.0f, 0.01f, 8.0f, 10.0f, 1, 6, () -> ModItems.AMMO_SNIPER, 10.0f, null, Mechanism.SNIPER, 10.0f, -16.0f, 15.8f, 4.8f, 19.0f, 7.6f, 4.0f, 31.4f),
	BISON("bison", Mode.PUMP, 5.0f, 16.0f, 7, 11, 3.4f, 2.4f, 4.2f, 1.2f, 8, 0, () -> ModItems.AMMO_SHELL, 6.0f, null, Mechanism.SHELLS, 11.0f, -15.0f, 13.0f, 6.4f, 18.0f, 8.9f, -3.5f, 30.6f),
	DUPLET("duplet", Mode.SEMI, 6.0f, 4.0f, 2, 40, 4.6f, 3.4f, 5.6f, 1.2f, 9, 0, () -> ModItems.AMMO_SHELL, 7.0f, null, Mechanism.BREAK, 10.6f, -13.0f, 12.5f, 6.6f, 16.6f, 8.8f, 1.0f, 29.4f),
	BLIZZARD("blizzard", Mode.AUTO, 7.0f, 1.7f, 100, 92, 4.2f, 1.1f, 1.05f, 1.3f, 1, 1, () -> ModItems.AMMO_RIFLE, 6.0f, null, Mechanism.RIFLE, 10.0f, -16.0f, 14.1f, 5.0f, 18.8f, 7.0f, 4.0f, 31.0f),
	RAM("ram", Mode.SEMI, 0.0f, 20.0f, 1, 60, 1.5f, 0.2f, 5.0f, 1.4f, 1, 0, () -> ModItems.ROCKET, 8.0f, ShellEntity.Kind.ROCKET, Mechanism.TUBE, 10.0f, -16.0f, 15.0f, 3.4f, 3.0f, 4.6f, 10.6f, 30.6f),
	PORCUPINE("porcupine", Mode.AUTO, 0.0f, 7.0f, 4, 84, 2.2f, 0.9f, 2.4f, 1.5f, 1, 0, () -> ModItems.MINI_ROCKET, 7.0f, ShellEntity.Kind.MINI_ROCKET, Mechanism.TUBE, 10.0f, -13.0f, 16.56f, 2.6f, 5.0f, 3.6f, -5.2f, 18.6f),
	OWL("owl", Mode.SEMI, 0.0f, 9.0f, 6, 70, 1.6f, 0.6f, 3.0f, 1.25f, 1, 0, () -> ModItems.GRENADE_ROUND, 5.0f, ShellEntity.Kind.GRENADE, Mechanism.REVOLVER, 10.6f, -11.0f, 16.0f, 4.0f, 16.0f, 6.4f, -4.6f, 26.0f),
	FLARE("flare", Mode.SEMI, 0.0f, 10.0f, 1, 30, 0.8f, 0.3f, 2.2f, 1.15f, 1, 0, () -> ModItems.FLARE_ROUND, 5.0f, ShellEntity.Kind.FLARE, Mechanism.BREAK, 10.4f, -1.6f, 13.3f, 4.6f, 13.4f, 5.8f, 12.6f, 14.4f);

	public enum Mode { SEMI, AUTO, BOLT, PUMP }

	/** Звуки перезарядки: начало, середина, конец. */
	public enum Mechanism {
		PISTOL("pistol_out", "pistol_in", "pistol_slide"), REVOLVER("cylinder_open", "cylinder_load", "cylinder_close"), RIFLE("rifle_out", "rifle_in", "rifle_bolt"),
		BOAR("boar_out", "boar_in", "boar_bolt"), SNIPER("sniper_out", "sniper_in", "bolt_cycle"), SHELLS(null, "shell_in", null), BREAK("break_open", "shell_in", "break_close"),
		TUBE("break_open", "tube_load", "break_close");

		public final String start, middle, end;

		Mechanism(String start, String middle, String end) {
			this.start = start;
			this.middle = middle;
			this.end = end;
		}
	}

	public final String id;
	public final Mode mode;
	public final float damage, delay;
	public final int magazine, reloadTicks;
	public final float spreadHip, spreadAim, recoil, zoom;
	public final int pellets, pierce;
	public final Supplier<Item> ammo;
	public final float volume;
	public final ShellEntity.Kind shell;
	public final Mechanism mechanism;
	public final float muzzleY, muzzleZ, sightY, gripY, gripZ, foreY, foreZ, rearZ;

	Gun(String id, Mode mode, float damage, float delay, int magazine, int reloadTicks, float spreadHip, float spreadAim, float recoil, float zoom, int pellets, int pierce,
		Supplier<Item> ammo, float volume, ShellEntity.Kind shell, Mechanism mechanism, float muzzleY, float muzzleZ, float sightY, float gripY, float gripZ, float foreY, float foreZ, float rearZ) {
		this.id = id;
		this.mode = mode;
		this.damage = damage;
		this.delay = delay;
		this.magazine = magazine;
		this.reloadTicks = reloadTicks;
		this.spreadHip = spreadHip;
		this.spreadAim = spreadAim;
		this.recoil = recoil;
		this.zoom = zoom;
		this.pellets = pellets;
		this.pierce = pierce;
		this.ammo = ammo;
		this.volume = volume;
		this.shell = shell;
		this.mechanism = mechanism;
		this.muzzleY = muzzleY;
		this.muzzleZ = muzzleZ;
		this.sightY = sightY;
		this.gripY = gripY;
		this.gripZ = gripZ;
		this.foreY = foreY;
		this.foreZ = foreZ;
		this.rearZ = rearZ;
	}

	/** Заряжается по одному патрону, перезарядку можно прервать выстрелом. */
	public boolean loadsOneByOne() {
		return mechanism == Mechanism.SHELLS;
	}

	public boolean scoped() {
		return zoom >= 3.5f;
	}
}

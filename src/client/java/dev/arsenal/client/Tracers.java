package dev.arsenal.client;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import dev.arsenal.Net;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;

import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.world.phys.Vec3;

/** Светящиеся следы пуль. */
final class Tracers {
	private static final float SPEED = 55, LENGTH = 9;
	private static final List<Tracer> ALL = new ArrayList<>();

	private static final class Tracer {
		final Vec3 from, dir;
		final float length;
		int age;

		Tracer(Vec3 from, Vec3 to) {
			this.from = from;
			Vec3 d = to.subtract(from);
			length = (float) d.length();
			dir = d.normalize();
		}
	}

	private Tracers() {
	}

	static void add(Net.Tracer t) {
		if (ALL.size() < 200) ALL.add(new Tracer(new Vec3(t.x(), t.y(), t.z()), new Vec3(t.x() + t.dx(), t.y() + t.dy(), t.z() + t.dz())));
	}

	static void tick() {
		ALL.removeIf(t -> ++t.age * SPEED > t.length + LENGTH + SPEED);
	}

	static void render(LevelRenderContext context) {
		if (ALL.isEmpty()) return;
		var camera = context.levelState().cameraRenderState;
		Vec3 eye = camera.pos;
		float partial = camera.cameraEntityPartialTicks;
		List<float[]> quads = new ArrayList<>();
		for (Tracer t : ALL) {
			float head = Math.min(t.length, (t.age + partial) * SPEED + 3), tail = Math.max(0.4f, (t.age + partial) * SPEED - LENGTH);
			if (tail >= head) continue;
			Vec3 a = t.from.add(t.dir.scale(tail)).subtract(eye), b = t.from.add(t.dir.scale(head)).subtract(eye);
			Vec3 side = t.dir.cross(a.add(b));
			if (side.lengthSqr() < 1e-6) continue;
			side = side.normalize();
			for (int layer = 0; layer < 2; layer++) {
				float w = layer == 0 ? 3.2f : 1f, alpha = layer == 0 ? 0.25f : 0.9f;
				Vec3 sa = side.scale(w * (0.006 + a.length() * 0.0010)), sb = side.scale(w * (0.006 + b.length() * 0.0010));
				quads.add(new float[]{(float) (a.x - sa.x), (float) (a.y - sa.y), (float) (a.z - sa.z), (float) (a.x + sa.x), (float) (a.y + sa.y), (float) (a.z + sa.z),
					(float) (b.x + sb.x), (float) (b.y + sb.y), (float) (b.z + sb.z), (float) (b.x - sb.x), (float) (b.y - sb.y), (float) (b.z - sb.z), alpha, layer});
			}
		}
		if (quads.isEmpty()) return;
		context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.lightning(), (pose, buffer) -> {
			for (float[] q : quads) {
				vertex(pose, buffer, q, 0, 0.05f);
				vertex(pose, buffer, q, 3, 0.05f);
				vertex(pose, buffer, q, 6, 1);
				vertex(pose, buffer, q, 9, 1);
				vertex(pose, buffer, q, 9, 1);
				vertex(pose, buffer, q, 6, 1);
				vertex(pose, buffer, q, 3, 0.05f);
				vertex(pose, buffer, q, 0, 0.05f);
			}
		});
	}

	private static void vertex(PoseStack.Pose pose, VertexConsumer buffer, float[] q, int i, float fade) {
		buffer.addVertex(pose, q[i], q[i + 1], q[i + 2]).setColor(1f, q[13] == 0 ? 0.62f : 0.9f, q[13] == 0 ? 0.22f : 0.6f, q[12] * fade);
	}
}

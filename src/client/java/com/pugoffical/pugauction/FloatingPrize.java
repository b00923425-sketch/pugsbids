package com.pugoffical.pugauction;

import com.mojang.math.Transformation;
import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.phys.Vec3;

/** The spinning block and its label. Both exist only in your copy of the world. */
public final class FloatingPrize {
	// Servers only use positive ids, so these can't clash.
	private static final int BLOCK_ID = -7_847_101;
	private static final int LABEL_ID = -7_847_102;
	private static final double DISTANCE = 3.0;

	/** True: stays in front of you. False: stays where it was started. */
	public static boolean follow = true;

	private static Display.ItemDisplay block;
	private static Display.TextDisplay label;
	private static Object shownFor;
	private static String shownText = "";
	private static Vec3 spot;
	private static float spin;

	private FloatingPrize() {
	}

	public static void tick(Minecraft client) {
		ClientLevel level = client.level;
		Player player = client.player;
		Event event = Show.event != null ? Show.event : Show.finished;

		if (level == null || player == null) {
			block = null;
			label = null;
			spot = null;
			return;
		}
		if (event == null) {
			remove();
			return;
		}

		if (shownFor != event || gone(block, level) || gone(label, level)) {
			remove();
			if (!spawn(level)) return;
			shownFor = event;
		}

		Vec3 target = inFront(player);
		if (spot == null) {
			spot = target;
		} else if (follow) {
			// Glide after you instead of being glued to the camera.
			double dx = target.x - spot.x;
			double dy = target.y - spot.y;
			double dz = target.z - spot.z;
			boolean far = dx * dx + dy * dy + dz * dz > 400;
			spot = far ? target : new Vec3(spot.x + dx * 0.25, spot.y + dy * 0.25, spot.z + dz * 0.25);
		}

		// Spins faster as time runs out.
		long left = event.msLeft(Show.now());
		spin = Mth.wrapDegrees(spin + (left < 10_000 ? 14.0f : 4.0f));
		double bob = Math.sin(Show.now() / 400.0) * 0.08;

		block.setPos(spot.x, spot.y + bob, spot.z);
		block.setYRot(spin);
		label.setPos(spot.x, spot.y + 0.65, spot.z);

		String text = labelText(event, left);
		if (!text.equals(shownText)) {
			shownText = text;
			label.setText(Component.literal(text));
		}
	}

	private static String labelText(Event event, long left) {
		if (Show.revealing()) {
			if (Show.rolling()) return "Picking a winner...";
			return Show.winner == null ? "No winner" : Show.winner.player() + " wins!";
		}
		String middle;
		if (event.kind == Event.Kind.GIVEAWAY) {
			middle = "Entries: " + event.players();
		} else if (event.best() == null) {
			middle = "Starts at " + Money.format(event.minimum);
		} else {
			middle = event.best().player() + ": " + Money.format(event.best().amount());
		}
		return event.prize + "\n" + middle + "\n" + Event.clock(left);
	}

	private static Vec3 inFront(Player player) {
		double yaw = Math.toRadians(player.getYRot());
		return new Vec3(player.getX() - Math.sin(yaw) * DISTANCE, player.getEyeY() + 0.1, player.getZ() + Math.cos(yaw) * DISTANCE);
	}

	private static boolean gone(Entity entity, ClientLevel level) {
		return entity == null || entity.isRemoved() || entity.level() != level;
	}

	private static boolean spawn(ClientLevel level) {
		block = EntityTypes.ITEM_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
		label = EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.TRIGGERED);
		if (block == null || label == null) return false;

		Player player = Minecraft.getInstance().player;
		spot = spot != null && !follow ? spot : inFront(player);

		block.setId(BLOCK_ID);
		block.setItemStack(Show.prize.copy());
		block.setItemTransform(ItemDisplayContext.NONE);
		block.setTransformation(new Transformation(null, null, new Vector3f(0.7f, 0.7f, 0.7f), null));
		block.setBrightnessOverride(Brightness.FULL_BRIGHT);
		block.setPos(spot.x, spot.y, spot.z);
		block.setOldPosAndRot();
		level.addEntity(block);

		label.setId(LABEL_ID);
		label.setBillboardConstraints(Display.BillboardConstraints.CENTER);
		label.setBrightnessOverride(Brightness.FULL_BRIGHT);
		label.setTransformation(new Transformation(null, null, new Vector3f(0.7f, 0.7f, 0.7f), null));
		label.setPos(spot.x, spot.y + 0.65, spot.z);
		label.setOldPosAndRot();
		level.addEntity(label);
		shownText = "";
		return true;
	}

	/** Moves a parked block to where you're standing now. */
	public static void bringHere() {
		spot = null;
	}

	private static void remove() {
		if (block != null) block.discard();
		if (label != null) label.discard();
		block = null;
		label = null;
		shownFor = null;
		spot = null;
	}
}

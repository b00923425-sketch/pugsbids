package com.pugoffical.pugauction;

import java.security.SecureRandom;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.ItemStack;

/** Runs the current event: starting, chat, ending and the winner reveal. */
public final class Show {
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final long ROLL_MS = 4000;
	private static final long BANNER_MS = 9000;

	public static Event event;
	public static ItemStack prize = ItemStack.EMPTY;
	public static boolean announce = true;
	/** When the last bid or entry came in, so the pug can jump. */
	public static long lastExcitement;

	// The reveal after an event ends.
	public static long revealAt = -1;
	public static Event finished;
	public static Event.Entry winner;
	private static boolean winnerShown;
	private static long lastTick = -1;

	private Show() {
	}

	public static long now() {
		return System.nanoTime() / 1_000_000L;
	}

	public static void start(Event.Kind kind, ItemStack stack, long minimum, long worth, boolean payToBid, long lengthMs) {
		prize = stack;
		event = new Event(kind, stack.getHoverName().getString(), minimum, worth, payToBid, lengthMs, now());
		revealAt = -1;
		finished = null;
		lastTick = -1;
		lastExcitement = now();
		sound("entity.wolf_puglin.ambient", 1.0f);

		String worthText = worth > 0 ? " (worth " + Money.format(worth) + ")" : "";
		if (kind == Event.Kind.AUCTION) {
			say("PUG AUCTION: " + event.prize + worthText + "! Starts at " + Money.format(minimum) + ". "
					+ (payToBid ? "Pay me your bid, losers get refunded." : "Type bid and your amount in chat.")
					+ " Ends in " + Event.clock(lengthMs));
		} else {
			say("PUG GIVEAWAY: " + event.prize + worthText + "! Pay me " + Money.format(minimum) + " to enter. Ends in " + Event.clock(lengthMs));
		}
	}

	public static void cancel() {
		if (event == null) return;
		say("The " + (event.kind == Event.Kind.AUCTION ? "auction" : "giveaway") + " for " + event.prize + " was cancelled.");
		listRefunds(event, true);
		event = null;
	}

	public static void finish() {
		if (event == null) return;
		finished = event;
		winner = event.pickWinner(RANDOM);
		event = null;
		revealAt = now();
		winnerShown = false;
	}

	public static boolean rolling() {
		return finished != null && finished.kind == Event.Kind.GIVEAWAY && finished.players() > 1 && now() - revealAt < ROLL_MS;
	}

	public static boolean revealing() {
		return finished != null;
	}

	public static void tick() {
		if (event != null) {
			long left = event.msLeft(now());
			long second = (left + 999) / 1000;
			if (second <= 5 && second > 0 && second != lastTick) {
				lastTick = second;
				sound("block.note_block.pling", second == 1 ? 2.0f : 1.2f);
			}
			if (left <= 0) finish();
		}

		if (finished != null) {
			if (!winnerShown && !rolling()) {
				winnerShown = true;
				showWinner();
			}
			if (now() - revealAt > ROLL_MS + BANNER_MS) finished = null;
		}
	}

	private static void showWinner() {
		if (winner == null) {
			say("Nobody " + (finished.kind == Event.Kind.AUCTION ? "bid on" : "entered for") + " the " + finished.prize + ".");
			sound("entity.wolf_puglin.whine", 1.0f);
		} else if (finished.kind == Event.Kind.AUCTION) {
			say("SOLD! " + winner.player() + " wins the " + finished.prize + " for " + Money.format(winner.amount()) + "!");
			sound("ui.toast.challenge_complete", 1.0f);
		} else {
			say("WINNER! " + winner.player() + " wins the " + finished.prize + " out of " + finished.players() + " entries!");
			sound("ui.toast.challenge_complete", 1.0f);
		}
		listRefunds(finished, winner == null);
	}

	private static void listRefunds(Event from, boolean cancelled) {
		List<Event.Entry> owed = from.refunds(cancelled);
		if (owed.isEmpty()) return;
		note("Pay these players back:");
		for (Event.Entry entry : owed) {
			note("  " + entry.player() + "  " + Money.format(entry.amount()) + "  (" + entry.amount() + ")");
		}
	}

	// ---- things that happen in chat

	public static void chatLine(String line, String sender) {
		if (event == null) return;
		if (sender == null) {
			ChatParser.Offer payment = ChatParser.payment(line);
			if (payment != null) {
				if (event.payment(payment.player(), payment.amount())) excite();
				return;
			}
		}
		if (event.kind == Event.Kind.AUCTION && !event.payToBid) {
			ChatParser.Offer bid = ChatParser.bid(line, sender, Show::isOnline);
			if (bid != null && !isMe(bid.player()) && event.bid(bid.player(), bid.amount())) excite();
		}
	}

	/** For bids or entries you type into the panel yourself. */
	public static boolean addByHand(String player, long amount) {
		if (event == null || player.isBlank()) return false;
		boolean added = event.kind == Event.Kind.AUCTION ? event.bid(player, amount) : event.enter(player);
		if (added) excite();
		return added;
	}

	private static void excite() {
		lastExcitement = now();
		sound("entity.wolf_puglin.ambient", 1.3f);
	}

	private static boolean isMe(String name) {
		Minecraft client = Minecraft.getInstance();
		return client.player != null && client.player.getGameProfile().name().equalsIgnoreCase(name);
	}

	private static boolean isOnline(String name) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return false;
		for (PlayerInfo info : client.player.connection.getOnlinePlayers()) {
			if (info.getProfile().name().equalsIgnoreCase(name)) return true;
		}
		return false;
	}

	/** Public chat if announcements are on, otherwise just a note to yourself. */
	private static void say(String message) {
		Minecraft client = Minecraft.getInstance();
		if (client.player == null) return;
		if (announce) {
			client.player.connection.sendChat(message.length() > 250 ? message.substring(0, 250) : message);
		} else {
			note(message);
		}
	}

	public static void note(String message) {
		Minecraft client = Minecraft.getInstance();
		if (client.player != null) client.player.sendSystemMessage(Component.literal("[Pug Auction] " + message));
	}

	private static void sound(String id, float pitch) {
		SoundEvent sound = SoundEvent.createVariableRangeEvent(Identifier.withDefaultNamespace(id));
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, 0.8f));
	}
}

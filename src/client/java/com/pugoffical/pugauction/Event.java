package com.pugoffical.pugauction;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.random.RandomGenerator;

/** One auction or giveaway. Plain rules only, nothing about Minecraft in here. */
public class Event {
	public enum Kind { AUCTION, GIVEAWAY }

	public record Entry(String player, long amount) {
	}

	public final Kind kind;
	public final String prize;
	/** Lowest bid for an auction, price to enter for a giveaway. */
	public final long minimum;
	public final long worth;
	/** True if bids are made by paying, false if they're typed in chat. */
	public final boolean payToBid;
	public final long lengthMs;
	private long endsAt;

	private final Map<String, Entry> entries = new LinkedHashMap<>();
	/** Everything each player has paid during the event. */
	private final Map<String, Entry> paid = new LinkedHashMap<>();
	private Entry best;

	public Event(Kind kind, String prize, long minimum, long worth, boolean payToBid, long lengthMs, long now) {
		this.kind = kind;
		this.prize = prize;
		this.minimum = minimum;
		this.worth = worth;
		this.payToBid = payToBid;
		this.lengthMs = lengthMs;
		this.endsAt = now + lengthMs;
	}

	private static String key(String player) {
		return player.toLowerCase(Locale.ROOT);
	}

	public long msLeft(long now) {
		return Math.max(0, this.endsAt - now);
	}

	public void addTime(long ms) {
		this.endsAt += ms;
	}

	/** Returns true if this became the new top bid. */
	public boolean bid(String player, long amount) {
		if (this.kind != Kind.AUCTION || amount < Math.max(1, this.minimum)) return false;
		if (this.best != null && amount <= this.best.amount()) return false;
		this.best = new Entry(player, amount);
		this.entries.put(key(player), this.best);
		return true;
	}

	/** Returns true if the player is newly in. Paying again doesn't buy extra chances. */
	public boolean enter(String player) {
		if (this.kind != Kind.GIVEAWAY) return false;
		return this.entries.putIfAbsent(key(player), new Entry(player, this.minimum)) == null;
	}

	/** Returns true if the payment counted as a new top bid or a new entry. */
	public boolean payment(String player, long amount) {
		if (this.kind == Kind.AUCTION && !this.payToBid) return false; // just an ordinary payment
		this.paid.merge(key(player), new Entry(player, amount), (a, b) -> new Entry(a.player(), a.amount() + b.amount()));
		if (this.kind == Kind.AUCTION) return this.bid(player, amount);
		return amount >= this.minimum && this.enter(player);
	}

	public Entry best() {
		return this.best;
	}

	public int players() {
		return this.entries.size();
	}

	public List<Entry> entrants() {
		return new ArrayList<>(this.entries.values());
	}

	public Entry pickWinner(RandomGenerator random) {
		if (this.kind == Kind.AUCTION) return this.best;
		List<Entry> all = this.entrants();
		return all.isEmpty() ? null : all.get(random.nextInt(all.size()));
	}

	/** Who should get money back. If it was cancelled that's everyone who paid. */
	public List<Entry> refunds(boolean cancelled) {
		List<Entry> owed = new ArrayList<>();
		for (Entry payer : this.paid.values()) {
			long keep = 0;
			if (!cancelled) {
				if (this.kind == Kind.GIVEAWAY) {
					keep = this.entries.containsKey(key(payer.player())) ? payer.amount() : 0;
				} else if (this.best != null && key(this.best.player()).equals(key(payer.player()))) {
					keep = this.best.amount();
				}
			}
			if (payer.amount() > keep) owed.add(new Entry(payer.player(), payer.amount() - keep));
		}
		return owed;
	}

	public static String clock(long ms) {
		long seconds = (ms + 999) / 1000;
		return seconds / 60 + ":" + (seconds % 60 < 10 ? "0" : "") + seconds % 60;
	}

	/** Reads "90", "1:30", "2m" or "45s" as milliseconds, or -1. */
	public static long parseClock(String text) {
		String s = text.trim().toLowerCase(Locale.ROOT);
		long seconds;
		if (s.matches("\\d{1,3}:[0-5]\\d")) {
			String[] parts = s.split(":");
			seconds = Long.parseLong(parts[0]) * 60 + Long.parseLong(parts[1]);
		} else if (s.matches("\\d{1,3}m")) {
			seconds = Long.parseLong(s.substring(0, s.length() - 1)) * 60;
		} else if (s.matches("\\d{1,5}s?")) {
			seconds = Long.parseLong(s.replace("s", ""));
		} else {
			return -1;
		}
		return seconds < 5 || seconds > 24 * 3600 ? -1 : seconds * 1000;
	}
}

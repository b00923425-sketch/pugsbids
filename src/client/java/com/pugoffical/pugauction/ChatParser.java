package com.pugoffical.pugauction;

import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds bids and payments in chat lines. */
public final class ChatParser {
	private static final String AMOUNT = "\\$?([\\d.,]+[kmbt]?)";

	/** The server's own line: "Steve paid you $5M". It has to start the line, so players can't fake it by typing it. */
	private static final Pattern PAYMENT = Pattern.compile(
			"^[^A-Za-z0-9_.]*([.A-Za-z0-9_]{2,20}) paid you " + AMOUNT + "[.!]?\\s*$", Pattern.CASE_INSENSITIVE);
	/** A chat line that ends in "bid 5m". */
	private static final Pattern BID = Pattern.compile("^(.{0,80}?)(?<![A-Za-z0-9_])bid\\s+" + AMOUNT + "\\s*[.!]*\\s*$", Pattern.CASE_INSENSITIVE);
	private static final Pattern NAME = Pattern.compile("[.A-Za-z0-9_]{2,20}");
	private static final Pattern SEPARATOR = Pattern.compile("[:»>›]");

	public record Offer(String player, long amount) {
	}

	private ChatParser() {
	}

	private static String clean(String line) {
		return line.replaceAll("§.", "").trim();
	}

	public static Offer payment(String line) {
		Matcher m = PAYMENT.matcher(clean(line));
		if (!m.matches()) return null;
		long amount = Money.parse(m.group(2));
		return amount < 0 ? null : new Offer(m.group(1), amount);
	}

	/**
	 * @param sender who sent it, if the game told us; otherwise null and the name is read from the line
	 * @param online checks whether a word is the name of someone on the server
	 */
	public static Offer bid(String line, String sender, Predicate<String> online) {
		Matcher m = BID.matcher(clean(line));
		if (!m.matches()) return null;
		long amount = Money.parse(m.group(2));
		if (amount < 0) return null;
		String name = sender != null ? sender : speaker(m.group(1), online);
		return name == null ? null : new Offer(name, amount);
	}

	private static String speaker(String prefix, Predicate<String> online) {
		Matcher names = NAME.matcher(prefix);
		while (names.find()) {
			if (online.test(names.group())) return names.group(); // first one is the person talking
		}

		Matcher separator = SEPARATOR.matcher(prefix);
		if (!separator.find()) return null;
		String last = null;
		names = NAME.matcher(prefix.substring(0, separator.start()));
		while (names.find()) last = names.group();
		return last;
	}
}

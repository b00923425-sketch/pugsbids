package com.pugoffical.pugauction;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/** The on-screen card, and the winner banner with pugs raining down. */
public final class AuctionHud {
	public static final Identifier HOST = PugAuctionClient.id("textures/gui/pug_host.png");
	public static final Identifier HEAD = PugAuctionClient.id("textures/gui/pug_head.png");

	public static final int GOLD = 0xFFFFC83C;
	public static final int WHITE = 0xFFFFFFFF;
	public static final int GREY = 0xFFB9A99A;
	public static final int RED = 0xFFFF5A5A;
	public static final int BACK = 0xE0241A16;
	public static final int EDGE = 0xFFDEB887;

	private AuctionHud() {
	}

	public static void draw(GuiGraphicsExtractor graphics) {
		Minecraft client = Minecraft.getInstance();
		if (client.gui.screen() instanceof AuctionScreen) return;
		if (Show.revealing()) {
			drawBanner(graphics, client.font);
		} else if (Show.event != null) {
			drawCard(graphics, client.font, Show.event);
		}
	}

	public static void frame(GuiGraphicsExtractor graphics, int x, int y, int w, int h) {
		graphics.fill(x, y, x + w, y + h, EDGE);
		graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF000000 | BACK);
	}

	public static void pug(GuiGraphicsExtractor graphics, Identifier picture, int x, int y, int size, int pictureSize) {
		graphics.blit(RenderPipelines.GUI_TEXTURED, picture, x, y, 0, 0, size, size, pictureSize, pictureSize, pictureSize, pictureSize);
	}

	public static void bigItem(GuiGraphicsExtractor graphics, int x, int y, float scale) {
		graphics.pose().pushMatrix();
		graphics.pose().translate((float) x, (float) y);
		graphics.pose().scale(scale, scale);
		graphics.fakeItem(Show.prize, 0, 0);
		graphics.pose().popMatrix();
	}

	public static String fit(Font font, String text, int width) {
		if (font.width(text) <= width) return text;
		String s = text;
		while (!s.isEmpty() && font.width(s + "...") > width) s = s.substring(0, s.length() - 1);
		return s + "...";
	}

	private static void drawCard(GuiGraphicsExtractor graphics, Font font, Event event) {
		int w = 176;
		int h = 62;
		int x = 6;
		int y = Math.max(6, graphics.guiHeight() / 2 - h / 2);
		long left = event.msLeft(Show.now());
		boolean auction = event.kind == Event.Kind.AUCTION;

		frame(graphics, x, y, w, h);

		// The host hops whenever a bid comes in.
		long since = Show.now() - Show.lastExcitement;
		int hop = since < 900 ? (int) Math.abs(Math.sin(since / 900.0 * Math.PI * 3) * 8) : 0;
		pug(graphics, HOST, x + 3, y + 5 - hop, 50, 128);

		int tx = x + 57;
		int tw = w - 62;
		graphics.text(font, auction ? "PUG AUCTION" : "PUG GIVEAWAY", tx, y + 5, GOLD, true);
		graphics.fakeItem(Show.prize, x + w - 20, y + 3);
		graphics.text(font, fit(font, event.prize, tw), tx, y + 18, WHITE, true);

		String line;
		if (!auction) {
			line = event.players() + (event.players() == 1 ? " entry" : " entries") + ", " + Money.format(event.minimum) + " to join";
		} else if (event.best() == null) {
			line = "Starts at " + Money.format(event.minimum);
		} else {
			String amount = Money.format(event.best().amount());
			line = amount + " " + fit(font, event.best().player(), tw - font.width(amount + " "));
		}
		graphics.text(font, fit(font, line, tw), tx, y + 30, event.best() != null ? 0xFF7CFC8A : GREY, true);

		boolean hurry = left < 10_000;
		String clock = Event.clock(left);
		graphics.text(font, clock, tx, y + 42, hurry ? RED : WHITE, true);
		if (event.worth > 0) {
			String worth = "worth " + Money.format(event.worth);
			graphics.text(font, worth, x + w - 5 - font.width(worth), y + 42, GREY, true);
		}

		int full = w - 62;
		int bar = (int) (full * Math.min(1.0, (double) left / event.lengthMs));
		graphics.fill(tx, y + 54, tx + full, y + 57, 0xFF4A3A30);
		graphics.fill(tx, y + 54, tx + bar, y + 57, hurry ? RED : GOLD);
	}

	private static void drawBanner(GuiGraphicsExtractor graphics, Font font) {
		int sw = graphics.guiWidth();
		int sh = graphics.guiHeight();
		boolean rolling = Show.rolling();
		Event.Entry winner = Show.winner;
		long t = Show.now() - Show.revealAt;

		if (!rolling && winner != null) {
			for (int i = 0; i < 26; i++) {
				int size = 10 + i * 7 % 14;
				double speed = 0.05 + (i * 13 % 9) * 0.008;
				int px = (int) ((i * 0.618 % 1.0) * (sw - size) + Math.sin(t / 400.0 + i) * 8);
				int py = (int) ((t * speed + i * 53) % (sh + 40)) - 30;
				pug(graphics, HEAD, px, py, size, 16);
			}
		}

		String top;
		String big;
		String bottom;
		if (rolling) {
			List<Event.Entry> all = Show.finished.entrants();
			// Names flick past quickly, then slow down.
			int step = (int) (Math.sqrt(t / 4000.0) * 40);
			top = "PICKING A WINNER";
			big = all.get(step % all.size()).player();
			bottom = all.size() + " entries";
		} else if (winner == null) {
			top = "NO WINNER";
			big = Show.finished.prize;
			bottom = "Maybe next time";
		} else {
			boolean auction = Show.finished.kind == Event.Kind.AUCTION;
			top = auction ? "SOLD!" : "WINNER!";
			big = winner.player();
			bottom = Show.finished.prize + (auction ? " for " + Money.format(winner.amount()) : "");
		}

		int w = Math.min(sw - 20, Math.max(210, Math.max(font.width(big) * 2, font.width(bottom)) + 90));
		int h = 74;
		int x = (sw - w) / 2;
		int y = sh / 5;
		frame(graphics, x, y, w, h);
		pug(graphics, HOST, x + 5, y + 6 - (rolling ? 0 : (int) Math.abs(Math.sin(t / 180.0) * 5)), 62, 128);

		int cx = x + 70 + (w - 76) / 2;
		graphics.text(font, top, cx - font.width(top) / 2, y + 9, GOLD, true);
		float scale = Math.min(2.0f, (w - 82) / (float) Math.max(1, font.width(big)));
		graphics.pose().pushMatrix();
		graphics.pose().translate(cx - font.width(big) * scale / 2, (float) (y + 26));
		graphics.pose().scale(scale, scale);
		graphics.text(font, big, 0, 0, WHITE, true);
		graphics.pose().popMatrix();
		String last = fit(font, bottom, w - 82);
		graphics.text(font, last, cx - font.width(last) / 2, y + 54, GREY, true);
	}
}

package com.pugoffical.pugauction;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The panel: pick a block on the left, set it up on the right. */
public class AuctionScreen extends Screen {
	private static final int CELL = 18;

	// Kept between openings so you can run the same thing again.
	private static boolean giveaway;
	private static boolean payToBid;
	private static String search = "";
	private static String minimum = "1m";
	private static String entry = "1";
	private static String worth = "";
	private static String timer = "2:00";

	private final List<ItemStack> all = new ArrayList<>();
	private final List<String> names = new ArrayList<>();
	private final List<ItemStack> shown = new ArrayList<>();

	private String problem = "";
	private String byHandName = "";
	private String byHandAmount = "";
	private boolean wasRunning;
	private int scroll;
	private int px, py, pw, ph;
	private int gridX, gridY, cols, rows;
	private int rightX, rightW;

	public AuctionScreen() {
		super(Component.literal("Pug Auction House"));
	}

	@Override
	protected void init() {
		if (this.all.isEmpty()) {
			for (Item item : BuiltInRegistries.ITEM) {
				if (item instanceof BlockItem) {
					ItemStack stack = item.getDefaultInstance();
					this.all.add(stack);
					this.names.add(stack.getHoverName().getString().toLowerCase(Locale.ROOT));
				}
			}
		}

		this.pw = Math.min(this.width - 12, 420);
		this.ph = Math.min(this.height - 8, 232);
		this.px = (this.width - this.pw) / 2;
		this.py = (this.height - this.ph) / 2;
		this.cols = (this.pw / 2 - 20) / CELL;
		this.gridX = this.px + 8;
		this.gridY = this.py + 50;
		this.rows = (this.ph - 58) / CELL;
		this.rightX = this.gridX + this.cols * CELL + 16;
		this.rightW = this.px + this.pw - 8 - this.rightX;

		EditBox searchBox = this.box(this.gridX, this.py + 28, this.cols * CELL, "Search blocks", search, 40);
		searchBox.setResponder(text -> {
			search = text;
			this.scroll = 0;
			this.filter();
		});
		this.filter();

		this.wasRunning = Show.event != null;
		if (this.wasRunning) {
			this.initRunning();
		} else {
			this.initSetup();
		}
	}

	private void initSetup() {
		int x = this.rightX;
		int w = this.rightW;
		int half = (w - 4) / 2;
		int field = x + 62;
		int y = this.py;

		this.button(this.px + this.pw - 148, y + 4, 68, 18, giveaway ? "Auction" : "[Auction]", () -> this.switchTo(false));
		this.button(this.px + this.pw - 76, y + 4, 68, 18, giveaway ? "[Giveaway]" : "Giveaway", () -> this.switchTo(true));

		if (giveaway) {
			this.box(field, y + 66, w - 62, "1", entry, 16).setResponder(text -> entry = text);
		} else {
			this.box(field, y + 66, w - 62, "like 500k or 5m", minimum, 16).setResponder(text -> minimum = text);
		}
		this.box(field, y + 87, w - 62, "optional", worth, 16).setResponder(text -> worth = text);
		EditBox time = this.box(field, y + 108, w - 62, "like 1:30", timer, 8);
		time.setResponder(text -> timer = text);

		String[] quick = {"0:30", "1:00", "2:00", "5:00"};
		int qw = (w - 6) / 4;
		for (int i = 0; i < quick.length; i++) {
			String value = quick[i];
			this.button(x + i * (qw + 2), y + 129, qw, 16, value, () -> time.setValue(value));
		}

		if (!giveaway) {
			this.button(x, y + 149, half, 18, payToBid ? "Bids: by paying" : "Bids: in chat", () -> {
				payToBid = !payToBid;
				this.rebuildWidgets();
			});
		}
		this.button(giveaway ? x : x + half + 4, y + 149, giveaway ? w : half, 18, "Announce: " + (Show.announce ? "ON" : "OFF"), () -> {
			Show.announce = !Show.announce;
			this.rebuildWidgets();
		});
		this.floatButton(x, y + 169, w);
		this.button(x, y + 201, w, 20, giveaway ? "START GIVEAWAY" : "START AUCTION", this::start);
	}

	private void initRunning() {
		int x = this.rightX;
		int w = this.rightW;
		int half = (w - 4) / 2;
		int y = this.py;
		boolean auction = Show.event.kind == Event.Kind.AUCTION;

		int nameW = auction ? w - 98 : w - 40;
		this.box(x, y + 127, nameW, "Player", this.byHandName, 20).setResponder(text -> this.byHandName = text);
		if (auction) {
			this.box(x + nameW + 4, y + 127, 54, "Bid", this.byHandAmount, 16).setResponder(text -> this.byHandAmount = text);
		}
		this.button(x + w - 36, y + 127, 36, 18, "Add", this::addByHand);
		this.floatButton(x, y + 169, w);
		this.button(x, y + 149, half, 18, "+30 seconds", () -> Show.event.addTime(30_000));
		this.button(x + half + 4, y + 149, half, 18, "Cancel", () -> {
			Show.cancel();
			this.rebuildWidgets();
		});
		this.button(x, y + 201, w, 20, auction ? "SELL NOW" : "PICK WINNER NOW", () -> {
			Show.finish();
			this.onClose();
		});
	}

	private void floatButton(int x, int y, int w) {
		this.button(x, y, w, 18, FloatingPrize.follow ? "Block: follows me" : "Block: stays in place", () -> {
			FloatingPrize.follow = !FloatingPrize.follow;
			FloatingPrize.bringHere();
			this.rebuildWidgets();
		});
	}

	private Button button(int x, int y, int w, int h, String text, Runnable action) {
		return this.addRenderableWidget(Button.builder(Component.literal(text), pressed -> {
			if (this.wasRunning && Show.event == null) return; // it just ended
			action.run();
		}).bounds(x, y, w, h).build());
	}

	private EditBox box(int x, int y, int w, String hint, String value, int max) {
		EditBox box = new EditBox(this.font, x, y, w, 18, Component.literal(hint));
		box.setMaxLength(max);
		box.setHint(Component.literal(hint));
		box.setValue(value);
		return this.addRenderableWidget(box);
	}

	private void switchTo(boolean toGiveaway) {
		giveaway = toGiveaway;
		this.problem = "";
		this.rebuildWidgets();
	}

	private void filter() {
		String wanted = search.trim().toLowerCase(Locale.ROOT);
		this.shown.clear();
		for (int i = 0; i < this.all.size(); i++) {
			if (this.names.get(i).contains(wanted)) this.shown.add(this.all.get(i));
		}
		this.scroll = Math.min(this.scroll, this.maxScroll());
	}

	private int maxScroll() {
		int lines = (this.shown.size() + this.cols - 1) / this.cols;
		return Math.max(0, lines - this.rows);
	}

	private void start() {
		long min = Money.parse(giveaway ? entry : minimum);
		long value = worth.isBlank() ? 0 : Money.parse(worth);
		long time = Event.parseClock(timer);

		if (Show.prize.isEmpty()) {
			this.problem = "Pick a block first";
		} else if (min < 1) {
			this.problem = giveaway ? "Check the entry price" : "Check the minimum bid";
		} else if (value < 0) {
			this.problem = "Check the worth";
		} else if (time < 0) {
			this.problem = "Check the timer";
		} else {
			Show.start(giveaway ? Event.Kind.GIVEAWAY : Event.Kind.AUCTION, Show.prize, min, value, payToBid, time);
			this.onClose();
		}
	}

	private void addByHand() {
		boolean auction = Show.event.kind == Event.Kind.AUCTION;
		if (Show.addByHand(this.byHandName.trim(), auction ? Money.parse(this.byHandAmount) : 0)) {
			this.problem = "";
			this.byHandName = "";
			this.byHandAmount = "";
			this.rebuildWidgets();
		} else {
			this.problem = auction ? "That bid is too low" : "Already in, or no name";
		}
	}

	private int cellAt(double mouseX, double mouseY) {
		if (mouseX < this.gridX || mouseY < this.gridY) return -1;
		int col = (int) (mouseX - this.gridX) / CELL;
		int row = (int) (mouseY - this.gridY) / CELL;
		if (col >= this.cols || row >= this.rows) return -1;
		int index = (row + this.scroll) * this.cols + col;
		return index < this.shown.size() ? index : -1;
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		int cell = this.cellAt(event.x(), event.y());
		if (cell >= 0 && Show.event == null && !Show.revealing()) {
			Show.prize = this.shown.get(cell).copy();
			this.problem = "";
			return true;
		}
		return super.mouseClicked(event, doubleClick);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
		if (x < this.rightX) {
			this.scroll = Math.max(0, Math.min(this.maxScroll(), this.scroll - (int) Math.signum(scrollY)));
			return true;
		}
		return super.mouseScrolled(x, y, scrollX, scrollY);
	}

	@Override
	public void tick() {
		super.tick();
		if (this.wasRunning != (Show.event != null)) this.rebuildWidgets();
	}

	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		AuctionHud.frame(graphics, this.px, this.py, this.pw, this.ph);
		graphics.fill(this.px + 1, this.py + 1, this.px + this.pw - 1, this.py + 25, 0xFF6B4A33);
		AuctionHud.pug(graphics, AuctionHud.HEAD, this.px + 6, this.py + 3, 20, 16);
		graphics.text(this.font, "Pug Auction House", this.px + 31, this.py + 9, AuctionHud.GOLD, true);

		super.extractRenderState(graphics, mouseX, mouseY, delta);

		this.drawGrid(graphics, mouseX, mouseY);
		if (Show.event != null) {
			this.drawRunning(graphics, Show.event);
		} else {
			this.drawSetup(graphics);
		}
		if (!this.problem.isEmpty()) {
			graphics.text(this.font, this.problem, this.rightX, this.py + 190, AuctionHud.RED, true);
		}
	}

	private void drawGrid(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int w = this.cols * CELL;
		int h = this.rows * CELL;
		graphics.fill(this.gridX, this.gridY, this.gridX + w, this.gridY + h, 0xFF17100D);

		int hover = this.cellAt(mouseX, mouseY);
		for (int i = 0; i < this.cols * this.rows; i++) {
			int index = i + this.scroll * this.cols;
			if (index >= this.shown.size()) break;
			ItemStack stack = this.shown.get(index);
			int x = this.gridX + i % this.cols * CELL;
			int y = this.gridY + i / this.cols * CELL;
			boolean picked = !Show.prize.isEmpty() && stack.getItem() == Show.prize.getItem();
			if (picked) {
				graphics.fill(x, y, x + CELL, y + CELL, AuctionHud.GOLD);
				graphics.fill(x + 1, y + 1, x + CELL - 1, y + CELL - 1, 0xFF6B4A33);
			} else if (index == hover) {
				graphics.fill(x, y, x + CELL, y + CELL, 0xFF6B4A33);
			}
			graphics.fakeItem(stack, x + 1, y + 1);
		}
		if (this.shown.isEmpty()) {
			graphics.text(this.font, "No blocks found", this.gridX + 6, this.gridY + 6, AuctionHud.GREY, true);
		}

		int max = this.maxScroll();
		if (max > 0) {
			int handle = Math.max(10, h * this.rows / (this.rows + max));
			int top = this.gridY + (h - handle) * this.scroll / max;
			graphics.fill(this.gridX + w + 2, this.gridY, this.gridX + w + 5, this.gridY + h, 0xFF17100D);
			graphics.fill(this.gridX + w + 2, top, this.gridX + w + 5, top + handle, AuctionHud.EDGE);
		}
		if (hover >= 0) {
			graphics.setComponentTooltipForNextFrame(this.font, List.of(this.shown.get(hover).getHoverName()), mouseX, mouseY);
		}
	}

	private void drawPrize(GuiGraphicsExtractor graphics, String under) {
		int x = this.rightX;
		int y = this.py + 28;
		graphics.fill(x, y, x + 34, y + 34, 0xFF17100D);
		if (Show.prize.isEmpty()) {
			graphics.text(this.font, "Pick a block", x + 40, y + 8, AuctionHud.WHITE, true);
			graphics.text(this.font, "from the left", x + 40, y + 20, AuctionHud.GREY, true);
			return;
		}
		AuctionHud.bigItem(graphics, x + 1, y + 1, 2.0f);
		String name = AuctionHud.fit(this.font, Show.prize.getHoverName().getString(), this.rightW - 40);
		graphics.text(this.font, name, x + 40, y + 8, AuctionHud.WHITE, true);
		graphics.text(this.font, under, x + 40, y + 20, AuctionHud.GREY, true);
	}

	private void drawSetup(GuiGraphicsExtractor graphics) {
		this.drawPrize(graphics, giveaway ? "Giveaway prize" : "Up for auction");
		graphics.text(this.font, giveaway ? "Entry fee" : "Min bid", this.rightX, this.py + 71, AuctionHud.WHITE, true);
		graphics.text(this.font, "Worth", this.rightX, this.py + 92, AuctionHud.WHITE, true);
		graphics.text(this.font, "Timer", this.rightX, this.py + 113, AuctionHud.WHITE, true);
	}

	private void drawRunning(GuiGraphicsExtractor graphics, Event event) {
		boolean auction = event.kind == Event.Kind.AUCTION;
		this.drawPrize(graphics, Event.clock(event.msLeft(Show.now())) + " left");
		int x = this.rightX;
		int y = this.py + 70;
		String top;
		if (!auction) {
			top = "Entries: " + event.players();
		} else if (event.best() == null) {
			top = "No bids yet, starts at " + Money.format(event.minimum);
		} else {
			top = "Top: " + event.best().player() + " " + Money.format(event.best().amount());
		}
		graphics.text(this.font, AuctionHud.fit(this.font, top, this.rightW), x, y, AuctionHud.GOLD, true);
		String how = auction ? (event.payToBid ? "Bidding by /pay" : "Bidding in chat") : "Entry: pay " + Money.format(event.minimum);
		graphics.text(this.font, how, x, y + 13, AuctionHud.GREY, true);
		graphics.text(this.font, auction ? "Missed a bid? Add it:" : "Missed someone? Add them:", x, y + 43, AuctionHud.WHITE, true);
	}
}

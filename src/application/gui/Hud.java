package application.gui;

import java.util.EnumSet;
import java.util.Set;

import application.setting.Settings;
import javafx.application.Platform;
import javafx.beans.Observable;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;

/**
 * Draft values the screen preview needs. Initialised from {@link Settings}; pages bind their fields
 * into these properties, so every open page feeds the same live picture.
 *
 * <p>All geometry lives in {@link #redraw}, calibrated against 1920×1080 in-game screenshots at the
 * default font size.
 */
final class Hud {
	enum Part { BAR, MINI, SIDE, PORTRAIT_L, PORTRAIT_R, TOT, SHARD, TOP_BUFFS, MINIMAP, MENU, PANEL }

	// 사이드 패널 크기 1~4단계의 높이(스크린샷 실측). 폭은 설정값 그대로.
	private static final int[] PANEL_H = { 680, 798, 894, 996 };

	// portrait size slider (%) ↔ hp bar height written to XML
	private static final int[] PCT = { 28, 36, 44, 52, 60, 68, 76, 84, 92, 100 };
	private static final int[] HP = { 29, 33, 35, 39, 43, 45, 49, 51, 55, 59 };

	static int pctFromHp(int hp) {
		for (int i = 0; i < HP.length; i++) if (HP[i] == hp) return PCT[i];
		return 100;
	}

	static int hpFromPct(int pct) {
		for (int i = 0; i < PCT.length; i++) if (PCT[i] == pct) return HP[i];
		return HP[HP.length - 1];
	}

	final IntegerProperty barRow, barCol, slot, gap, barY;
	final IntegerProperty miniCount, miniSize, miniGap, miniX, miniY;
	final IntegerProperty portraitPct, lx, ly, rx, ry, lbSize, lbGap, lbCol, rbSize, rbGap, rbCol, totX, totY;
	final IntegerProperty shardH, shardX, shardY, tbSize, tbGap, tbCol, minimap, sideSize, panelW;
	final BooleanProperty showMinimap, menuRight, menuHorizontal;
	/** 프리뷰가 가정하는 화면 높이(1080/1440/2160, 16:9). 게임 UI는 해상도에 따라 커지지 않으므로 픽셀 크기는 그대로다. */
	final IntegerProperty res = p(1080);
	/** Font 페이지의 Text size(0~10). 글자 크기에 따라 배치가 달라지는 다른 페이지의 프리뷰가 Done 전에도 따라오게 여기 둔다. */
	final IntegerProperty textSize = p(0);
	private final Observable[] all;

	Hud(Settings s) {
		textSize.set(s.getFontSize());
		barRow = p(s.getBottomBar_row()); barCol = p(s.getBottomBar_column()); slot = p(s.getSlot_size());
		gap = p(s.getIcon_spacing()); barY = p(s.getBottomBar_Pos_Y());
		miniCount = p(s.getMiniSlot_count()); miniSize = p(s.getMiniSlot_size()); miniGap = p(s.getMiniSlot_spacing());
		miniX = p(s.getMiniSlot_pos_x()); miniY = p(s.getMiniSlot_pos_y());
		portraitPct = p(pctFromHp(s.getLPortrait_hp_height()));
		lx = p(s.getLPortrait_x()); ly = p(s.getLPortrait_y()); rx = p(s.getRPortrait_x()); ry = p(s.getRPortrait_y());
		lbSize = p(s.getLP_buff_size()); lbGap = p(s.getLP_buff_spacing()); lbCol = p(s.getLP_buff_column());
		rbSize = p(s.getRP_buff_size()); rbGap = p(s.getRP_buff_spacing()); rbCol = p(s.getRP_buff_column());
		totX = p(s.getTargetOfTargetX() / 2); totY = p(s.getToT_layout_top());
		shardH = p(s.getSoulshard_height()); shardX = p(s.getSoulshard_x()); shardY = p(s.getSoulshard_y());
		tbSize = p(s.getTop_buff_size()); tbGap = p(s.getTop_buff_spacing()); tbCol = p(s.getTop_buff_column());
		minimap = p(s.getMinimap_size());
		sideSize = p(s.getSidebar_slot_size());
		panelW = p(s.getSidePanelWidth());
		showMinimap = new SimpleBooleanProperty(s.getShowMiniMap() == 1);
		menuRight = new SimpleBooleanProperty(s.isMenuIcon_right());
		menuHorizontal = new SimpleBooleanProperty(s.isMenuIcon_horizontal());
		all = new Observable[] { barRow, barCol, slot, gap, barY, miniCount, miniSize, miniGap, miniX, miniY, portraitPct,
				lx, ly, rx, ry, lbSize, lbGap, lbCol, rbSize, rbGap, rbCol, totX, totY, shardH, shardX, shardY, tbSize,
				tbGap, tbCol, minimap, sideSize, panelW, showMinimap, menuRight, menuHorizontal, res };
	}

	private static IntegerProperty p(int v) {
		return new SimpleIntegerProperty(v);
	}

	/** A 16:9 schematic of the whole HUD; {@code focus} parts are highlighted, the rest dimmed. */
	Node screen(Part... focus) {
		return screen(null, focus.length == 0 ? EnumSet.noneOf(Part.class) : EnumSet.of(focus[0], focus));
	}

	/** 탭형 페이지용: {@code tab}번째 탭이 열려 있으면 {@code byTab[tab]}의 요소만 강조한다. */
	@SafeVarargs
	final Node screen(IntegerProperty tab, Set<Part>... byTab) {
		Pane canvas = new Pane();
		canvas.setManaged(false);
		canvas.setStyle("-fx-background-color: #101214;");
		Scale sc = new Scale(1, 1, 0, 0);
		canvas.getTransforms().add(sc);

		// Height follows width (16:9) through content bias, so it is right on the very first layout pass.
		Pane holder = new Pane(canvas) {
			@Override public Orientation getContentBias() { return Orientation.HORIZONTAL; }
			@Override protected double computeMinWidth(double h) { return 0; }
			@Override protected double computePrefWidth(double h) { return 320; }
			@Override protected double computePrefHeight(double w) { return (w < 0 ? 320 : w) * 9 / 16; }
			@Override protected double computeMinHeight(double w) { return computePrefHeight(w); }
			@Override protected double computeMaxHeight(double w) { return computePrefHeight(w); }
			@Override protected void layoutChildren() {
				double k = getWidth() * 9 / 16 / res.get(); // 선택한 해상도 전체가 프리뷰 폭에 맞도록 축소
				sc.setX(k);
				sc.setY(k);
			}
		};
		res.addListener(o -> holder.requestLayout());
		holder.getStyleClass().add("stage-dark");
		holder.setMaxWidth(Double.MAX_VALUE);
		Rectangle clip = new Rectangle();
		clip.widthProperty().bind(holder.widthProperty());
		clip.heightProperty().bind(holder.heightProperty());
		holder.setClip(clip);

		boolean[] queued = { false };
		Runnable schedule = () -> {
			if (queued[0]) return;
			queued[0] = true;
			Platform.runLater(() -> { queued[0] = false; redraw(canvas, byTab[tab == null ? 0 : Math.min(tab.get(), byTab.length - 1)]); });
		};
		for (Observable o : all) o.addListener(x -> schedule.run());
		if (tab != null) tab.addListener(x -> schedule.run());
		redraw(canvas, byTab[tab == null ? 0 : Math.min(tab.get(), byTab.length - 1)]);
		return holder;
	}

	// Measured from 1920×1080 screenshots (default, bar raised, portraits moved, 3×21) and BottomBar.java.
	private static final int[] TOT_H = { 20, 23, 24, 27, 30, 31, 34, 35, 38, 41 }, TAG = { 9, 12, 13, 15, 16, 17, 18, 19, 21, 22 };

	private void redraw(Pane c, Set<Part> f) {
		c.getChildren().clear();
		double H = res.get(), W = H * 16 / 9, cx = W / 2;
		c.resize(W, H);

		// Centre guides: most offsets are measured from the screen centre.
		for (Line l : new Line[] { new Line(cx, 0, cx, H), new Line(0, H / 2, W, H / 2) }) {
			l.setStroke(Color.web("#24272c"));
			l.setStrokeWidth(2);
			l.getStrokeDashArray().addAll(10.0, 14.0);
			c.getChildren().add(l);
		}

		box(c, cx - 375, H - 10, 750, 6, false); // XP바

		// Menu icons: nine in a bottom corner, in a row or a column.
		for (int k = 0; k < 9; k++) {
			double along = 8 + k * 35.5, mx = menuHorizontal.get() ? along : 8, my = menuHorizontal.get() ? 8 : along;
			box(c, menuRight.get() ? W - mx - 30 : mx, H - my - 28, 30, 28, f.contains(Part.MENU));
		}

		// 사이드 패널: 왼쪽(장비)과 오른쪽(인벤토리)이 화면 위쪽 모서리에 붙고, 크기 단계에 따라 폭과 높이가 함께 커진다.
		if (f.contains(Part.PANEL)) {
			int pw = panelW.get() + 3;
			double ph = PANEL_H[pw < 472 ? 0 : pw < 528 ? 1 : pw < 608 ? 2 : 3];
			for (double px : new double[] { 0, W - pw }) {
				Rectangle r = new Rectangle(px, 28, pw, ph);
				r.setFill(Color.web("#e0a23a", 0.12));
				r.setStroke(Color.web("#e0a23a"));
				r.setStrokeWidth(3);
				c.getChildren().add(r);
			}
		}

		// Bottom bar: centred, pitch = slot + gap + 2, sits above the XP bars and rises with "Move up".
		boolean bf = f.contains(Part.BAR);
		double pitch = slot.get() + gap.get() + 2;
		double barW = barCol.get() * pitch, barBottom = H - 36 - barY.get();
		double barTop = barBottom - barRow.get() * pitch + 5;
		// 슬롯의 보이는 크기는 간격과 무관하다(기본값 59/-7에서 48px). 간격은 슬롯 사이 거리만 바꾸고, 많이 좁히면 테두리가 겹친다.
		double vis = slot.get() - 2 * margin(slot.get()) + 3, off = (pitch - 6 - vis) / 2;
		grid(c, cx - barW / 2 + off, barTop + off, barCol.get(), barRow.get(), pitch, vis, bf);

		double sp = sideSize.get() - 3, sTop = H / 2 - 4.5 * sp; // 유저가 드래그로 옮기는 요소라 오른쪽 가장자리 세로 중앙에 둔다
		for (int k = 0; k < 2; k++)
			grid(c, W - 28 - sp + 6 - (1 - k) * (sp + 14), sTop, 1, 9, sp, sp - 6, f.contains(Part.SIDE));

		// Soul shards: five, centred at cx + x, just above the bar.
		double sh = shardH.get() * 0.75, sw = shardH.get() * 0.6, sPitch = shardH.get() * 0.75;
		double shCy = barTop - 19 - shardY.get();
		for (int i = 0; i < 5; i++)
			box(c, cx + shardX.get() + (i - 2) * sPitch - sw / 2, shCy - sh / 2, sw, sh, f.contains(Part.SHARD));

		// Mini bar: one row centred at cx + x, above the bar; not tied to the portraits.
		if (miniCount.get() > 0) {
			double mp = miniSize.get() + miniGap.get();
			double mv = miniSize.get() - 2 * margin(miniSize.get()) + 4, mo = (mp - 2 - mv) / 2; // 기본값 37/-4에서 31px
			grid(c, cx + miniX.get() - miniCount.get() * mp / 2 + mo, barTop - 8 - miniY.get() - mp + mo, miniCount.get(), 1, mp, mv,
					f.contains(Part.MINI));
		}

		// Portraits. The right dock holds portrait + category tag + target-of-target; the left one is
		// lifted by the same amount (BottomBar: lp_pos_y = y + diff) so both line up when y is equal.
		boolean lf = f.contains(Part.PORTRAIT_L), rf = f.contains(Part.PORTRAIT_R), tf = f.contains(Part.TOT);
		int hp = hpFromPct(portraitPct.get()), i = 0;
		while (i < HP.length - 1 && HP[i] != hp) i++;
		double diff = TOT_H[i] + 1 + TAG[i] + 10 + totY.get();
		double pw = hp * 5.6, base = barTop - 12;
		portrait(c, cx + lx.get(), base - ly.get() - diff, pw, hp, lbSize.get(), lbGap.get(), lbCol.get(), lf);
		double rBottom = base - ry.get() - diff;
		portrait(c, cx + rx.get(), rBottom, pw, hp, rbSize.get(), rbGap.get(), rbCol.get(), rf);
		box(c, cx + rx.get() - 20, rBottom + 5, 40, TAG[i] - 4, rf); // category tag ("Elite")
		double tw = TOT_H[i] * 3.7, th = TOT_H[i] * 0.45, tx = cx + rx.get() + totX.get();
		box(c, tx - tw / 2, base - ry.get() - th, tw, th, tf); // target of target bar
		box(c, tx - tw * 0.3, base - ry.get() - th - 14, tw * 0.6, 9, tf); // its name

		// Top buffs: centred at the top, wrapping downward (timer text under each row).
		double tp = tbSize.get() + tbGap.get();
		for (int n = tbCol.get() + tbCol.get() / 2, k = 0; k < n; k++) {
			int r = k / tbCol.get(), inRow = Math.min(tbCol.get(), n - r * tbCol.get());
			box(c, cx - inRow * tp / 2 + (k % tbCol.get()) * tp, 8 + r * (tp + 14), tbSize.get(), tbSize.get(), f.contains(Part.TOP_BUFFS));
		}

		// Minimap: round, anchored top-right, grows down-left.
		if (showMinimap.get()) {
			double d = minimap.get() * 0.94;
			Circle m = new Circle(W - 20 - d / 2, 42 + d / 2, d / 2);
			m.setFill(fill(f.contains(Part.MINIMAP)));
			c.getChildren().add(m);
		}
	}

	/** HP + resource bar ending at {@code bottom}, name above, two sample buff rows above the name. */
	private static void portrait(Pane c, double centerX, double bottom, double w, int hp, int bSize, int bGap, int bCol, boolean hi) {
		double top = bottom - hp - 1;
		box(c, centerX - w / 2, top, w, hp * 0.62, hi);
		box(c, centerX - w / 2, top + hp * 0.68, w, hp * 0.32, hi);
		box(c, centerX - w * 0.25, top - 18, w * 0.5, 10, hi); // name
		double p = bSize + bGap, y = top - 28 - bSize - 13;
		// Top-aligned: the full row sits on top, the remainder (soonest to expire) below it, both centred.
		for (int n = bCol + 3, k = 0; k < n; k++) {
			int r = k / bCol, inRow = Math.min(bCol, n - r * bCol);
			box(c, centerX - inRow * p / 2 + (k % bCol) * p, y - (1 - r) * (p + 13), bSize, bSize, hi);
		}
	}

	/** 슬롯 크기별 안쪽 여백. BottomBar·CSIView가 쓰는 표와 같다. */
	private static int margin(int s) {
		return s > 84 ? 11 : s > 76 ? 10 : s > 68 ? 9 : s > 60 ? 8 : s > 52 ? 7 : s > 42 ? 6 : s > 34 ? 5 : 4;
	}

	private static void grid(Pane c, double x, double y, int cols, int rows, double pitch, double size, boolean hi) {
		for (int r = 0; r < rows; r++)
			for (int k = 0; k < cols; k++) box(c, x + k * pitch, y + r * pitch, size, size, hi);
	}

	private static Color fill(boolean hi) {
		return hi ? Color.web("#e0a23a") : Color.web("#383c42"); // 호박색 / 슬레이트
	}

	private static void box(Pane c, double x, double y, double w, double h, boolean hi) {
		Rectangle r = new Rectangle(x, y, Math.max(1, w), Math.max(1, h));
		r.setArcWidth(3);
		r.setArcHeight(3);
		r.setFill(fill(hi));
		c.getChildren().add(r);
	}
}

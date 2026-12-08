package application.gui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import application.setting.Settings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.transform.Scale;

/** 동작은 원본 그대로: 스위치를 켜면 프리셋 적용, 끄면 전부 0. 프리뷰는 게임에서 실제로 쓰는 배경 이미지를 같은 공식으로 어둡게 해서 보여준다. */
final class DarkModePage extends Page {
	private static final String[] NAMES = { "Action bar", "Castbar", "Main portraits", "Floating portraits",
			"Combo sequencer", "Soul shards", "Minimap", "Windows" };
	private static final int[] PRESET = { -64, -63, -77, -77, -66, -66, -77, -67 };
	// NAMES와 같은 순서의 원본 이미지 (Data/GUI/Customized/gfx 기준). 마지막(Windows)은 borders 9조각을 합성한다.
	private static final String GFX = "Data/GUI/Customized/gfx/";
	private static final String[] FILES = { "bottombar/a45.png", "castbar/top_bg_a70.png", "portrait/hp_bg_a70.png",
			"portrait/hp_bg_a35.png", "csi/slot_a80.png", "soulshard/bg.png", "minimap/minimap.png" };
	private static final int MINIMAP = 6; // NAMES에서 미니맵의 자리
	private static final int MAX_W = 150, MAX_H = 64; // 타일 하나의 표시 한계

	private final IntegerProperty[] v = new IntegerProperty[NAMES.length];
	private BooleanProperty dark;

	DarkModePage() {
		super("Appearance", "Dark Mode");
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		int[] cur = { s.getSlot_bg_lightness(), s.getCastbar_bg_lightness(), s.getMainPortrait_bg_lightness(),
				s.getFloatingPortrait_bg_lightness(), s.getCsi_bg_lightness(), s.getSoulshard_bg_lightness(),
				s.getMinimap_bg_lightness(), s.getWindows_bg_lightness() };
		f.section("Dark mode");
		dark = f.toggle("Darken backgrounds", Arrays.stream(cur).anyMatch(x -> x != 0)).value;
		f.section("Brightness");
		for (int i = 0; i < v.length; i++)
			v[i] = f.slider(NAMES[i], -100, 0, cur[i], 1, "%").disableIf(dark.not()).value;
		dark.addListener((o, was, on) -> {
			for (int i = 0; i < v.length; i++) v[i].set(on ? PRESET[i] : 0);
		});
	}

	@Override
	protected Node preview(Hud hud) {
		GridPane g = new GridPane();
		g.setHgap(14);
		g.setVgap(12);
		for (int i = 0; i < v.length; i++) {
			int[][] src = i < FILES.length ? load(FILES[i]) : window(); // {픽셀, {폭, 높이}}
			int w = src[1][0], h = src[1][1];
			int[] in = src[0], out = new int[in.length];
			WritableImage img = new WritableImage(w, h);
			ImageView view = new ImageView(img);
			view.setPreserveRatio(true);
			if (w * MAX_H > h * MAX_W) view.setFitWidth(Math.min(w, MAX_W)); // 가로로 긴 이미지는 폭에, 아니면 높이에 맞춘다
			else view.setFitHeight(Math.min(h, MAX_H));
			IntegerProperty x = v[i];
			Ui.watch(() -> {
				double lit = x.get() / 100.0;
				for (int k = 0; k < in.length; k++) out[k] = shade(in[k], lit);
				img.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), out, 0, w);
			}, x);
			Label name = new Label(NAMES[i]);
			name.setStyle("-fx-text-fill: #c9cacc; -fx-font-size: 11px;");
			// 미니맵 이미지는 테두리 고리뿐이라, 무엇인지 알아보도록 아래에 모식 지도를 깐다
			Node tile = view;
			if (i == MINIMAP) {
				double d = view.getBoundsInLocal().getWidth();
				StackPane sp = new StackPane(map(d), view);
				sp.setMaxSize(d, d); // VBox가 늘려서 가운데로 밀지 않도록
				tile = sp;
			}
			g.add(new VBox(5, tile, name), i % 2, i / 2);
		}
		return Ui.closeup(g, 400);
	}

	/** 고리 아래에 까는 모식 지도: 어두운 땅, 밝은 지대, 길, 물, 가운데 플레이어 표시. 밝기 조절은 받지 않는다. d는 고리의 표시 지름. */
	private static Node map(double d) {
		double k = d / 64, c = d / 2; // 좌표는 64px 기준으로 적고 k로 맞춘다
		Circle ground = new Circle(c, c, d * 0.47, Color.web("#3d362e"));
		Polygon pale = new Polygon(34, 0, 64, 0, 64, 30, 52, 26, 47, 15, 38, 12);
		pale.setFill(Color.web("#8a7d6a"));
		Polygon water = new Polygon(5, 40, 11, 38, 13, 45, 7, 48);
		water.setFill(Color.web("#62676f"));
		Polyline road = new Polyline(0, 24, 14, 27, 24, 22, 32, 32, 44, 30, 53, 40, 64, 43);
		Polyline fork = new Polyline(32, 32, 27, 44, 33, 54, 30, 64);
		for (Polyline r : new Polyline[] { road, fork }) {
			r.setStroke(Color.web("#b3a791"));
			r.setStrokeWidth(1.7);
		}
		Circle me = new Circle(32, 32, 2.6, Color.web("#f2f2f0"));
		me.setStroke(Color.web("#e0a23a"));
		Group art = new Group(pale, water, road, fork, me);
		art.getTransforms().add(new Scale(k, k)); // 원점 기준으로 키운다
		art.setManaged(false);
		Pane p = new Pane(ground, art);
		p.setMinSize(d, d);
		p.setMaxSize(d, d);
		p.setClip(new Circle(c, c, d * 0.47));
		return p;
	}

	/** 이미지를 ARGB 픽셀 배열로 읽는다. 파일이 없으면 회색 단색으로 대신한다. */
	static int[][] load(String rel) {
		Path p = Ui.appPath(GFX + rel);
		if (Files.exists(p)) {
			Image img = new Image(p.toUri().toString());
			int w = (int) img.getWidth(), h = (int) img.getHeight();
			if (w > 0 && h > 0) {
				int[] px = new int[w * h];
				img.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), px, 0, w);
				return new int[][] { px, { w, h } };
			}
		}
		int[] px = new int[140 * 36];
		Arrays.fill(px, 0xFF8A8A8E);
		return new int[][] { px, { 140, 36 } };
	}

	/** borders의 9조각(tl t tr / l bg r / bl b br)으로 작은 창 하나를 합성한다. 가장자리 조각은 늘려서 채운다. */
	private static int[][] window() {
		int W = 150, H = 96;
		int[][] tl = load("borders/tl.png"), t = load("borders/t.png"), tr = load("borders/tr.png"),
				l = load("borders/l.png"), bg = load("borders/bg.png"), r = load("borders/r.png"),
				bl = load("borders/bl.png"), b = load("borders/b.png"), br = load("borders/br.png");
		int cw = tl[1][0], ch = tl[1][1]; // 모서리 크기
		int[] px = new int[W * H];
		for (int y = 0; y < H; y++)
			for (int x = 0; x < W; x++) {
				boolean left = x < cw, right = x >= W - cw, top = y < ch, bottom = y >= H - ch;
				int[][] s = top ? (left ? tl : right ? tr : t) : bottom ? (left ? bl : right ? br : b) : left ? l : right ? r : bg;
				int sx = right ? x - (W - cw) : left ? x : 0, sy = bottom ? y - (H - ch) : top ? y : y - ch;
				px[y * W + x] = s[0][Math.min(sy, s[1][1] - 1) * s[1][0] + Math.min(sx, s[1][0] - 1)];
			}
		return new int[][] { px, { W, H } };
	}

	/**
	 * ImageManagerV2.transform의 밝기 처리와 같은 공식(GIMP Hue-Saturation, 색상·채도 변화 없음).
	 * RGB → HSL로 바꿔 L만 조정한 뒤 되돌린다. lit은 -1.0 ~ 1.0, 알파는 그대로 둔다.
	 */
	static int shade(int argb, double lit) {
		double r = ((argb >> 16) & 0xFF) / 255.0, g = ((argb >> 8) & 0xFF) / 255.0, b = (argb & 0xFF) / 255.0;
		double max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b)), delta = max - min;
		double L = (max + min) / 2.0, H = 0.0, S = 0.0;
		if (delta > 1e-10) {
			S = Math.min(1.0, delta / (1.0 - Math.abs(2.0 * L - 1.0)));
			if (max == r) H = ((g - b) / delta + 6.0) % 6.0 / 6.0;
			else if (max == g) H = ((b - r) / delta + 2.0) / 6.0;
			else H = ((r - g) / delta + 4.0) / 6.0;
		}
		L = lit < 0.0 ? L * (lit + 1.0) : L + lit * (1.0 - L);

		double C = (1.0 - Math.abs(2.0 * L - 1.0)) * S, X = C * (1.0 - Math.abs((H * 6.0) % 2.0 - 1.0)), m = L - C / 2.0;
		double ro, go, bo;
		switch ((int) (H * 6.0) % 6) {
			case 0 -> { ro = C; go = X; bo = 0; }
			case 1 -> { ro = X; go = C; bo = 0; }
			case 2 -> { ro = 0; go = C; bo = X; }
			case 3 -> { ro = 0; go = X; bo = C; }
			case 4 -> { ro = X; go = 0; bo = C; }
			default -> { ro = C; go = 0; bo = X; }
		}
		return (argb & 0xFF000000) | (c255(ro + m) << 16) | (c255(go + m) << 8) | c255(bo + m);
	}

	private static int c255(double x) {
		return Math.max(0, Math.min(255, (int) Math.round(x * 255.0)));
	}

	@Override
	protected void commit(Settings s) {
		s.setSlot_bg_lightness(v[0].get());
		s.setCastbar_bg_lightness(v[1].get());
		s.setMainPortrait_bg_lightness(v[2].get());
		s.setFloatingPortrait_bg_lightness(v[3].get());
		s.setCsi_bg_lightness(v[4].get());
		s.setSoulshard_bg_lightness(v[5].get());
		s.setMinimap_bg_lightness(v[6].get());
		s.setWindows_bg_lightness(v[7].get());
	}
}

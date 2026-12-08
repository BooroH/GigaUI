package application.gui;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

import application.installer.Installer;
import application.setting.SettingManager;
import application.setting.Settings;
import application.util.FileManager;
import javafx.beans.property.ObjectProperty;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.text.Text;
import javafx.stage.FileChooser;
import javafx.util.Duration;

/**
 * 3단계: 빠른 프리셋, Advanced 설정, 프로필 가져오기/내보내기, Save.
 * Scale과 Theme은 현재 설정값을 프리셋과 대조해서 일치하는 항목(없으면 Custom)을 선택해 둔다.
 */
final class CustomView {
	private static final int TIP_W = 240; // 컬러 세트 미리보기 이미지의 원본 폭
	private static final String[] SCALES = { "100%", "110%", "120%", "130%", "140%", "150%", "160%", "Custom" };
	// 다크 모드 프리셋 밝기. 순서: 슬롯, 캐스트바, 메인 초상화, 플로팅 초상화, 미니맵, 콤보 시퀀서, 소울샤드, 창
	private static final int[] DARK = { -64, -63, -77, -77, -77, -66, -66, -67 };
	private static final String[][] COLOR_SETS = { // 코드, 이름, 미리보기 이미지, 툴팁
			{ "clr", "Clarity", "/preview/clarity.png", "Clean and crisp. For sharp gameplay." },
			{ "hyb", "Hyborian", "/preview/hyborian.png", "Calm and antique. For relaxing gameplay." },
			{ "ols", "Old School", "/preview/oldschool.png", "Rough and classic, if you're looking for the original vibe." } };

	private final WindowManager manager;
	private final Settings settings;
	private final ComboBox<String> scale = new ComboBox<>();
	private final ToggleGroup colors = new ToggleGroup();
	private final Label restart = Ui.label("Font size changes need a game restart", "hint");
	private ObjectProperty<String> theme;
	private boolean syncing; // true인 동안은 Scale/Theme 선택이 바뀌어도 프리셋을 덮어쓰지 않는다

	CustomView(WindowManager manager) {
		this.manager = manager;
		this.settings = manager.getSettings();
	}

	Parent view() {
		SettingManager.loadSettings(manager.getAoCDir());
		manager.pending.set(false); // 방금 디스크에서 읽은 상태

		Form f = new Form(false);
		f.section("Quick setup");
		scale.getItems().addAll(SCALES);
		scale.setValue(scaleOf()); // 핸들러를 달기 전에 넣어서 프리셋이 다시 로드되지 않게 한다
		restart.setVisible(false); // 유저가 프리셋을 직접 적용했을 때만 보인다
		f.custom("Scale", scale, scale.valueProperty()).hint("This will overwrite sizes set in Advanced settings");
		scale.setOnAction(e -> applyScale());

		theme = f.pick("Theme", themeOf(), new String[] { "Giga", "Dark", "Custom" }).value;
		theme.addListener((o, a, v) -> applyTheme(v));

		f.custom("Color set", colorSet(), colors.selectedToggleProperty());
		f.note("Hover a color set to preview it.");

		HBox top = new HBox(8, Ui.header("GigaUI  /  Step 3 of 3", "Customize", null), Ui.spacer(),
				Ui.button("Import…", "link", this::importProfile), Ui.button("Export…", "link", this::exportProfile));
		top.setAlignment(Pos.TOP_LEFT);

		VBox body = new VBox(18, top, f.node(), restart);
		body.setPadding(new Insets(28, 28, 12, 28));
		ScrollPane scroll = new ScrollPane(body);
		scroll.setFitToWidth(true);

		Label unsaved = Ui.label("● Unsaved changes", "badge");
		unsaved.visibleProperty().bind(manager.pending);
		Node footer = Ui.footer(Ui.button("Advanced Settings…", null,
				() -> manager.openAdvanced(this::sync)), // Advanced에서 값이 바뀌었으니 Scale/Theme을 다시 대조
				unsaved, Ui.button("Back", null, manager::showInstallType), Ui.primary("Save", this::save));
		return new BorderPane(scroll, null, null, footer, null);
	}

	private HBox colorSet() {
		Ui.sticky(colors);
		HBox seg = new HBox();
		seg.getStyleClass().add("segmented");
		seg.setMaxWidth(HBox.USE_PREF_SIZE);
		for (String[] c : COLOR_SETS) {
			ToggleButton b = new ToggleButton(c[1]);
			b.setUserData(c[0]);
			b.setToggleGroup(colors);
			// 미리보기 카드: 테두리를 두른 이미지 아래에 이름과 설명
			// 설명은 줄바꿈 Label 대신 폭을 고정한 Text로 쓴다. 툴팁 안에 줄바꿈 Label을 넣으면 높이가 몇 배로 잘못 계산된다.
			Text desc = new Text(c[3]);
			desc.getStyleClass().add("tip-text");
			desc.setWrappingWidth(TIP_W - 4);
			StackPane frame = new StackPane(new ImageView(new Image(CustomView.class.getResourceAsStream(c[2])))); // 원본 크기 그대로(확대하면 뭉개진다)
			frame.getStyleClass().add("tip-frame");
			VBox card = new VBox(3, frame, Ui.label(c[1], "tip-title"), desc);
			VBox.setMargin(frame, new Insets(0, 0, 5, 0));
			VBox.setMargin(desc, new Insets(0, 2, 0, 2));
			Tooltip tip = new Tooltip();
			tip.setGraphic(card);
			tip.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
			tip.getStyleClass().add("preview-tip");
			tip.setShowDelay(Duration.millis(250));
			tip.setHideDelay(Duration.ZERO);
			tip.setShowDuration(Duration.INDEFINITE);
			b.setTooltip(tip);
			seg.getChildren().add(b);
		}
		selectColorSet();
		colors.selectedToggleProperty().addListener((o, a, n) -> { if (a != null && n != null) manager.pending.set(true); });
		return seg;
	}

	private void selectColorSet() {
		colors.getToggles().stream().filter(t -> t.getUserData().equals(settings.getColorSet())).findFirst()
				.ifPresent(t -> t.setSelected(true));
	}

	private void applyScale() {
		String v = scale.getValue();
		if (syncing || v == null || v.equals("Custom")) return;
		// loadProfile은 필수 항목(slot_size, top_buff_size, csi_size)을 모두 읽었을 때만 true를 돌려준다.
		if (SettingManager.loadProfile(Ui.appPath("profile/" + v.replace("%", "") + ".txt").toFile())) {
			manager.pending.set(true);
			restart.setVisible(!v.equals("100%"));
		}
		sync(); // 실패했더라도 선택 표시는 실제 설정값과 다시 맞춘다
	}

	/** 현재 밝기 값 8개. DARK와 같은 순서. */
	private int[] lightness() {
		Settings s = settings;
		return new int[] { s.getSlot_bg_lightness(), s.getCastbar_bg_lightness(), s.getMainPortrait_bg_lightness(),
				s.getFloatingPortrait_bg_lightness(), s.getMinimap_bg_lightness(), s.getCsi_bg_lightness(),
				s.getSoulshard_bg_lightness(), s.getWindows_bg_lightness() };
	}

	/** 프리셋과 정확히 일치하면 Dark, 전부 0이면 Giga, 그 밖은 Custom. */
	private String themeOf() {
		int[] v = lightness();
		if (Arrays.equals(v, DARK)) return "Dark";
		for (int x : v) if (x != 0) return "Custom";
		return "Giga";
	}

	/**
	 * 현재 설정이 profile/100~160.txt 중 하나의 모든 항목과 일치하면 그 이름, 하나라도 다르면 Custom.
	 * 현재 값은 saveProfile이 쓰는 형식 그대로 임시 파일로 뽑아 키=값으로 비교한다.
	 */
	private String scaleOf() {
		try {
			Path tmp = Files.createTempFile("gigaui", ".txt");
			SettingManager.saveProfile(tmp.toFile());
			Map<String, String> cur = read(tmp);
			Files.delete(tmp);
			next: for (int i = 0; i < SCALES.length - 1; i++) {
				Map<String, String> preset = read(Ui.appPath("profile/" + SCALES[i].replace("%", "") + ".txt"));
				if (preset.isEmpty()) continue;
				for (Map.Entry<String, String> e : preset.entrySet())
					if (!same(cur.get(e.getKey()), e.getValue())) continue next;
				return SCALES[i];
			}
		} catch (Exception e) {
			e.printStackTrace();
		}
		return "Custom";
	}

	private static Map<String, String> read(Path file) throws IOException {
		Map<String, String> m = new HashMap<>();
		for (String line : Files.readAllLines(file)) {
			int i = line.indexOf('=');
			if (i > 0) m.put(line.substring(0, i).trim(), line.substring(i + 1).trim());
		}
		return m;
	}

	/** 문자열이 같거나, 숫자로 읽었을 때 같으면 일치(0.5와 0.50 같은 표기 차이 흡수). */
	private static boolean same(String a, String b) {
		if (a == null) return false;
		if (a.equals(b)) return true;
		try {
			return Double.parseDouble(a) == Double.parseDouble(b);
		} catch (NumberFormatException e) {
			return false;
		}
	}

	/** 설정값이 바뀐 뒤(Advanced의 Done, 프로필/프리셋 불러오기) Scale과 Theme 표시만 맞춘다. 값은 건드리지 않는다. */
	private void sync() {
		syncing = true;
		scale.setValue(scaleOf());
		theme.set(themeOf());
		syncing = false;
	}

	/** 유저가 Giga/Dark를 고르면 프리셋을 적용한다. Custom은 현재 값을 그대로 둔다. */
	private void applyTheme(String v) {
		if (syncing || v == null || v.equals("Custom")) return;
		boolean dark = v.equals("Dark");
		Settings s = settings;
		s.setSlot_bg_lightness(dark ? DARK[0] : 0);
		s.setCastbar_bg_lightness(dark ? DARK[1] : 0);
		s.setMainPortrait_bg_lightness(dark ? DARK[2] : 0);
		s.setFloatingPortrait_bg_lightness(dark ? DARK[3] : 0);
		s.setMinimap_bg_lightness(dark ? DARK[4] : 0);
		s.setCsi_bg_lightness(dark ? DARK[5] : 0);
		s.setSoulshard_bg_lightness(dark ? DARK[6] : 0);
		s.setWindows_bg_lightness(dark ? DARK[7] : 0);
		manager.pending.set(true);
	}

	/** 저장이나 설치가 어느 파일에서 막혔는지를 오류 문구 뒤에 붙일 한 줄. 알 수 없으면 빈 문자열 */
	static String failedAt() {
		String at = FileManager.failure();
		return at == null ? "" : "\n\nFailed at: " + at;
	}

	private void save() {
		if (colors.getSelectedToggle() != null) settings.setColorSet((String) colors.getSelectedToggle().getUserData());
		Ui.busy(manager.host(), "Applying your settings…", () -> Installer.runEditor(manager.getAoCDir()), ok -> {
			if (ok) {
				manager.pending.set(false);
				Ui.info(manager.stage(), "Saved", "Your settings were written to the game folder.");
			} else {
				Ui.error(manager.stage(), "Save failed", "The settings couldn't be written. Check that the game isn't running and try again." + failedAt());
			}
		});
	}

	private FileChooser profileChooser(String title) {
		FileChooser fc = new FileChooser();
		fc.setTitle(title);
		fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("GigaUI profile (*.txt)", "*.txt"));
		File dir = Ui.appPath("profile").toFile(); // 앱 옆의 profile 폴더에서 시작
		if (dir.isDirectory()) fc.setInitialDirectory(dir);
		return fc;
	}

	private void importProfile() {
		File file = profileChooser("Import Profile").showOpenDialog(manager.stage());
		if (file == null) return;
		if (SettingManager.loadProfile(file)) {
			selectColorSet();
			sync();
			manager.pending.set(true);
			Ui.info(manager.stage(), "Profile imported", "Click Save to apply it to the game.");
		} else {
			Ui.error(manager.stage(), "Can't read profile", "This file isn't a GigaUI profile.");
		}
	}

	private void exportProfile() {
		FileChooser fc = profileChooser("Export Profile");
		fc.setInitialFileName("profile.txt");
		File file = fc.showSaveDialog(manager.stage());
		if (file == null) return;
		SettingManager.saveProfile(file);
		Ui.info(manager.stage(), "Profile exported", "Saved to " + file.getName() + ".");
	}
}

package application.gui;

import java.io.InputStream;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Predicate;
import java.util.stream.Stream;

import application.setting.EmoteLayout;
import application.setting.EmoteLayout.Block;
import application.setting.EmoteLayout.Item;
import application.setting.EmoteLayout.Section;
import application.setting.Settings;
import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.css.PseudoClass;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Button;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.stage.Popup;
import javafx.util.Duration;

/**
 * 이모트 패널 편집기. 패널은 정해진 순서로 쌓이는 블록(이모트 목록, 슬롯, 설정 버튼, 실행 버튼)으로 이뤄진다.
 * 유저는 폭과 슬롯 크기·행 수를 정하고, 기능은 보관함에서 끌어다 놓아 켜고 끌어서 순서를 바꾼다.
 * 화면은 {@link EmoteLayout} 하나만 보고 그리므로, 배치 규칙을 바꿀 때는 모델만 고치면 된다.
 */
final class EmotePanelPage extends Page {
	private static final PseudoClass OVER = PseudoClass.getPseudoClass("over");
	// 유저에게 보여줄 선택 범위. 엔진(EmoteLayout)의 한도보다 좁고, 화면을 어떻게 보여줄지의 결정이라 여기서 정한다.
	// 최소 3칸: 그보다 좁으면 이모트 목록의 글자가 잘린다. 이름은 글자 버튼 한 칸에 어울리는 길이까지만.
	private static final int MIN_COLS = 3, MAX_COLS = 10, MAX_ROWS = 4, MAX_LABEL = 10, MAX_CMD = 100, MAX_CUSTOM = 12;
	private static final int MAX_TITLES = 4; // user-made groups, besides the built-in "Custom" one
	private static final String[] KINDS = { "Options", "Addons", "Custom" }; // one tab each, in the order the window stacks them
	private static final Duration HINT_DELAY = Duration.millis(400); // how long the pointer rests on a group title before the "Click to rename" tooltip shows
	private static final int VOLUME_STEP = 10; // Volume 버튼의 값을 고르는 단위(%)
	// 아직 배포하지 않는 기능: 보관함에 잠긴 모습으로만 보이고 켤 수 없다. id → { 제목, 소개 }
	private static final Map<String, String[]> SOON = Map.of("simulator",
			new String[] { "Rotation Simulator", "Plan a combo rotation and estimate its damage from your character's stats." });
	// Announced only: not in the catalog yet, so nothing can turn them on. Shown locked at the end of the Addons shelf. { id, label, title, description }
	private static final String[][] UPCOMING = { { "overhead_debuff", "Overhead Debuff", "Overhead Debuff", "Track the debuffs on enemies or players right above their heads." } };
	// Released features worth a preview: hovering their chip shows the same card. id → { title, description }
	private static final Map<String, String[]> INFO = Map.of("analyzer",
			new String[] { "GigaUI Analyzer", "In-game DPS parser. No external app needed." });
	private static final double SOON_TIP_W = 240, SOON_IMG_W = 420; // 소개 카드의 폭: 글만 있을 때, 이미지가 있을 때의 최대
	private EmoteLayout layout;
	private Observable[] all;  // 저장되는 값의 모든 변화 지점: 변경 추적에 쓴다
	private Observable[] look; // 위의 것 + 글자 크기: 화면 갱신에 쓴다(글자 크기는 Font 페이지의 값이라 이 페이지의 변경이 아니다)

	EmotePanelPage() {
		super("Other", "Emote Window");
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		layout = EmoteLayout.decode(s.getEmoteViewLayout());
		layout.custom.removeIf(i -> !layout.items.contains(i.id())); // custom buttons and groups exist only while they are on the window: there is no shelf for them
		all = new Observable[] { layout.list, layout.cols, layout.slotRows, layout.slot, layout.items, layout.custom, layout.volume, layout.customTitle };
		for (Observable o : all) o.addListener(x -> f.dirty.set(true));
		layout.text.bind(hud.textSize);
		look = Arrays.copyOf(all, all.length + 1);
		look[all.length] = layout.text;

		f.section("Slot");
		// 폭은 슬롯 칸 단위로 움직인다: 슬롯이 항상 폭에 딱 맞는다. 표시는 실제 칸 수와 그때의 픽셀 폭
		layout.cols.bindBidirectional(f.slider("Window width", MIN_COLS, MAX_COLS, layout.cols.get(), 1,
				v -> layout.effCols() + " slots  ·  " + layout.width() + " px", look).hint("Grows one slot at a time")
				.hintIf("Widened to fit the longest button", Bindings.createBooleanBinding(() -> layout.effCols() > layout.cols.get(), look)).value);
		f.pick("Slot size", layout.slot.get(), new Integer[] { EmoteLayout.AUTO, EmoteLayout.SMALL, EmoteLayout.LARGE }, "Auto", "Small", "Large").value
				.addListener((o, was, now) -> layout.slot.set(now));
		layout.slotRows.bindBidirectional(f.slider("Slot rows", 0, MAX_ROWS, layout.slotRows.get(), 1, "")
				.hint("0 hides the slots").value);
		layout.list.bindBidirectional(f.toggle("Show emote list", layout.list.get()).value);

		// One tab per kind: each lists only its own functions, so options, addons and custom buttons never mix
		for (int k = 0; k < KINDS.length; k++) {
			f.tab(KINDS[k]);
			if (k == 2) f.raw(groups()).raw(addGroup()); // custom buttons sit in groups instead of one shelf
			else f.raw(shelf("On the window", true, k));
			if (k == 2) f.raw(customEditor());
			else f.raw(shelf("Available", false, k));
			f.note(k == 2 ? "Drag a button into another group, or onto another button to move it there. Click a group's title to rename it, × to delete. A group with no buttons is not shown in game."
					: "Drag up to turn on, onto another to move it there, or back down to turn off.");
		}
	}

	// ─────────────────────────── 기능 ───────────────────────────

	/** Which tab an item belongs to: an index into {@link #KINDS}. Titles count as custom. */
	private static int kind(Item it) {
		return it.option() ? 0 : it.addon() ? 1 : 2;
	}

	/**
	 * 기능 칩이 놓이는 영역. {@code active}면 켜진 기능(끌어서 순서 변경), 아니면 보관함(꺼진 기능).
	 * 영역 자체도 놓는 곳이다: 켜진 쪽에 놓으면 맨 뒤에 추가되고, 보관함에 놓으면 꺼진다.
	 * It shows and accepts only the items of {@code kind}.
	 */
	private Node shelf(String title, boolean active, int kind) {
		FlowPane chips = new FlowPane(4, 4);
		chips.setMinHeight(30);
		Ui.watch(() -> {
			chips.getChildren().clear();
			for (Item it : active ? layout.items.stream().map(layout::item).toList()
					: Stream.concat(EmoteLayout.CATALOG.stream().map(i -> layout.item(i.id())), layout.custom.stream()).toList())
				if (kind(it) == kind && layout.items.contains(it.id()) == active) chips.getChildren().add(chip(it, active));
			if (!active && kind == 1) for (String[] u : UPCOMING) chips.getChildren().add(soonChip(u[0], u[1], u[2], u[3]));
		}, layout.items, layout.custom, layout.volume);
		VBox area = new VBox(6, Ui.label(title.toUpperCase(), "section-caption"), chips);
		area.getStyleClass().add("emote-area");
		dropTarget(area, d -> layout.item(d) != null && kind(layout.item(d)) == kind && layout.items.contains(d) != active,
				active ? d -> place(d, null) : layout.items::remove);
		return area;
	}

	/**
	 * The custom buttons on the window, one drop area per group: "Custom" first (buttons before any title), then one per title.
	 * The model stays a flat list: a group is just the run of buttons after its title, so dropping into an area moves the button to the end of that run.
	 */
	private Node groups() {
		VBox box = new VBox();
		Ui.watch(() -> {
			box.getChildren().clear();
			FlowPane chips = group(box, null, layout.customTitle.get());
			for (String id : layout.items) {
				Item it = layout.item(id);
				if (it.title()) chips = group(box, id, it.label());
				else if (it.custom()) chips.getChildren().add(chip(it, true));
			}
		}, layout.items, layout.custom, layout.customTitle);
		return box;
	}

	/** Adds one group area to {@code box} and returns the pane its chips go into. {@code titleId} null: the built-in group, which cannot be deleted. Clicking a heading renames it. */
	private FlowPane group(VBox box, String titleId, String title) {
		FlowPane chips = new FlowPane(4, 4);
		chips.setMinHeight(30);
		Label name = Ui.label(title, "section-caption");
		Node pencil = Ui.editMark();
		HBox handle = new HBox(6, name, pencil);
		pencil.visibleProperty().bind(handle.hoverProperty()); // shows the moment the pointer is on the title; hidden it is still laid out, so nothing moves
		handle.getStyleClass().add("group-title");
		handle.setAlignment(Pos.CENTER_LEFT);
		Tooltip tip = new Tooltip("Click to rename");
		tip.setShowDelay(HINT_DELAY);
		Tooltip.install(handle, tip);
		HBox head = new HBox(8, handle);
		head.setAlignment(Pos.CENTER_LEFT);
		handle.setOnMouseClicked(e -> rename(head, handle, name.getText(), titleId));
		if (titleId != null) { // ×: the group goes, its buttons join the group above
			Label x = Ui.label("×", "hint");
			x.setOnMouseClicked(e -> deleteCustom(titleId));
			Tooltip.install(x, new Tooltip("Remove this group. Its buttons move to the group above."));
			head.getChildren().add(x);
		}
		VBox area = new VBox(6, head, chips);
		area.getStyleClass().add("emote-area");
		dropTarget(area, d -> layout.item(d) != null && layout.item(d).custom() && !layout.item(d).title(), d -> {
			layout.items.remove(d);
			int i = titleId == null ? 0 : layout.items.indexOf(titleId) + 1;
			while (i < layout.items.size() && !layout.item(layout.items.get(i)).title()) i++; // the end of this group's run
			layout.items.add(i, d);
		});
		box.getChildren().add(area);
		return chips;
	}

	/** Swaps a group's heading for a text field. Enter or clicking away applies the new name; Esc, an empty or an unchanged name keeps the old one. */
	private void rename(HBox head, Node handle, String old, String titleId) {
		TextField f = new TextField(old);
		f.setPrefColumnCount(10);
		f.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().length() > MAX_LABEL ? null : c));
		boolean[] done = { false }; // applying rebuilds the areas, which takes the focus away and would apply again
		Runnable apply = () -> {
			if (done[0]) return;
			done[0] = true;
			String t = f.getText().strip();
			if (t.isEmpty() || t.equals(old)) head.getChildren().set(0, handle);
			else if (titleId == null) layout.customTitle.set(t);
			else layout.custom.replaceAll(i -> i.id().equals(titleId) ? new Item(titleId, t, "") : i);
		};
		f.setOnAction(e -> apply.run());
		f.focusedProperty().addListener((o, was, now) -> { if (!now) apply.run(); });
		f.setOnKeyPressed(e -> {
			if (e.getCode() != KeyCode.ESCAPE || done[0]) return;
			done[0] = true;
			head.getChildren().set(0, handle);
		});
		head.getChildren().set(0, f);
		f.requestFocus();
		f.selectAll();
	}

	/** "+ Add group": opens a title field in its place. A group is made only when a title is entered; Esc or leaving the field empty closes it. */
	private Node addGroup() {
		Button open = new Button("+ Add group");
		TextField title = new TextField();
		title.setPromptText("Group title");
		title.setPrefColumnCount(10);
		title.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().length() > MAX_LABEL ? null : c));
		Button ok = new Button("Add");
		HBox entry = new HBox(6, title, ok);
		entry.managedProperty().bind(entry.visibleProperty());
		open.managedProperty().bind(open.visibleProperty());
		open.visibleProperty().bind(entry.visibleProperty().not());
		entry.setVisible(false);
		Runnable close = () -> {
			title.clear();
			entry.setVisible(false);
		};
		open.setOnAction(e -> {
			entry.setVisible(true);
			title.requestFocus();
		});
		open.disableProperty().bind(Bindings.createBooleanBinding(() -> count(true) >= MAX_TITLES, layout.custom));
		ok.disableProperty().bind(title.textProperty().isEmpty());
		ok.setOnAction(e -> { if (addTitle(title.getText())) close.run(); });
		title.setOnAction(e -> ok.fire());
		title.setOnKeyPressed(e -> { if (e.getCode() == KeyCode.ESCAPE) close.run(); });
		title.focusedProperty().addListener((o, was, now) -> { if (!now && title.getText().isBlank()) close.run(); });
		HBox row = new HBox(open, entry);
		row.setPadding(new Insets(0, 14, 4, 14)); // lines up with the areas above
		return row;
	}

	/** One function chip. {@code active}: it is on the window, so other chips can be dropped onto it to take its place. */
	private Node chip(Item it, boolean active) {
		String[] soon = active ? null : SOON.get(it.id());
		if (soon != null) return soonChip(it.id(), it.label(), soon[0], soon[1]); // 아직 배포 전: 켤 수 없고 소개만 보여준다
		Label chip = new Label(it.option() ? it.label() + ":  " + String.join(" / ", it.choices()) : it.label());
		chip.getStyleClass().add("emote-chip");
		String[] info = INFO.get(it.id());
		if (info != null) Tooltip.install(chip, previewTip(it.id(), info[0], info[1]));
		if (it.custom()) { // 사용자 정의 버튼: 명령을 툴팁으로 보여주고, ×로 완전히 지운다
			Tooltip.install(chip, new Tooltip("/" + it.cmd()));
			Label x = Ui.label("×", "hint");
			x.setOnMouseClicked(e -> deleteCustom(it.id()));
			chip.setGraphic(x);
			chip.setContentDisplay(ContentDisplay.RIGHT);
			chip.setGraphicTextGap(8);
		}
		if (it.id().equals(EmoteLayout.VOLUME)) { // 누르면 값을 고치는 창이 뜬다 (끌었을 때는 뜨지 않는다)
			Tooltip.install(chip, new Tooltip("Click to set the values"));
			chip.setOnMouseClicked(e -> { if (e.isStillSincePress()) volumePopup(chip); });
		}
		chip.setOnDragDetected(e -> {
			startDrag(chip, it.id());
			e.consume();
		});
		if (active) dropTarget(chip, d -> layout.item(d) != null && kind(layout.item(d)) == kind(it) && !layout.item(d).title() && !d.equals(it.id()), d -> place(d, it.id()));
		return chip;
	}

	/**
	 * 배포 전 기능의 칩. 끌 수 없고, 올리거나 누르면 소개 카드가 뜬다.
	 * 카드의 이미지는 /preview/id.png 를 쓰고, 파일이 없으면 글만 보여준다.
	 */
	private static Node soonChip(String id, String label, String title, String text) {
		Label chip = new Label(label, Ui.label("SOON", "badge"));
		chip.getStyleClass().addAll("emote-chip", "soon");
		chip.setContentDisplay(ContentDisplay.RIGHT);
		chip.setGraphicTextGap(8);

		Tooltip tip = previewTip(id, title + "  ·  Coming soon", text);
		Tooltip.install(chip, tip);
		// 누르면 기다리지 않고 바로 띄운다. 직접 띄운 것은 툴팁이 스스로 닫지 않으므로 벗어날 때 닫는다
		chip.setOnMouseClicked(e -> {
			Bounds b = chip.localToScreen(chip.getBoundsInLocal());
			tip.show(chip, b.getMinX(), b.getMaxY() + 4);
		});
		chip.setOnMouseExited(e -> tip.hide());
		return chip;
	}

	/** The hover card of a feature: its picture (/preview/id.png, left out when there is none), a title and a description. */
	private static Tooltip previewTip(String id, String title, String text) {
		// 설명은 폭을 고정한 Text로 쓴다 (툴팁 안의 줄바꿈 Label은 높이가 잘못 계산된다)
		Text desc = new Text(text);
		desc.getStyleClass().add("tip-text");
		VBox card = new VBox(3, Ui.label(title, "tip-title"), desc);
		double w = SOON_TIP_W;
		InputStream in = EmotePanelPage.class.getResourceAsStream("/preview/" + id + ".png");
		if (in != null) {
			Image img = new Image(in);
			ImageView view = new ImageView(img);
			w = Math.min(img.getWidth(), SOON_IMG_W); // 넓은 이미지만 줄인다 (키우면 뭉개진다)
			view.setFitWidth(w);
			view.setPreserveRatio(true);
			view.setSmooth(true);
			StackPane frame = new StackPane(view);
			frame.getStyleClass().add("tip-frame");
			VBox.setMargin(frame, new Insets(0, 0, 5, 0));
			card.getChildren().add(0, frame);
		}
		desc.setWrappingWidth(w - 4);

		Tooltip tip = new Tooltip();
		tip.setGraphic(card);
		tip.setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
		tip.getStyleClass().add("preview-tip");
		tip.setShowDelay(Duration.millis(250));
		tip.setHideDelay(Duration.ZERO);
		tip.setShowDuration(Duration.INDEFINITE);
		return tip;
	}

	/**
	 * Volume 칩을 누르면 그 아래에 뜨는 작은 창: 값 셋을 −/+로 고친다. 바깥을 누르면 닫힌다.
	 * 각 값은 왼쪽 값보다 작아지거나 오른쪽 값보다 커질 수 없다: 창의 자리와 패널의 버튼 순서가 항상 같다.
	 */
	private void volumePopup(Node chip) {
		int[] v = { layout.volume.get(0), layout.volume.get(1), layout.volume.get(2) };
		HBox row = new HBox(14);
		for (int i = 0; i < 3; i++) {
			int k = i;
			Label val = Ui.label(v[k] + "%", "volume-value");
			IntConsumer step = d -> {
				v[k] = Math.max(k == 0 ? 0 : v[k - 1], Math.min(k == 2 ? 100 : v[k + 1], v[k] + d)); // 양옆 값이 한계
				val.setText(v[k] + "%");
				layout.volume(v[0], v[1], v[2]);
			};
			HBox one = new HBox(4, Ui.button("−", "mini", () -> step.accept(-VOLUME_STEP)), val, Ui.button("+", "mini", () -> step.accept(VOLUME_STEP)));
			one.setAlignment(Pos.CENTER);
			row.getChildren().add(one);
		}
		VBox box = new VBox(8, Ui.label("VOLUME BUTTONS", "section-caption"), row);
		box.getStyleClass().addAll("root", "volume-pop"); // root: 팝업은 창이 따로라 색 변수(-gg-*)를 여기서 다시 물려준다
		Popup pop = new Popup();
		pop.setAutoHide(true);
		pop.getContent().add(box);
		// 창을 기준으로 띄운다: 값이 바뀌면 칩이 새로 만들어지므로 칩에 붙이면 안 된다
		Bounds b = chip.localToScreen(chip.getBoundsInLocal());
		pop.show(chip.getScene().getWindow(), b.getMinX(), b.getMaxY() + 4);
	}

	/** 사용자 정의 버튼을 만드는 한 줄: 이름, 채팅 명령, Add. 만든 버튼은 바로 패널에 켜진다 (the last group). */
	private Node customEditor() {
		TextField name = new TextField(), cmd = new TextField();
		name.setPromptText("Name");
		name.setPrefColumnCount(8);
		cmd.setPromptText("/kneel");
		HBox.setHgrow(cmd, Priority.ALWAYS);
		// 한도를 넘는 입력은 받지 않는다: 유저가 넣는 순간에 한도를 알 수 있다
		name.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().length() > MAX_LABEL ? null : c));
		cmd.setTextFormatter(new TextFormatter<String>(c -> c.getControlNewText().length() > MAX_CMD ? null : c));
		Button add = Ui.button("Add", null, () -> {
			if (addCustom(name.getText(), cmd.getText())) {
				name.clear();
				cmd.clear();
				name.requestFocus();
			}
		});
		add.disableProperty().bind(name.textProperty().isEmpty().or(cmd.textProperty().isEmpty())
				.or(Bindings.createBooleanBinding(() -> count(false) >= MAX_CUSTOM, layout.custom)));
		cmd.setOnAction(e -> add.fire()); // 명령 칸에서 Enter
		VBox area = new VBox(6, Ui.label("NEW BUTTON", "section-caption"), new HBox(6, name, cmd, add), Ui.label("Runs a chat command when clicked.", "hint"));
		area.getStyleClass().add("emote-area");
		return area;
	}

	// ─────────────────────────── 편집 동작 ───────────────────────────

	/**
	 * 사용자 정의 버튼을 만들어 패널에 켠다. 앞뒤 공백과 명령 앞의 '/'는 뗀다(cmd_name은 '/' 없이 받는다).
	 * 둘 중 하나가 비었거나 개수 한도에 닿았으면 아무것도 하지 않고 false를 돌려준다.
	 */
	private boolean addCustom(String label, String cmd) {
		label = label.strip();
		cmd = cmd.strip().replaceFirst("^/+", "").strip();
		if (label.isEmpty() || cmd.isEmpty() || count(false) >= MAX_CUSTOM) return false;
		int n = 1;
		while (layout.item("c" + n) != null) n++; // id는 "c숫자", 비어 있는 가장 작은 번호
		layout.custom.add(new Item("c" + n, label, cmd));
		layout.items.add("c" + n);
		return true;
	}

	/** Adds a group to the end of the window: a title item, which the buttons dropped after it belong to. Does nothing and returns false when the name is blank or the limit is reached. */
	private boolean addTitle(String label) {
		label = label.strip();
		if (label.isEmpty() || count(true) >= MAX_TITLES) return false;
		int n = 1;
		while (layout.item("t" + n) != null) n++;
		layout.custom.add(new Item("t" + n, label, ""));
		layout.items.add("t" + n);
		return true;
	}

	/** How many titles ({@code true}) or custom buttons ({@code false}) exist, on the window or not. */
	private int count(boolean titles) {
		int n = 0;
		for (Item it : layout.custom) if (it.title() == titles) n++;
		return n;
	}

	/** 사용자 정의 버튼을 완전히 지운다(보관함에도 남지 않는다). */
	private void deleteCustom(String id) {
		layout.items.remove(id);
		layout.custom.removeIf(i -> i.id().equals(id));
	}

	/**
	 * Puts {@code id} where {@code onto} is; {@code onto} and everything between shift one step toward the place {@code id} left.
	 * (A move, not a swap: a swap would carry {@code onto} out of its group.) From the shelf, {@code id} is inserted before {@code onto}.
	 * {@code onto} null appends.
	 */
	private void place(String id, String onto) {
		int from = layout.items.indexOf(id), to = onto == null ? -1 : layout.items.indexOf(onto);
		if (from >= 0 && to >= 0) {
			if (from == to) return;
			layout.items.remove(from);
			layout.items.add(to, id);
		} else if (from < 0) {
			if (to < 0) layout.items.add(id);
			else layout.items.add(to, id);
		}
	}

	// ─────────────────────────── 끌어다 놓기 ───────────────────────────

	/** 끌기 시작: {@code data}를 클립보드에 싣고, 끌리는 동안 그 노드의 모습을 커서에 붙인다. */
	private static void startDrag(Node source, String data) {
		Dragboard db = source.startDragAndDrop(TransferMode.MOVE);
		ClipboardContent content = new ClipboardContent();
		content.putString(data);
		db.setContent(content);
		SnapshotParameters sp = new SnapshotParameters();
		sp.setFill(Color.TRANSPARENT);
		db.setDragView(source.snapshot(sp, null));
	}

	/** {@code target}을 놓는 곳으로 만든다. {@code accepts}가 받아들인 것만 놓을 수 있고, 놓이면 {@code onDrop}에 넘긴다. */
	private static void dropTarget(Region target, Predicate<String> accepts, Consumer<String> onDrop) {
		Predicate<Dragboard> ok = db -> db.hasString() && accepts.test(db.getString());
		target.setOnDragOver(e -> {
			if (ok.test(e.getDragboard())) {
				e.acceptTransferModes(TransferMode.MOVE);
				e.consume(); // 받아들일 때만 소비해서, 칩이 거절한 것은 바깥 영역이 받을 수 있게 한다
			}
		});
		target.setOnDragEntered(e -> { if (ok.test(e.getDragboard())) target.pseudoClassStateChanged(OVER, true); });
		target.setOnDragExited(e -> target.pseudoClassStateChanged(OVER, false));
		target.setOnDragDropped(e -> {
			if (!ok.test(e.getDragboard())) return;
			onDrop.accept(e.getDragboard().getString());
			e.setDropCompleted(true);
			e.consume();
		});
	}

	// ─────────────────────────── 프리뷰 ───────────────────────────

	private static final double PAD = 8, LINE = 22; // LINE: 드롭다운의 높이. 게임 기본 이미지라 글자가 커져도 그대로다

	/** 게임에서 보일 패널의 모식도. 블록을 정해진 순서대로, 내용이 있는 것만 위에서부터 쌓는다. 글자는 Text size를 따라 커진다. */
	@Override
	protected Node preview(Hud hud) {
		Pane p = new Pane();
		Ui.watch(() -> {
			p.getChildren().clear();
			int ts = layout.text.get(), cols = layout.effCols();
			double slot = layout.slotPx(), w = cols * slot, bs = layout.btnSize(), ns = layout.nameSize(), row = bs + 12, y = 26 + ts; // row: 게임 실측, 글자 14px에서 줄 간격 26px
			p.getChildren().addAll(text("Emotes", "GG Bold", 13 + ts, "#dcdcda", PAD, 17 + ts * 0.8),
					text("×", "GG Medium", 14, "#a9acb1", PAD + w - 10, 17 + ts * 0.4));
			for (Block b : Block.values()) {
				if (!layout.shows(b)) continue;
				switch (b) {
					case LIST -> { // 이모트 목록: 드롭다운 한 줄. 상자는 그대로고 글자만 커진다
						p.getChildren().addAll(Ui.rect(PAD, y, w, LINE, Color.web("#0f1113")),
								text("Afraid", "GG Medium", 12 + ts, "#a9acb1", PAD + 6, y + 15 + ts * 0.35), text("▾", "GG Medium", 12, "#e0a23a", PAD + w - 16, y + 15));
						y += LINE + 6;
					}
					case SLOTS -> { // 게임의 슬롯 프레임처럼: 바닥 없이 가는 회색 선, 살짝 둥근 모서리
						for (int r = 0; r < layout.slotRows.get(); r++)
							for (int c = 0; c < cols; c++) {
								Rectangle f = Ui.rect(PAD + c * slot + 1.5, y + r * slot + 1.5, slot - 3, slot - 3, Color.TRANSPARENT);
								f.setStroke(Color.web("#5d6066"));
								f.setArcWidth(7);
								f.setArcHeight(7);
								p.getChildren().add(f);
							}
						y += layout.slotRows.get() * slot + 6;
					}
					case ACTIONS -> { // 글자 버튼: 줄을 같은 폭의 칸으로 나누고 칸 가운데에 놓는다. 게임에서는 칸 전체가 클릭 영역이다
						int perRow = layout.perRow();
						for (Section s : layout.sections()) { // a centered title line (measured in game: about 17 px), then that group's buttons
							Text head = text(s.title(), EmoteLayout.NAME_FONT, ns, "#8d9096", 0, y + ns + 1);
							head.setX(PAD + (w - head.getLayoutBounds().getWidth()) / 2);
							p.getChildren().add(head);
							y += ns + 4;
							List<Item> acts = s.buttons();
							int n = acts.size();
							for (int k = 0; k < n; k++) {
								int r = k / perRow, inRow = Math.min(perRow, n - r * perRow); // 마지막 줄은 남은 개수로 나눠서 한쪽으로 쏠리지 않게
								double cw = w / inRow;
								Text t = text(acts.get(k).label(), EmoteLayout.BTN_FONT, bs, "#dcdcda", 0, y + r * row + bs + 4);
								t.setX(PAD + (k % perRow) * cw + (cw - t.getLayoutBounds().getWidth()) / 2);
								p.getChildren().add(t);
							}
							y += ((n + perRow - 1) / perRow) * row;
						}
						y += 6;
					}
					case OPTIONS -> {
						boolean oneLine = layout.wide(); // 켜진 옵션이 모두 한 줄에 들어가면 전부 한 줄, 하나라도 안 들어가면 전부 두 줄
						int per = layout.optPerRow(), k = 0; // options per row: 2 when each fits in half the panel
						double cellW = (double) w / per, col = layout.nameCol(); // col: shared name column, 0 = each row uses its own name width
						for (String id : layout.items) {
							Item it = layout.item(id);
							if (!it.option()) continue;
							int n = it.choices().length;
							Text name = text(it.label(), EmoteLayout.NAME_FONT, ns, "#8d9096", 0, 0);
							double nameW = name.getLayoutBounds().getWidth(), x0 = PAD, cw = w / n, ox = PAD + (k % per) * cellW; // ox: left edge of this option's cell
							if (oneLine) { // 이름은 왼쪽에 글자 폭 + 14px 칸, 남은 폭을 선택지 개수로 나눈 칸에 버튼 (EmoteView의 XML과 같은 계산)
								name.setX(ox + 5); // 게임에서는 TextView에 layout_borders="Rect(5,0,0,0)": 제목 "Emotes"와 같은 세로줄
								name.setY(y + bs + 4);
								if (col > 0) nameW = col;
								x0 = ox + nameW + 14;
								cw = (cellW - nameW - 14) / n;
							} else { // 이름을 패널 가운데에 한 줄, 그 아래에 선택지를 패널 폭에 고르게 (게임 실측: 이름 줄 약 17px)
								name.setX(PAD + (w - nameW) / 2);
								name.setY(y + ns + 1);
								y += ns + 4;
							}
							p.getChildren().add(name);
							for (int i = 0; i < n; i++) {
								Text t = text(it.choices()[i], EmoteLayout.BTN_FONT, bs, "#dcdcda", 0, y + bs + 4);
								t.setX(x0 + i * cw + (cw - t.getLayoutBounds().getWidth()) / 2);
								p.getChildren().add(t);
							}
							if (++k % per == 0) y += row; // the row is full
						}
						if (k % per != 0) y += row; // odd count: the last option sits alone in the left half
						y += 6;
					}
				}
			}
			p.getChildren().add(0, Ui.rect(0, 0, w + 2 * PAD, y + 2, Color.web("#23262a"))); // 패널 바탕은 높이가 정해진 뒤 맨 아래에 깐다
		}, look);
		return Ui.closeup(p, 420);
	}

	private static Text text(String s, String font, double size, String color, double x, double y) {
		Text t = new Text(x, y, s);
		t.setFont(Font.font(font, size));
		t.setFill(Color.web(color));
		return t;
	}

	@Override
	protected void commit(Settings s) {
		s.setEmoteViewLayout(layout.encode());
		// TODO(XML): xmlManager에서 EmoteLayout l = EmoteLayout.decode(settings.getEmoteViewLayout());
		//   Block 선언 순서대로, l.shows(block)인 블록만 XML로 내보낸다. 기능별 XML은 Item.id로 분기한다.
		//   슬롯: l.slotPx()가 44면 gfx/emote/slot_44x44.png + slot_size Point(43,43), 56이면 slot_56x56.png + Point(55,55)
		//   (엔진이 가로세로 1px씩 더 그리므로 1 작은 값을 넣는다). oor 이미지도 같은 크기의 것을 쓴다.
		//   글자 크기에 따라 달라지는 값은 XML을 쓸 때 다시 계산한다: l.text.set(settings.getFontSize()) 뒤에
		//   l.effCols()(실제 폭 칸 수), l.perRow()(실행 버튼 한 줄 개수), l.wide()(옵션을 "이름 + 선택지" 한 줄로 놓을지), l.optPerRow()(한 줄에 옵션 몇 개).
		//   Font 페이지만 바꾸고 이 페이지는 안 건드린 경우에도 맞게 나오려면 저장된 문자열이 아니라 이 계산을 써야 한다.
		//   사용자 정의 버튼(Item.custom())은 label → Button의 label, cmd → Emote의 cmd_name. 둘 다 XML 이스케이프가 필요하다.
	}
}

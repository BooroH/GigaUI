package application.gui;

import java.util.Locale;
import java.util.Arrays;
import java.util.function.IntFunction;

import javafx.animation.Animation;
import javafx.beans.Observable;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.value.ObservableValue;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.Slider;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;
import javafx.util.Duration;

/**
 * 게임 속 GigaUI 창을 본뜬 설정 판을 만든다. 섹션마다 비스듬한 탭이 하나씩 붙는다.
 * 탭형이면 선택된 탭의 행만 한 판에 보이고, 펼침형이면 섹션마다 판을 따로 만들어 세로로 전부 보여준다.
 * 모든 필드는 값을 Property로 돌려주므로 페이지가 프리뷰와 활성화 조건을 거기에 묶을 수 있다.
 * 유저가 값을 바꾸면 {@link #dirty}가 켜진다.
 */
final class Form {
	private static final double SLANT = 11; // 탭 오른쪽 변의 기울기 폭(px)

	final BooleanProperty dirty = new SimpleBooleanProperty();
	/** 탭형에서 지금 열려 있는 탭의 순번(0부터). 프리뷰가 그 탭의 대상만 강조하는 데 쓴다. */
	final IntegerProperty tab = new SimpleIntegerProperty();
	private final boolean tabbed;
	private final Group main = new Group(); // the whole form's tab strip and plate (tabbed forms only)
	private Group group; // expanded forms: the tab group that tab() is currently filling
	private final VBox root = new VBox();
	private VBox body;
	private GridPane grid;
	private int row;

	/** 판의 한 행. {@code value}가 실시간 설정값이다. */
	static final class Field<P> {
		final P value;
		private final Node[] cells;
		private final VBox labelCell;

		private Field(P value, VBox labelCell, Node... cells) {
			this.value = value;
			this.labelCell = labelCell;
			this.cells = cells;
		}

		/** {@code cond}가 true인 동안 행 전체를 흐리게 한다(값은 계속 보인다). */
		Field<P> disableIf(ObservableValue<Boolean> cond) {
			for (Node n : cells) n.disableProperty().bind(cond);
			return this;
		}

		/** 이름 아래의 보조 설명 한 줄. */
		Field<P> hint(String text) {
			labelCell.getChildren().add(Ui.label(text, "hint"));
			return this;
		}

		/** {@code cond}가 true일 때만 보이는 보조 설명. 숨겨진 동안은 자리도 차지하지 않는다. */
		Field<P> hintIf(String text, ObservableValue<Boolean> cond) {
			Label l = Ui.label(text, "hint");
			l.getStyleClass().add("reason"); // 행이 비활성일 때도 흐려지지 않게(CSS)
			l.visibleProperty().bind(cond);
			l.managedProperty().bind(cond);
			labelCell.getChildren().add(l);
			return this;
		}

		Field<P> tip(String text) {
			Tooltip t = new Tooltip(text);
			t.setShowDelay(Duration.millis(250));
			t.setWrapText(true);
			t.setMaxWidth(320);
			Tooltip.install(labelCell, t);
			return this;
		}
	}

	/** One tab strip over one plate: only the selected tab's rows are shown. */
	private static final class Group {
		final HBox head = new HBox();
		final StackPane plate = plate();
		final ToggleGroup toggles = new ToggleGroup();
		Animation swap; // tab switch in progress

		Group() {
			head.getStyleClass().add("tabs");
			Ui.sticky(toggles);
		}
	}

	/** {@code tabbed}: 섹션이 많은 페이지는 탭으로 나누고, 적은 페이지는 전부 펼친다. */
	Form(boolean tabbed) {
		this.tabbed = tabbed;
		if (tabbed) root.getChildren().addAll(main.head, main.plate);
		root.setPadding(new Insets(4, 0, 12, 0));
	}

	private static StackPane plate() {
		StackPane p = new StackPane();
		p.getStyleClass().add("plate");
		p.setAlignment(Pos.TOP_LEFT);
		return p;
	}

	Node node() {
		return root;
	}

	/** 새 섹션을 시작한다. 이후에 추가하는 행과 note는 이 섹션에 들어간다. */
	Form section(String title) {
		ToggleButton tab = start(title);
		if (tabbed) {
			join(main, tab, true);
		} else { // 펼침형: 탭은 제목 역할만 하고 눌리지 않는다
			group = null;
			tab.setSelected(true);
			tab.setMouseTransparent(true);
			tab.setFocusTraversable(false);
			HBox head = new HBox(tab);
			head.getStyleClass().add("tabs");
			if (!root.getChildren().isEmpty()) VBox.setMargin(head, new Insets(16, 0, 0, 0));
			StackPane own = plate();
			own.getChildren().add(body);
			root.getChildren().addAll(head, own);
		}
		return this;
	}

	/**
	 * Expanded forms: a section that shares one plate with the tab() sections declared right next to it,
	 * switched by its tab. Use it for sections whose rows mirror each other. In a tabbed form it is a plain section.
	 */
	Form tab(String title) {
		if (tabbed) return section(title);
		ToggleButton tab = start(title);
		if (group == null) {
			group = new Group();
			if (!root.getChildren().isEmpty()) VBox.setMargin(group.head, new Insets(16, 0, 0, 0));
			root.getChildren().addAll(group.head, group.plate);
		}
		join(group, tab, false);
		return this;
	}

	/** Makes the slanted tab button and an empty grid that the following rows go into. */
	private ToggleButton start(String title) {
		ToggleButton tab = new ToggleButton(title);
		tab.getStyleClass().setAll("tab");
		// 오른쪽 변이 비스듬한 탭 모양. 기울기 폭이 탭 길이와 무관하게 일정하도록 크기가 정해질 때마다 다시 만든다.
		tab.setScaleShape(false);
		tab.setCenterShape(false);
		tab.layoutBoundsProperty().addListener((o, was, b) -> tab.setShape(
				new Polygon(0, 0, b.getWidth() - SLANT, 0, b.getWidth(), b.getHeight(), 0, b.getHeight())));

		grid = new GridPane();
		// 이름 열은 고정폭이라 모든 탭에서 컨트롤 시작 위치가 같다. 긴 이름은 잘리지 않고 줄바꿈된다.
		ColumnConstraints label = new ColumnConstraints(196), control = new ColumnConstraints();
		control.setHgrow(Priority.ALWAYS);
		control.setMinWidth(150);
		grid.getColumnConstraints().addAll(label, control);
		row = 0;
		body = new VBox(grid);
		return tab;
	}

	/** Adds the current body to {@code g} as one of its tabs. {@code track}: report the open tab through {@link #tab}. */
	private void join(Group g, ToggleButton tab, boolean track) {
		tab.setToggleGroup(g.toggles);
		Ui.tipWhenClipped(tab);
		VBox mine = body;
		boolean first = g.head.getChildren().isEmpty();
		mine.setVisible(first);
		mine.setManaged(first);
		g.plate.getChildren().add(mine);
		g.head.getChildren().add(tab);
		if (first) tab.setSelected(true);
		// 탭을 누르면 판이 사라졌다가 그 탭의 행들로 바뀌어 나타난다
		int index = g.head.getChildren().size() - 1;
		tab.selectedProperty().addListener((o, was, now) -> {
			if (now && track) this.tab.set(index);
			if (now && !mine.isVisible()) g.swap = Ui.swap(g.swap, () -> { // 이미 보이는 탭을 다시 누른 경우는 건너뛴다
				for (Node b : g.plate.getChildren()) {
					b.setVisible(b == mine);
					b.setManaged(b == mine);
				}
			}, g.plate);
		});
	}

	/** 현재 탭의 행들 아래에 붙는 설명 글. */
	Label note(String text) {
		if (body == null) section("");
		Label l = Ui.label(text, "footnote");
		body.getChildren().add(l);
		return l;
	}

	/** 이름-컨트롤 행에 맞지 않는 내용(편집기 등)을 현재 섹션에 그대로 넣는다. 변경 추적은 넣는 쪽에서 {@link #dirty}로 한다. */
	Form raw(Node content) {
		if (body == null) section("");
		body.getChildren().add(content);
		return this;
	}

	// ─────────────────────────── 필드 ───────────────────────────

	/** {@code min}부터 {@code step} 단위로 붙는 정수 슬라이더. 값 뒤에 단위를 붙여 막대 안에 표시한다. */
	Field<IntegerProperty> slider(String name, int min, int max, int value, int step, String unit) {
		return slider(name, min, max, value, step, v -> v + unit);
	}

	/**
	 * 표시 글자를 {@code format}으로 만드는 슬라이더. 게임의 체력바처럼 값이 막대 안에 적힌다.
	 * 표시가 슬라이더 값 말고 다른 것에도 달려 있으면 {@code also}에 넘긴다: 그것이 바뀔 때도 글자를 다시 만든다.
	 */
	Field<IntegerProperty> slider(String name, int min, int max, int value, int step, IntFunction<String> format, Observable... also) {
		int v0 = Math.max(min, Math.min(max, value));
		Slider s = new Slider(min, max, v0);
		s.setMajorTickUnit(step);
		s.setMinorTickCount(0);
		s.setBlockIncrement(step);
		s.setSnapToTicks(true);
		s.setMaxWidth(Double.MAX_VALUE);

		IntegerProperty p = new SimpleIntegerProperty(v0);
		s.valueProperty().addListener((o, a, n) -> {
			int v = min + (int) Math.round((n.doubleValue() - min) / step) * step;
			if (p.get() != v && !p.isBound()) p.set(v);
		});
		p.addListener((o, a, n) -> {
			if (s.getValue() != n.intValue()) s.setValue(n.intValue());
			paintTrack(s);
			dirty.set(true);
		});
		s.skinProperty().addListener(o -> paintTrack(s)); // track 노드는 스킨이 붙은 뒤에야 생긴다

		Label readout = Ui.label("", "bar-value");
		Observable[] deps = Arrays.copyOf(also, also.length + 1);
		deps[also.length] = p;
		readout.textProperty().bind(Bindings.createStringBinding(() -> format.apply(p.get()), deps));
		readout.setMouseTransparent(true); // 글자가 드래그를 가로채지 않게
		return add(name, new StackPane(s, readout), true, p);
	}

	/** 켜기/끄기. 게임의 슬롯 칸처럼 생긴 체크. */
	Field<BooleanProperty> toggle(String name, boolean value) {
		CheckBox c = new CheckBox();
		c.getStyleClass().add("slot");
		c.setSelected(value);
		c.selectedProperty().addListener(o -> dirty.set(true));
		return add(name, c, false, c.selectedProperty());
	}

	/**
	 * {@code values} 중 하나를 고른다. {@code names}는 표시 이름(없으면 String.valueOf).
	 * 짧은 선택지 3개 이하는 버튼 묶음으로, 그 밖은 콤보 박스로 그린다.
	 * {@code current == null}이면 아무것도 선택하지 않고, 목록에 없는 값이면 첫 항목을 선택한다.
	 */
	<T> Field<ObjectProperty<T>> pick(String name, T current, T[] values, String... names) {
		String[] labels = new String[values.length];
		int chars = 0, sel = current == null ? -1 : 0;
		for (int i = 0; i < values.length; i++) {
			labels[i] = i < names.length ? names[i] : String.valueOf(values[i]);
			chars += labels[i].length();
			if (values[i].equals(current)) sel = i;
		}
		ObjectProperty<T> p = new SimpleObjectProperty<>(sel < 0 ? null : values[sel]);
		p.addListener(o -> dirty.set(true));
		Node control;

		if (values.length <= 3 && chars <= 28) {
			HBox seg = new HBox();
			seg.getStyleClass().add("segmented");
			seg.setMaxWidth(Region.USE_PREF_SIZE);
			ToggleGroup g = new ToggleGroup();
			Ui.sticky(g);
			ToggleButton[] buttons = new ToggleButton[values.length];
			for (int i = 0; i < values.length; i++) {
				ToggleButton b = new ToggleButton(labels[i]);
				b.setToggleGroup(g);
				b.setUserData(values[i]);
				Ui.tipWhenClipped(b);
				buttons[i] = b;
				seg.getChildren().add(b);
			}
			if (sel >= 0) buttons[sel].setSelected(true);
			g.selectedToggleProperty().addListener((o, a, n) -> {
				@SuppressWarnings("unchecked") T v = n == null ? null : (T) n.getUserData();
				if (v != null) p.set(v);
			});
			p.addListener((o, a, n) -> {
				for (ToggleButton b : buttons) if (b.getUserData().equals(n)) b.setSelected(true);
			});
			control = seg;
		} else {
			ComboBox<T> c = new ComboBox<>();
			c.getItems().addAll(values);
			ListCell<T> cell = new ListCell<>() {
				@Override protected void updateItem(T item, boolean empty) {
					super.updateItem(item, empty);
					int i = empty || item == null ? -1 : c.getItems().indexOf(item);
					setText(i < 0 ? null : labels[i]);
				}
			};
			c.setButtonCell(cell);
			c.setCellFactory(v -> new ListCell<>() {
				@Override protected void updateItem(T item, boolean empty) {
					super.updateItem(item, empty);
					setText(empty || item == null ? null : labels[c.getItems().indexOf(item)]);
				}
			});
			c.setValue(p.get());
			c.valueProperty().bindBidirectional(p);
			control = c;
		}
		return add(name, control, false, p);
	}

	Field<ObjectProperty<Color>> color(String name, String hex) {
		Color start;
		try {
			start = Color.web(hex);
		} catch (RuntimeException e) { // 비어 있거나 잘못된 값: 흰색에서 시작
			start = Color.WHITE;
		}
		ColorPicker c = new ColorPicker(start);
		c.valueProperty().addListener(o -> dirty.set(true));
		return add(name, c, false, c.valueProperty());
	}

	/** 임의의 컨트롤을 표준 행에 넣는다(변경 추적 없음). */
	<P> Field<P> custom(String name, Node control, P value) {
		return add(name, control, false, value);
	}

	// ─────────────────────────── 내부 ───────────────────────────

	/** {@code grow}면 컨트롤이 남는 폭을 다 쓰고(슬라이더), 아니면 제 크기로 오른쪽에 붙는다. */
	private <P> Field<P> add(String name, Node control, boolean grow, P value) {
		if (grid == null) section("");
		Label nameLabel = Ui.label(name, null);
		nameLabel.setWrapText(true);
		Ui.tipWhenClipped(nameLabel);
		VBox labelCell = new VBox(2, nameLabel);
		labelCell.setAlignment(Pos.CENTER_LEFT);
		HBox controlCell = new HBox(control);
		controlCell.setAlignment(grow ? Pos.CENTER_LEFT : Pos.CENTER_RIGHT);
		HBox.setHgrow(control, grow ? Priority.ALWAYS : Priority.NEVER);
		grid.addRow(row, labelCell, controlCell);
		Node[] cells = { labelCell, controlCell };
		for (Node n : cells) {
			n.getStyleClass().add("row-cell");
			if (row > 0) n.getStyleClass().add("sep");
		}
		row++;
		return new Field<>(value, labelCell, cells);
	}

	/** 막대의 채움. 첫 레이어는 테두리, 둘째는 값까지의 강철색과 그 뒤의 빈 홈. Locale.ROOT: 소수점이 쉼표로 찍히면 CSS가 깨진다. */
	private static void paintTrack(Slider s) {
		Node track = s.lookup(".track");
		if (track == null) return;
		double pct = (s.getValue() - s.getMin()) / (s.getMax() - s.getMin()) * 100;
		track.setStyle(String.format(Locale.ROOT,
				"-fx-background-color: -gg-edge, linear-gradient(to right, -gg-steel %.1f%%, -gg-inset %.1f%%);", pct, pct));
	}
}

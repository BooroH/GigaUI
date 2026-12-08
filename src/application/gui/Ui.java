package application.gui;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.ParallelTransition;
import javafx.animation.SequentialTransition;
import javafx.concurrent.Task;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.transform.Scale;
import javafx.scene.transform.Translate;
import javafx.stage.Window;
import javafx.util.Duration;

/** Small static factory for the recurring bits of chrome. */
final class Ui {
	static final String CSS = Ui.class.getResource("/application/application.css").toExternalForm();
	private static boolean fontsLoaded;

	private Ui() {}

	/**
	 * Loads the GG fonts once. They ship in the installer's own Data folder, so resolve it next to the
	 * jar first and fall back to the working directory (old behaviour).
	 */
	static void loadFonts() {
		if (fontsLoaded) return;
		fontsLoaded = true;
		Path dir = appPath("Data/GUI/Customized/Fonts");
		for (String f : new String[] { "GG-Medium.ttf", "GG-Bold.ttf", "GG-Text-Regular.ttf", "GG-OTF-Medium.otf", "GG-Comic-Black.ttf" }) {
			Path p = dir.resolve(f);
			if (Files.exists(p)) Font.loadFont(p.toUri().toString(), 13);
		}
	}

	/** {@code rel} next to the jar (or project root in an IDE); falls back to the working directory. */
	static Path appPath(String rel) {
		Path p = appDir().resolve(rel);
		return Files.exists(p) ? p : Paths.get(rel);
	}

	private static Path appDir() {
		try {
			Path p = Paths.get(Ui.class.getProtectionDomain().getCodeSource().getLocation().toURI());
			Path dir = p.getParent(); // .../bin/ (IDE) or .../app.jar → the folder holding Data/
			return dir != null ? dir : Paths.get("").toAbsolutePath();
		} catch (Exception e) {
			return Paths.get("").toAbsolutePath();
		}
	}

	// ─────────────────────────── controls ───────────────────────────

	/**
	 * The app's one mark for "this can be edited": an open square with a pencil across its corner, 13 px, drawn as lines.
	 * Use it wherever a value can be changed in place, so the hint always looks the same. Its look is .edit-mark in the CSS.
	 */
	static Node editMark() {
		SVGPath mark = new SVGPath();
		mark.setContent("M6.5 2.5H3.5A1.5 1.5 0 0 0 2 4V10.5A1.5 1.5 0 0 0 3.5 12H10A1.5 1.5 0 0 0 11.5 10.5V7.5 M5.6 8.4L6.3 6.2L10.9 1.6L12.4 3.1L7.8 7.7Z M9.8 2.7L11.3 4.2");
		mark.getStyleClass().add("edit-mark");
		return mark;
	}

	static Label label(String text, String style) {
		Label l = new Label(text);
		if (style != null) l.getStyleClass().add(style);
		return l;
	}

	static Button button(String text, String style, Runnable action) {
		Button b = new Button(text);
		if (style != null) b.getStyleClass().add(style);
		b.setOnAction(e -> action.run());
		return b;
	}

	static Button primary(String text, Runnable action) {
		Button b = button(text, "primary", action);
		b.setDefaultButton(true);
		return b;
	}

	static Rectangle rect(double x, double y, double w, double h, Paint fill) {
		Rectangle r = new Rectangle(x, y, Math.max(0, w), Math.max(0, h));
		r.setFill(fill);
		return r;
	}

	/** 색을 Settings가 쓰는 형식("rrggbb", # 없음)으로 바꾼다. */
	static String hex(Color c) {
		return String.format("%02x%02x%02x", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255));
	}

	static Region spacer() {
		Region r = new Region();
		HBox.setHgrow(r, Priority.ALWAYS);
		VBox.setVgrow(r, Priority.ALWAYS);
		return r;
	}

	static VBox header(String overline, String title, String subtitle) {
		VBox v = new VBox(4, label(overline.toUpperCase(), "overline"), label(title, "title"));
		if (subtitle != null) v.getChildren().add(label(subtitle, "subtitle"));
		return v;
	}

	/** Bottom bar: {@code left} (may be null), flexible space, then buttons. */
	static HBox footer(Node left, Node... right) {
		HBox f = new HBox();
		f.getStyleClass().add("footer");
		if (left != null) f.getChildren().add(left);
		f.getChildren().add(spacer());
		f.getChildren().addAll(right);
		return f;
	}

	/** Dark stage that shows {@code content} centred at 1:1, scaled down only when it doesn't fit. */
	static Region closeup(Node content, double height) {
		content.setManaged(false);
		Region st = new Region() {
			{
				getChildren().add(content);
				content.boundsInLocalProperty().addListener((o, was, now) -> requestLayout()); // change listener: always re-fires
				// content는 배치에서 빠져 있어 안쪽이 바뀌어도 여기까지 알려오지 않는다. 직접 듣고 다시 가운데로 맞춘다.
				if (content instanceof Parent p) p.needsLayoutProperty().addListener((o, was, now) -> { if (now) requestLayout(); });
			}

			@Override protected void layoutChildren() {
				if (content instanceof Region r) {
					r.autosize();
					r.layout(); // 안쪽 자식들의 위치가 정해진 뒤에 크기를 잰다
				}
				// Region은 내용이 줄어도 예전 크기를 경계로 들고 있을 수 있어서, 지금 보이는 자식들만으로 경계를 잰다
				Bounds b = content.getBoundsInLocal();
				if (content instanceof Parent p && !p.getChildrenUnmodifiable().isEmpty()) {
					double x0 = Double.MAX_VALUE, y0 = x0, x1 = -x0, y1 = -x0;
					for (Node c : p.getChildrenUnmodifiable()) {
						if (!c.isVisible()) continue;
						Bounds cb = c.getBoundsInParent();
						x0 = Math.min(x0, cb.getMinX());
						y0 = Math.min(y0, cb.getMinY());
						x1 = Math.max(x1, cb.getMaxX());
						y1 = Math.max(y1, cb.getMaxY());
					}
					if (x1 >= x0) b = new BoundingBox(x0, y0, x1 - x0, y1 - y0);
				}
				double k = Math.min(1, Math.min((getWidth() - 28) / Math.max(1, b.getWidth()), (getHeight() - 28) / Math.max(1, b.getHeight())));
				if (k <= 0) k = 1;
				content.getTransforms().setAll(new Translate((getWidth() - b.getWidth() * k) / 2 - b.getMinX() * k,
						(getHeight() - b.getHeight() * k) / 2 - b.getMinY() * k), new Scale(k, k));
			}
		};
		st.getStyleClass().add("stage-dark");
		st.setMinHeight(height);
		st.setPrefHeight(height);
		st.setMaxWidth(Double.MAX_VALUE);
		Rectangle clip = new Rectangle();
		clip.widthProperty().bind(st.widthProperty());
		clip.heightProperty().bind(st.heightProperty());
		st.setClip(clip);
		return st;
	}

	/** 글자가 칸이 좁아 말줄임(…)으로 잘렸을 때만, 마우스를 0.4초 올리면 전체 글자를 툴팁으로 보여준다. */
	static void tipWhenClipped(Labeled l) {
		Tooltip tip = new Tooltip();
		tip.textProperty().bind(l.textProperty());
		tip.setShowDelay(Duration.millis(400));
		l.addEventFilter(MouseEvent.MOUSE_ENTERED, e -> { // 들어올 때마다 지금 잘려 있는지 다시 본다(창 크기에 따라 달라짐)
			boolean clipped = l.lookup(".text") instanceof Text shown && !shown.getText().equals(l.getText());
			if (clipped) l.setTooltip(tip);
			else if (l.getTooltip() == tip) l.setTooltip(null);
		});
	}

	/**
	 * 앱 공통 화면 전환: {@code nodes}가 사라진 뒤(페이드 아웃) {@code change}로 내용을 바꾸고 다시 나타난다(페이드 인).
	 * {@code running}은 같은 자리에서 아직 진행 중일 수 있는 이전 전환으로, 끊고 새로 시작한다(연타 대비).
	 * 돌려준 전환을 보관했다가 다음 호출 때 {@code running}으로 넘긴다.
	 */
	static Animation swap(Animation running, Runnable change, Node... nodes) {
		if (running != null) running.stop();
		ParallelTransition out = fade(0, 110, nodes);
		out.setOnFinished(e -> change.run());
		SequentialTransition s = new SequentialTransition(out, fade(1, 170, nodes));
		s.play();
		return s;
	}

	/** {@code nodes}를 지금 투명도에서 {@code to}까지 함께 바꾸는 페이드. 재생은 호출한 쪽에서 한다. */
	static ParallelTransition fade(double to, double millis, Node... nodes) {
		ParallelTransition all = new ParallelTransition();
		for (Node n : nodes) {
			FadeTransition f = new FadeTransition(Duration.millis(millis), n);
			f.setToValue(to); // 시작값을 주지 않아, 전환 도중에 다시 불려도 현재 투명도에서 이어진다
			all.getChildren().add(f);
		}
		return all;
	}

	/** Makes a toggle group behave like radio buttons: clicking the selected toggle keeps it selected. */
	static void sticky(ToggleGroup g) {
		g.selectedToggleProperty().addListener((o, was, now) -> { if (now == null && was != null) was.setSelected(true); });
	}

	/** Runs {@code r} now and whenever any of {@code deps} changes. */
	static void watch(Runnable r, javafx.beans.Observable... deps) {
		for (javafx.beans.Observable d : deps) d.addListener(o -> r.run());
		r.run();
	}

	// ─────────────────────────── dialogs ───────────────────────────

	private static Alert alert(Alert.AlertType type, Window owner, String title, String msg) {
		Alert a = new Alert(type, msg, type == Alert.AlertType.CONFIRMATION
				? new ButtonType[] { ButtonType.CANCEL, ButtonType.OK } : new ButtonType[] { ButtonType.OK });
		a.setTitle(title);
		a.setHeaderText(null);
		if (owner != null) a.initOwner(owner);
		a.getDialogPane().getStylesheets().add(CSS);
		a.getDialogPane().lookupButton(ButtonType.OK).getStyleClass().add("primary");
		return a;
	}

	static void error(Window owner, String title, String msg) { alert(Alert.AlertType.ERROR, owner, title, msg).showAndWait(); }

	static void info(Window owner, String title, String msg) { alert(Alert.AlertType.INFORMATION, owner, title, msg).showAndWait(); }

	static boolean confirm(Window owner, String title, String msg, String okText) {
		Alert a = alert(Alert.AlertType.CONFIRMATION, owner, title, msg);
		((Button) a.getDialogPane().lookupButton(ButtonType.OK)).setText(okText);
		return a.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
	}

	// ─────────────────────────── background work ───────────────────────────

	/**
	 * Runs {@code job} off the FX thread while {@code host} shows a spinner and ignores input.
	 * {@code done} receives the job's result (false if it threw) back on the FX thread.
	 */
	static void busy(StackPane host, String message, Callable<Boolean> job, Consumer<Boolean> done) {
		VBox overlay = new VBox(new ProgressIndicator(), label(message, "subtitle"));
		overlay.getStyleClass().add("busy");
		overlay.setAlignment(Pos.CENTER);
		Node content = host.getChildren().get(0);
		content.setDisable(true); // also blocks Enter on the default button
		host.getChildren().add(overlay);
		Task<Boolean> t = new Task<>() {
			@Override protected Boolean call() throws Exception { return job.call(); }
		};
		Runnable finish = () -> {
			host.getChildren().remove(overlay);
			content.setDisable(false);
			done.accept(Boolean.TRUE.equals(t.getValue()));
		};
		t.setOnSucceeded(e -> finish.run());
		t.setOnFailed(e -> {
			if (t.getException() != null) t.getException().printStackTrace();
			finish.run();
		});
		Thread th = new Thread(t, "gigaui-worker");
		th.setDaemon(true);
		th.start();
	}
}

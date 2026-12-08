package application.gui;

import java.util.List;

import application.setting.Settings;
import javafx.animation.Animation;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Rectangle2D;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * The Advanced settings window: sidebar · settings · live preview, with a fixed footer. Modal, so
 * only one can exist. Edits stay in the pages until "Done" commits them into {@link Settings};
 * writing to disk is still the main window's Save.
 */
final class SettingsWindow {
	private final Stage stage = new Stage();
	private final Settings settings;
	private final Hud hud;
	private final Runnable onCommitted;
	private final List<Page> pages = List.of(new ActionBarPage(), new CastbarPage(), new ComboPage(), new BuffIconsPage(),
			new PortraitPage(), new FloatingPortraitPage(), new UnitListPage(), new OverheadPage(), new FontPage(),
			new DarkModePage(), new EmotePanelPage(), new MiscPage());

	private Page current;
	private Animation swap;
	private final VBox center = new VBox(2); // 제목 + 설정 영역. 페이지 전환 때 프리뷰와 함께 페이드된다
	private final Label pageOver = Ui.label("", "overline"), pageTitle = Ui.label("", "page-title");
	private final ScrollPane formScroll = new ScrollPane();
	private final StackPane previewHolder = new StackPane();

	SettingsWindow(Window owner, Settings settings, Runnable onCommitted) {
		this.settings = settings;
		this.hud = new Hud(settings);
		this.onCommitted = onCommitted;

		formScroll.setFitToWidth(true);
		formScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
		center.getChildren().addAll(pageOver, pageTitle, formScroll);
		VBox.setMargin(formScroll, new Insets(14, 0, 0, 0));
		center.setPadding(new Insets(22, 22, 0, 28));
		VBox.setVgrow(formScroll, Priority.ALWAYS);

		// 해상도 선택: 게임 UI는 해상도에 따라 커지지 않으므로, QHD/4K에서 얼마나 작아 보이는지 여기서 확인한다.
		HBox resPick = new HBox();
		resPick.getStyleClass().add("segmented");
		ToggleGroup rg = new ToggleGroup();
		Ui.sticky(rg);
		String[] resNames = { "FHD", "QHD", "4K" };
		int[] resHeights = { 1080, 1440, 2160 };
		for (int i = 0; i < resNames.length; i++) {
			ToggleButton b = new ToggleButton(resNames[i]);
			b.setToggleGroup(rg);
			int h = resHeights[i];
			b.selectedProperty().addListener((o, was, now) -> { if (now) hud.res.set(h); });
			resPick.getChildren().add(b);
		}
		rg.selectToggle(rg.getToggles().get(0));
		HBox previewHead = new HBox(Ui.label("PREVIEW", "section-caption"), Ui.spacer(), resPick);
		previewHead.setAlignment(Pos.CENTER_LEFT);

		VBox preview = new VBox(8, previewHead, previewHolder,
				Ui.label("Schematic at the selected resolution and the default font size. The game UI keeps its pixel size, so it looks smaller on QHD and 4K.", "footnote"));
		preview.getStyleClass().add("preview-pane");
		preview.setPrefWidth(350);
		preview.setMinWidth(290);

		BorderPane root = new BorderPane(center, null, preview,
				Ui.footer(Ui.label("Click Done, then Save in the main window to write the files.", "hint"),
						Ui.button("Cancel", null, this::cancel), Ui.primary("Done", this::done)),
				sidebar());

		Rectangle2D vb = Screen.getPrimary().getVisualBounds(); // fit small or heavily scaled displays
		Scene scene = new Scene(root, Math.min(1200, vb.getWidth() - 40), Math.min(760, vb.getHeight() - 60));
		scene.getStylesheets().add(Ui.CSS);
		stage.setScene(scene);
		stage.setTitle("Advanced Settings");
		stage.setMinWidth(Math.min(1040, vb.getWidth() - 40));
		stage.setMinHeight(Math.min(600, vb.getHeight() - 60));
		stage.initOwner(owner);
		stage.initModality(Modality.WINDOW_MODAL);
		stage.getIcons().setAll(((Stage) owner).getIcons());
		stage.setOnCloseRequest(e -> { if (!confirmDiscard()) e.consume(); });
	}

	void show() {
		stage.show();
	}

	private VBox sidebar() {
		VBox bar = new VBox();
		bar.getStyleClass().add("sidebar");
		bar.setPrefWidth(196);
		bar.getChildren().add(Ui.label("Advanced", "brand"));
		ToggleGroup g = new ToggleGroup();
		Ui.sticky(g);
		String group = null;
		int n = 0;
		for (Page p : pages) {
			String name = String.format("%02d   %s", ++n, p.title);
			if (!p.group.equals(group)) bar.getChildren().add(Ui.label((group = p.group).toUpperCase(), "group"));
			ToggleButton b = new ToggleButton();
			b.getStyleClass().setAll("nav"); // drop toggle-button chrome
			b.textProperty().bind(Bindings.when(p.form.dirty).then(name + "  •").otherwise(name));
			b.setToggleGroup(g);
			Ui.tipWhenClipped(b);
			b.selectedProperty().addListener((o, was, now) -> { if (now && current != p) open(p); });
			bar.getChildren().add(b);
		}
		((ToggleButton) bar.getChildren().get(2)).setSelected(true);
		return bar;
	}

	/** 페이지 전환: 지금 화면이 사라진 뒤(페이드 아웃) 내용을 바꾸고 새 화면이 나타난다(페이드 인). */
	private void open(Page p) {
		boolean first = current == null;
		current = p;
		if (first) { // 창을 처음 열 때는 전환 없이 바로 보여준다
			show(p);
			return;
		}
		swap = Ui.swap(swap, () -> show(current), center, previewHolder); // 연타하면 마지막에 누른 페이지로 간다
	}

	private void show(Page p) {
		pageOver.setText(p.group.toUpperCase() + "  /  " + String.format("%02d", pages.indexOf(p) + 1));
		pageTitle.setText(p.title);
		formScroll.setContent(p.view(settings, hud));
		formScroll.setVvalue(0);
		previewHolder.getChildren().setAll(p.preview());
	}

	private boolean anyDirty() {
		return pages.stream().anyMatch(p -> p.built() && p.form.dirty.get());
	}

	private boolean confirmDiscard() {
		return !anyDirty() || Ui.confirm(stage, "Discard changes?",
				"You have edits that haven't been applied. Close without keeping them?", "Discard");
	}

	private void cancel() {
		if (confirmDiscard()) stage.close();
	}

	private void done() {
		boolean changed = false;
		for (Page p : pages) {
			if (p.built() && p.form.dirty.get()) {
				p.commit(settings);
				changed = true;
			}
		}
		if (changed) onCommitted.run();
		stage.close();
	}
}

package application.gui;

import application.setting.Settings;
import javafx.animation.Animation;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.image.Image;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/**
 * Owns the main window. The setup flow (start → install type → customize) swaps views inside one
 * fixed-size scene, so the window never jumps; Advanced settings open as a single modal window.
 */
public class WindowManager {
	private final Stage stage;
	// host는 배경과 작업 중 오버레이를 맡고, 단계 화면은 content 안에서 바뀐다(페이드는 content에만 건다)
	private final StackPane content = new StackPane();
	private final StackPane host = new StackPane(content);
	private Animation swap;
	private final Settings settings = Settings.getInstance();
	/** True while Settings holds Advanced/preset changes that haven't been written with Save yet. */
	final BooleanProperty pending = new SimpleBooleanProperty();
	private String aocDir;

	public WindowManager(Stage stage) {
		this.stage = stage;
		Ui.loadFonts();
		Scene scene = new Scene(host, 640, 500);
		scene.getStylesheets().add(Ui.CSS);
		stage.setScene(scene);
		stage.setTitle("GigaUI");
		stage.setMinWidth(560);
		stage.setMinHeight(460);
		// 창 아이콘을 여러 크기로 넣어 둔다: 제목 표시줄, 작업 표시줄, Alt+Tab이 각자 맞는 크기를 골라 쓴다
		for (int size : new int[] { 16, 32, 48, 64, 256 })
			stage.getIcons().add(new Image(WindowManager.class.getResourceAsStream("/application/icon_" + size + ".png")));
	}

	public Settings getSettings() {
		return settings;
	}

	public void showStart() {
		show(new StartView(this).view());
		stage.show();
	}

	void showInstallType() {
		show(new InstallTypeView(this).view());
	}

	void showCustom() {
		show(new CustomView(this).view());
	}

	void openAdvanced(Runnable onCommitted) {
		new SettingsWindow(stage, settings, () -> {
			pending.set(true);
			onCommitted.run();
		}).show();
	}

	/** 단계 화면 전환. 처음 한 번은 바로 보여주고, 그 뒤로는 앱 공통 페이드로 바꾼다. */
	private void show(Parent view) {
		if (content.getChildren().isEmpty()) content.getChildren().setAll(view);
		else swap = Ui.swap(swap, () -> content.getChildren().setAll(view), content);
	}

	/** Host for busy overlays. */
	StackPane host() {
		return host;
	}

	Stage stage() {
		return stage;
	}

	public void setAoCDir(String dir) {
		this.aocDir = dir;
	}

	public String getAoCDir() {
		return aocDir;
	}
}

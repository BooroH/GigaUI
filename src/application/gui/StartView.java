package application.gui;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;

import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

/** 1단계: 게임 폴더 찾기. 마지막에 쓴 경로를 config.properties의 gamePath에 기억하고, 없으면 흔한 설치 경로를 시도한다. */
final class StartView {
	private static final String CONFIG = "config.properties", KEY = "gamePath";
	private static final String[] GUESSES = {
			"C:/Program Files (x86)/Steam/steamapps/common/Age of Conan",
			"C:/Program Files/Steam/steamapps/common/Age of Conan",
			"C:/Program Files (x86)/Funcom/Age of Conan",
			"C:/Program Files/Funcom/Age of Conan" };

	private final WindowManager manager;
	private final TextField path = new TextField();
	private final Label status = new Label();

	StartView(WindowManager manager) {
		this.manager = manager;
	}

	Parent view() {
		path.setPromptText("C:\\Program Files (x86)\\Steam\\steamapps\\common\\Age of Conan");
		path.setText(initialPath());
		path.textProperty().addListener(o -> validate());
		validate();

		HBox row = new HBox(8, path, Ui.button("Browse…", null, this::browse));
		HBox.setHgrow(path, Priority.ALWAYS);

		VBox body = new VBox(18, Ui.header("GigaUI  /  Step 1 of 3", "Find your game",
				"Select the folder where Age of Conan is installed. It's the folder that contains AgeOfConan.exe."),
				new VBox(6, row, status));
		body.setPadding(new Insets(32, 32, 0, 32));
		return new BorderPane(body, null, null, Ui.footer(null, Ui.primary("Continue", this::next)), null);
	}

	/** config.properties를 읽는다. 파일이 없거나 읽지 못하면 빈 설정. */
	private static Properties config() {
		Properties p = new Properties();
		try (InputStream in = Files.newInputStream(Ui.appPath(CONFIG))) {
			p.load(in);
		} catch (IOException e) {
			// 첫 실행: 아직 파일이 없다
		}
		return p;
	}

	private String initialPath() {
		String last = config().getProperty(KEY);
		if (last != null && isGameDir(last)) return last;
		for (String g : GUESSES) if (isGameDir(g)) return Paths.get(g).toString();
		return last == null ? "" : last;
	}

	private static boolean isGameDir(String dir) {
		try {
			return !dir.isBlank() && Files.exists(Path.of(dir, "AgeOfConan.exe"));
		} catch (Exception e) { // malformed path while typing
			return false;
		}
	}

	private boolean validate() {
		boolean ok = isGameDir(path.getText());
		status.setText(path.getText().isBlank() ? "" : ok ? "✓ Age of Conan found" : "AgeOfConan.exe isn't in this folder.");
		status.getStyleClass().setAll("label", ok ? "status-ok" : "status-error");
		return ok;
	}

	private void browse() {
		DirectoryChooser chooser = new DirectoryChooser();
		chooser.setTitle("Select the Age of Conan folder");
		File cur = new File(path.getText());
		if (cur.isDirectory()) chooser.setInitialDirectory(cur);
		File selected = chooser.showDialog(manager.stage());
		if (selected != null) path.setText(selected.getAbsolutePath());
	}

	private void next() {
		if (!validate()) {
			if (path.getText().isBlank()) status.setText("Choose the Age of Conan folder first.");
			path.requestFocus();
			return;
		}
		Properties p = config(); // 다른 항목이 있으면 그대로 두고 경로만 갱신한다
		p.setProperty(KEY, path.getText());
		try (OutputStream out = Files.newOutputStream(Ui.appPath(CONFIG))) {
			p.store(out, "GigaUI Settings");
		} catch (IOException e) {
			e.printStackTrace(); // 저장에 실패해도 진행은 막지 않는다
		}
		manager.setAoCDir(path.getText());
		manager.showInstallType();
	}
}

package application.gui;

import java.nio.file.Files;
import java.nio.file.Path;

import application.installer.Installer;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

/** Step 2: install fresh, or customize an existing install. */
final class InstallTypeView {
	private final WindowManager manager;
	private static final PseudoClass SELECTED = PseudoClass.getPseudoClass("selected");
	private final BooleanProperty installing = new SimpleBooleanProperty(); // true: Install 카드 선택, false: Customize
	private final Button remove = Ui.button("Uninstall GigaUI", "link", this::uninstall); // GigaUI가 깔려 있을 때만 누를 수 있다

	InstallTypeView(WindowManager manager) {
		this.manager = manager;
	}

	private Path customized(String... more) {
		return Path.of(manager.getAoCDir(), "Data", "Gui", "Customized").resolve(String.join("/", more));
	}

	private boolean installed() {
		return Files.exists(customized("GigaUI_Patch_Note.txt"));
	}

	Parent view() {
		installing.set(!installed());
		remove.setDisable(!installed());
		Button next = Ui.primary("", this::next);
		next.textProperty().bind(installing.map(on -> on ? "Install" : "Continue"));

		VBox body = new VBox(18, Ui.header("GigaUI  /  Step 2 of 3", "What would you like to do?", manager.getAoCDir()),
				new VBox(10,
						card(true, "Install GigaUI", "Copies a fresh GigaUI into Data\\Gui\\Customized. An existing Customized folder is replaced."),
						card(false, "Customize", "Change sizes, layout and colors of the GigaUI you have installed.")));
		body.setPadding(new Insets(32, 32, 24, 32));
		return new BorderPane(body, null, null, Ui.footer(remove, Ui.button("Back", null, manager::showStart), next), null);
	}

	/**
	 * 선택 카드. 버튼 안에 줄바꿈되는 글을 넣으면 높이 계산이 틀어져 카드가 길게 늘어나므로,
	 * 일반 VBox로 만들고 클릭과 선택 표시(:selected)를 직접 처리한다.
	 */
	private VBox card(boolean forInstall, String title, String text) {
		VBox c = new VBox(4, Ui.label(title, "card-title"), Ui.label(text, "subtitle"));
		c.getStyleClass().add("choice-card");
		c.setOnMouseClicked(e -> installing.set(forInstall));
		Ui.watch(() -> c.pseudoClassStateChanged(SELECTED, installing.get() == forInstall), installing);
		return c;
	}

	private void next() {
		if (!installing.get()) {
			if (installed()) manager.showCustom();
			else Ui.error(manager.stage(), "GigaUI isn't installed", "Install GigaUI first, then customize it.");
			return;
		}
		if (Files.exists(customized("Views", "HUD", "BottomBar.xml")) && !Ui.confirm(manager.stage(), "Replace current UI?",
				"Your existing 'Customized' folder will be removed and replaced with a fresh GigaUI.", "Replace"))
			return;
		Ui.busy(manager.host(), "Installing GigaUI…", () -> Installer.runInstaller(manager.getAoCDir()), ok -> {
			if (ok) {
				Ui.info(manager.stage(), "Installed", "GigaUI is installed. You can customize it now.");
				installing.set(false);
				remove.setDisable(false);
			} else {
				Ui.error(manager.stage(), "Install failed", "GigaUI couldn't be installed. Check that the game isn't running and try again." + CustomView.failedAt());
			}
		});
	}

	/** GigaUI를 지운다: Customized 폴더와 게임 폴더에 넣은 애드온 파일들. 되돌릴 수 없으므로 먼저 묻는다. */
	private void uninstall() {
		if (!Ui.confirm(manager.stage(), "Uninstall GigaUI?",
				"The 'Customized' folder and the GigaUI add-on files will be deleted, and the game goes back to its default UI.\n\nYour GigaUI settings are stored in that folder and will be lost.", "Uninstall"))
			return;
		Ui.busy(manager.host(), "Removing GigaUI…", () -> Installer.runUninstaller(manager.getAoCDir()), ok -> {
			installing.set(!installed());
			remove.setDisable(!installed());
			if (ok) Ui.info(manager.stage(), "Uninstalled", "GigaUI has been removed.");
			else Ui.error(manager.stage(), "Uninstall failed", "Some files couldn't be deleted. Check that the game isn't running and try again." + CustomView.failedAt());
		});
	}
}

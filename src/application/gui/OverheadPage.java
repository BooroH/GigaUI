package application.gui;

import application.setting.Settings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

final class OverheadPage extends Page {
	// Settings default is "GG Regular", which none of the options matched before → empty combo → NPE on OK.
	// pick() falls back to the first option, so an unknown value now reads as Regular.
	private static final String[] WEIGHTS = { "GG Text Regular", "GG OTF Medium", "GG Bold" };
	private IntegerProperty w, h, alpha, size;
	private ObjectProperty<String> weight;

	OverheadPage() {
		super("Unit frames", "Overhead");
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		f.section("Health bar");
		w = f.slider("Width", 99, 227, s.getOverheadHPWidth(), 2, " px").value;
		h = f.slider("Height", 12, 24, s.getOverheadHPHeight(), 1, " px").value;
		alpha = f.slider("Opacity", 70, 100, (int) Math.round(s.getOverheadHPAlpha() * 100), 1, "%").value;

		f.section("Name");
		weight = f.pick("Weight", s.getOverheadFontWeight(), WEIGHTS, "Regular", "Medium", "Bold").value;
		size = f.slider("Size", 30, 48, s.getOverheadFontSize(), 1, "").hint("Requires a game restart").value;
	}

	@Override
	protected Node preview(Hud hud) {
		Pane p = new Pane();
		Ui.watch(() -> {
			p.getChildren().clear();
			Text name = new Text("Thoth-Amon");
			// overhead size is in the game's own units; /2 gives a screen-ish size for the sketch
			name.setFont(Font.font(weight.get().replace("OTF ", ""), size.get() / 2.0));
			name.setFill(Color.WHITE);
			double nw = name.getLayoutBounds().getWidth(), nh = name.getLayoutBounds().getHeight();
			double width = Math.max(w.get(), nw);
			name.setX((width - nw) / 2);
			name.setY(nh);
			double by = nh + 6, bx = (width - w.get()) / 2;
			p.getChildren().addAll(name, Ui.rect(bx, by, w.get(), h.get(), Color.gray(0.1, alpha.get() / 100.0)),
					Ui.rect(bx + 1, by + 1, (w.get() - 2) * 0.65, h.get() - 2, Color.web("#ff453a", alpha.get() / 100.0)));
		}, w, h, alpha, size, weight);
		return Ui.closeup(p, 160);
	}

	@Override
	protected void commit(Settings s) {
		s.setOverheadHPWidth(w.get());
		s.setOverheadHPHeight(h.get());
		s.setOverheadHPAlpha(alpha.get() / 100.0);
		s.setOverheadFontWeight(weight.get());
		s.setOverheadFontSize(size.get());
	}
}

package application.gui;

import application.setting.Settings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.transform.Scale;

final class UnitListPage extends Page {
	private IntegerProperty nameAlpha, gW, gH, gA, rW, rH, rA, petMax, petA;
	private BooleanProperty petLimit;

	UnitListPage() {
		super("Unit frames", "Group, Raid, Pet");
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		f.section("General");
		nameAlpha = f.slider("Name plate opacity", 50, 100, pct(s.getGroup_nameBg_alpha()), 1, "%").value;

		f.section("Group");
		gW = f.slider("Width", 131, 227, s.getGroup_hp_width(), 2, " px").value;
		gH = f.slider("Height", 11, 29, s.getGroup_hp_height(), 2, " px").value;
		gA = f.slider("Opacity", 80, 100, pct(s.getGroupHPAlpha()), 1, "%").value;

		f.section("Raid");
		rW = f.slider("Width", 119, 227, s.getRaid_hp_width(), 2, " px").value;
		rH = f.slider("Height", 9, 29, s.getRaid_hp_height(), 2, " px").value;
		rA = f.slider("Opacity", 80, 100, pct(s.getRaidHPAlpha()), 1, "%").value;

		f.section("Pet");
		petLimit = f.toggle("Limit list height", s.isPetListSizeLimit()).value;
		petMax = f.slider("Maximum height", 180, 330, s.getPetListSize(), 1, " px").disableIf(petLimit.not()).value;
		petA = f.slider("Opacity", 80, 100, pct(s.getPetListAlpha()), 1, "%").value;
	}

	private static int pct(double v) {
		return (int) Math.round(v * 100);
	}

	// Every list is one column of entries: a dark name plate with the health bar directly under it.
	private static final double PLATE = 16, GAP = 7;

	@Override
	protected Node preview(Hud hud) {
		Pane p = new Pane();
		Ui.watch(() -> {
			p.getChildren().clear();
			double x = 0;
			column(p, x, "Group", 5, gW.get(), gH.get(), gA.get(), 13);
			column(p, x += gW.get() + 28, "Raid", 6, rW.get(), rH.get(), rA.get(), 11);

			// Pet list: control icons and pet-point beads on top, then raid-sized entries.
			x += rW.get() + 28;
			caption(p, x, "Pet");
			for (int i = 0; i < 5; i++) p.getChildren().add(Ui.rect(x + 4 + i * 23, 0, 18, 18, Color.web("#b9892f")));
			for (int i = 0; i < 8; i++) p.getChildren().add(new Circle(x + 30 + i * 9, 25, 2.5, Color.web("#b9892f")));
			Pane pets = new Pane();
			pets.relocate(x, 32);
			double pitch = PLATE + rH.get() + GAP, natural = 8 * pitch - GAP;
			for (int i = 0; i < 8; i++) entry(pets, 0, i * pitch, rW.get(), rH.get(), petA.get(), 11);
			if (petLimit.get()) { // the game squeezes the whole list into the limit instead of cutting it off
				if (natural > petMax.get()) pets.getTransforms().add(new Scale(1, petMax.get() / natural));
				Line cut = new Line(x - 6, 32 + petMax.get(), x + rW.get() + 6, 32 + petMax.get());
				cut.setStroke(Color.web("#e0a23a"));
				cut.getStrokeDashArray().addAll(4.0, 4.0);
				p.getChildren().add(cut);
			}
			p.getChildren().add(pets);
		}, nameAlpha, gW, gH, gA, rW, rH, rA, petLimit, petMax, petA);
		return Ui.closeup(p, 380);
	}

	private void column(Pane p, double x, String title, int n, double w, double h, int alpha, double font) {
		caption(p, x, title);
		for (int i = 0; i < n; i++) entry(p, x, i * (PLATE + h + GAP), w, h, alpha, font);
	}

	private static void caption(Pane p, double x, String title) {
		Text t = new Text(x, -12, title.toUpperCase());
		t.setFont(Font.font("GG Bold", 10));
		t.setFill(Color.web("#7d8084"));
		p.getChildren().add(t);
	}

	private void entry(Pane p, double x, double y, double w, double h, int alpha, double font) {
		Text name = new Text(x + 18, y + PLATE - 4, "Blighted One");
		name.setFont(Font.font("GG Medium", font));
		name.setFill(Color.web("#d6d6d6"));
		p.getChildren().addAll(Ui.rect(x, y, w, PLATE, Color.gray(0.08, nameAlpha.get() / 100.0)),
				Ui.rect(x + 5, y + 5, 7, 7, Color.web("#8a8d91")), name,
				Ui.rect(x, y + PLATE, w, h, Color.web("#c0343a", alpha / 100.0)));
	}

	@Override
	protected void commit(Settings s) {
		s.setGroup_nameBg_alpha(nameAlpha.get() / 100.0);
		s.setRaid_nameBg_alpha(nameAlpha.get() / 100.0);
		s.setGroup_hp_width(gW.get());
		s.setGroup_hp_height(gH.get());
		s.setGroupHPAlpha(gA.get() / 100.0);
		s.setRaid_hp_width(rW.get());
		s.setRaid_hp_height(rH.get());
		s.setRaidHPAlpha(rA.get() / 100.0);
		s.setPetListSizeLimit(petLimit.get());
		s.setPetListSize(petMax.get());
		s.setPetListAlpha(petA.get() / 100.0);
	}
}

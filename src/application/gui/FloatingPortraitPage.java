package application.gui;

import application.setting.Settings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

final class FloatingPortraitPage extends Page {
	private IntegerProperty pct, nameAlpha, bgAlpha, dSize, dGap, dCol;
	private BooleanProperty mana, debuffs;

	FloatingPortraitPage() {
		super("Unit frames", "Floating Portrait");
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		f.section("Status bar");
		pct = f.slider("Size", 28, 100, Hud.pctFromHp(s.getFloatingPortrait_hp_height()), 8, "%").value;
		nameAlpha = f.slider("Name plate opacity", 0, 100, (int) Math.round(s.getNameplate_alpha() * 100), 1, "%").value;
		bgAlpha = f.slider("Background opacity", 20, 100, s.getFloatingPortrait_bg_alpha(), 1, "%").value;
		mana = f.toggle("Show mana and stamina", s.isFloatingPortrait_show_mana()).value;

		f.section("Debuffs");
		debuffs = f.toggle("Show debuffs", s.getFloatingPortrait_buff_filter() != 0).value;
		dSize = f.slider("Icon size", 19, 49, s.getFloatingPortrait_buff_size(), 1, " px").disableIf(debuffs.not()).value;
		dGap = f.slider("Gap", 0, 5, s.getFloatingPortrait_buff_spacing(), 1, " px").disableIf(debuffs.not()).value;
		dCol = f.slider("Icons per row", 5, 20, s.getFloatingPortrait_buff_column(), 1, "").disableIf(debuffs.not()).value;
	}

	@Override
	protected Node preview(Hud hud) {
		Pane p = new Pane();
		Ui.watch(() -> {
			p.getChildren().clear();
			int hp = Hud.hpFromPct(pct.get());
			double w = hp * 190 / 35.0, y = 0; // calibrated: at 44% (hp 35) the bar is as wide as 10 default 19px debuffs
			Text name = new Text("Thoth-Amon");
			name.setFont(Font.font("GG Medium", 14));
			name.setFill(Color.WHITE);
			double nh = 20;
			p.getChildren().add(Ui.rect(0, y, w, nh, Color.gray(0, nameAlpha.get() / 100.0)));
			name.setX((w - name.getLayoutBounds().getWidth()) / 2);
			name.setY(y + 15);
			p.getChildren().add(name);
			y += nh;
			p.getChildren().add(Ui.rect(0, y, w, hp, Color.gray(0, bgAlpha.get() / 100.0)));
			p.getChildren().add(Ui.rect(2, y + 2, (w - 4) * 0.7, hp - 4, Color.web("#c0392b")));
			y += hp;
			if (mana.get()) { // in game the row is split mana | stamina; one bar reads cleaner here
				p.getChildren().add(Ui.rect(0, y, w, 7, Color.web("#2f7d4f")));
				y += 7;
			}
			if (debuffs.get()) { // centred rows; a few extra icons show where the row wraps
				double pitch = dSize.get() + dGap.get();
				for (int n = dCol.get() + 3, k = 0; k < n; k++) {
					int r = k / dCol.get(), inRow = Math.min(dCol.get(), n - r * dCol.get());
					p.getChildren().add(Ui.rect(w / 2 - inRow * pitch / 2 + (k % dCol.get()) * pitch, y + 4 + r * pitch,
							dSize.get(), dSize.get(), Color.web("#7d5a94")));
				}
			}
		}, pct, nameAlpha, bgAlpha, mana, debuffs, dSize, dGap, dCol);
		return Ui.closeup(p, 240);
	}

	@Override
	protected void commit(Settings s) {
		s.setFloatingPortrait_hp_height(Hud.hpFromPct(pct.get()));
		s.setNameplate_alpha(nameAlpha.get() / 100.0);
		s.setFloatingPortrait_bg_alpha(bgAlpha.get());
		s.setFloatingPortrait_show_mana(mana.get());
		s.setFloatingPortrait_buff_filter(debuffs.get() ? 1 : 0);
		s.setFloatingPortrait_buff_size(dSize.get());
		s.setFloatingPortrait_buff_spacing(dGap.get());
		s.setFloatingPortrait_buff_column(dCol.get());
	}
}

package application.gui;

import application.setting.Settings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

final class BuffIconsPage extends Page {
	private IntegerProperty size, gap, cols, plateAlpha;
	private ObjectProperty<Color> stackColor, timerColor;
	private ObjectProperty<String> stackWeight, timerLayout;
	private ObjectProperty<Boolean> timerBold;
	private ObjectProperty<Integer> stackLoc;

	BuffIconsPage() {
		super("HUD", "Buff Icons");
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		f.section("Top buff icons");
		size = f.slider("Icon size", 31, 119, s.getTop_buff_size(), 1, " px").value;
		gap = f.slider("Gap", 0, 5, s.getTop_buff_spacing(), 1, " px").value;
		cols = f.slider("Icons per row", 10, 40, s.getTop_buff_column(), 1, "").value;

		f.tab("Stack count"); // shares one card with Timer: both have the same three rows
		stackColor = f.color("Color", s.getStackColor()).value;
		stackWeight = f.pick("Weight", s.getStackWeight(), new String[] { "Medium", "Bold" }).value;
		stackLoc = f.pick("Position", s.getBuff_stack_loc(), new Integer[] { 0, 1 }, "On icon", "Above icon").value;

		f.tab("Timer");
		timerColor = f.color("Color", s.getBuffTimerColor()).value;
		timerBold = f.pick("Weight", s.isBuffTimerBold(), new Boolean[] { false, true }, "Medium", "Bold").value;
		timerLayout = f.pick("Position", s.getTimerLayout(), new String[] { "On", "Below" }, "On icon", "Below icon").value;

		f.section("Text plate");
		plateAlpha = f.slider("Background opacity", 0, 100, (int) Math.round(s.getStackPlateAlpha() * 100), 1, "%")
				.hint("Shared by the stack count and the timer. Text placed on the icon has no plate.").value;

		hud.tbSize.bind(size);
		hud.tbGap.bind(gap);
		hud.tbCol.bind(cols);
	}

	@Override
	protected Node preview(Hud hud) {
		Pane p = new Pane();
		Ui.watch(() -> {
			p.getChildren().clear();
			double sz = size.get(), pitch = sz + gap.get(), above = 18;
			Font stackFont = Font.font("Bold".equals(stackWeight.get()) ? "GG Bold" : "GG Medium", 13);
			Font timerFont = Font.font(timerBold.get() ? "GG Bold" : "GG Medium", 12);
			String[] stacks = { "x3", "x12", "" }, timers = { "8s", "1m", "24s" };
			Color plate = Color.gray(0, plateAlpha.get() / 100.0);
			boolean stackOn = stackLoc.get() == 0, timerOn = "On".equals(timerLayout.get());
			for (int i = 0; i < 3; i++) {
				double x = i * pitch, y = above;
				Rectangle icon = Ui.rect(x, y, sz, sz, Color.web("#5d6168"));
				icon.setArcWidth(4);
				icon.setArcHeight(4);
				p.getChildren().add(icon);
				if (!stacks[i].isEmpty()) { // on the icon: top-right, no plate · above: centred on a plate
					Text t = text(stacks[i], stackFont, stackColor.get());
					double tw = t.getLayoutBounds().getWidth();
					t.setX(stackOn ? x + sz - tw - 3 : x + (sz - tw) / 2);
					t.setY(stackOn ? y + 14 : y - 4);
					if (!stackOn) p.getChildren().add(Ui.rect(x, y - 16, sz, 15, plate));
					p.getChildren().add(t);
				}
				Text t = text(timers[i], timerFont, timerColor.get());
				t.setX(x + (sz - t.getLayoutBounds().getWidth()) / 2);
				t.setY(timerOn ? y + sz - 4 : y + sz + 13);
				if (!timerOn) p.getChildren().add(Ui.rect(x, y + sz + 1, sz, 15, plate));
				p.getChildren().add(t);
			}
		}, size, gap, stackColor, stackWeight, stackLoc, plateAlpha, timerColor, timerBold, timerLayout);
		return new VBox(10, hud.screen(Hud.Part.TOP_BUFFS), Ui.closeup(p, 170));
	}

	private static Text text(String s, Font f, Color c) {
		Text t = new Text(s);
		t.setFont(f);
		t.setFill(c);
		return t;
	}

	@Override
	protected void commit(Settings s) {
		s.setTop_buff_size(size.get());
		s.setTop_buff_spacing(gap.get());
		s.setTop_buff_column(cols.get());
		s.setStackColor(Ui.hex(stackColor.get()));
		s.setStackWeight(stackWeight.get());
		s.setBuff_stack_loc(stackLoc.get());
		s.setStackPlateAlpha(plateAlpha.get() / 100.0);
		s.setBuffTimerColor(Ui.hex(timerColor.get()));
		s.setBuffTimerBold(timerBold.get());
		s.setTimerLayout(timerLayout.get());
	}
}

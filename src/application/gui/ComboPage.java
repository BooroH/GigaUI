package application.gui;

import application.setting.Settings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;

final class ComboPage extends Page {
	private ObjectProperty<Integer> horizontal;
	private IntegerProperty size, gap, bgAlpha, highlight;

	ComboPage() {
		super("HUD", "Combo Sequencer");
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		f.section("Layout");
		horizontal = f.pick("Direction", s.getIsCSIHorizontal(), new Integer[] { 0, 1 }, "Vertical", "Horizontal").value;
		size = f.slider("Icon size", 47, 83, s.getCsi_size(), 2, " px").value;
		gap = f.slider("Gap", -12, -3, s.getCsi_gap(), 1, " px").hint("Negative values overlap the icon borders").value;
		f.section("Opacity");
		highlight = f.slider("Highlight", 0, 100, (int) Math.round(s.getCsi_highlight_alpha() * 100), 1, "%").value;
		bgAlpha = f.slider("Background", 20, 100, s.getCsi_bg_alpha(), 5, "%").value;
	}

	@Override
	protected Node preview(Hud hud) {
		Pane p = new Pane();
		Ui.watch(() -> {
			p.getChildren().clear();
			// 게임과 같은 구조: 슬롯 크기는 그대로 두고 간격만 슬롯 사이 거리를 바꾼다 (음수면 테두리가 겹친다)
			int sz = size.get(), pitch = sz + gap.get();
			// 배경은 슬롯 경계에서 3px 들어가 있어 간격 -3에서는 사이로 바닥이 보이고, -6부터 겹친다
			int m = 3, in = (sz > 76 ? 10 : sz > 68 ? 9 : sz > 60 ? 8 : sz > 52 ? 7 : 6) + 2; // CSIView의 아이콘 여백 표 + 2
			boolean h = horizontal.get() == 1;
			for (int pass = 0; pass < 2; pass++) // 배경을 먼저 다 깔고 아이콘을 올려야 겹친 배경이 아이콘을 가리지 않는다
				for (int i = 0; i < 4; i++) {
					double x = h ? i * pitch : 0, y = h ? 0 : i * pitch;
					if (pass == 0) {
						p.getChildren().add(Ui.rect(x + m, y + m, sz - m * 2, sz - m * 2, Color.gray(0, bgAlpha.get() / 100.0)));
						continue;
					}
					Rectangle icon = Ui.rect(x + in, y + in, sz - in * 2, sz - in * 2, Color.web("#8e8e93"));
					icon.setArcWidth(4);
					icon.setArcHeight(4);
					p.getChildren().add(icon);
					if (i == 0) {
						Rectangle hi = Ui.rect(x + in - 2, y + in - 2, sz - in * 2 + 4, sz - in * 2 + 4, Color.TRANSPARENT);
						hi.setStroke(Color.web("#ffd60a", highlight.get() / 100.0));
						hi.setStrokeWidth(3);
						p.getChildren().add(hi);
					}
				}
		}, horizontal, size, gap, bgAlpha, highlight);
		return Ui.closeup(p, 340);
	}

	@Override
	protected void commit(Settings s) {
		s.setIsCSIHorizontal(horizontal.get());
		s.setCsi_size(size.get());
		s.setCsi_gap(gap.get());
		s.setCsi_highlight_alpha(highlight.get() / 100.0);
		s.setCsi_bg_alpha(bgAlpha.get());
	}
}

package application.gui;

import java.util.EnumSet;

import application.gui.Hud.Part;
import application.setting.Settings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.scene.Node;

final class PortraitPage extends Page {
	private IntegerProperty pct, bgAlpha, lDist, ly, lSize, lGap, lCol, rDist, ry, rSize, rGap, rCol, totX, totY;
	private ObjectProperty<Boolean> hpBold;
	private ObjectProperty<Integer> filter;
	private BooleanProperty sync;

	PortraitPage() {
		super("Unit frames", "Portraits", true);
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		f.section("General");
		pct = f.slider("Portrait size", 28, 100, Hud.pctFromHp(s.getLPortrait_hp_height()), 8, "%").value;
		bgAlpha = f.slider("Background opacity", 20, 100, s.getLPortrait_bg_alpha(), 1, "%").value;
		hpBold = f.pick("HP text weight", s.isHPLabelBold(), new Boolean[] { false, true }, "Medium", "Bold").value;

		f.section("Left portrait (player)");
		lDist = f.slider("Distance from center", 113, 800, -s.getLPortrait_x(), 1, " px").value;
		ly = f.slider("Move up", 0, 800, s.getLPortrait_y(), 1, " px").value;
		lSize = f.slider("Buff size", 31, 59, s.getLP_buff_size(), 1, " px").value;
		lGap = f.slider("Buff gap", 0, 5, s.getLP_buff_spacing(), 1, " px").value;
		lCol = f.slider("Buffs per row", 5, 20, s.getLP_buff_column(), 1, "").value;

		f.section("Right portrait (target)");
		boolean mirrored = -s.getLPortrait_x() == s.getRPortrait_x() && s.getLPortrait_y() == s.getRPortrait_y()
				&& s.getLP_buff_size() == s.getRP_buff_size() && s.getLP_buff_spacing() == s.getRP_buff_spacing()
				&& s.getLP_buff_column() == s.getRP_buff_column();
		sync = f.toggle("Mirror left portrait", mirrored).hint("Uses the left portrait's position and buff layout").value;
		rDist = f.slider("Distance from center", 113, 800, s.getRPortrait_x(), 1, " px").disableIf(sync).value;
		ry = f.slider("Move up", 0, 800, s.getRPortrait_y(), 1, " px").disableIf(sync).value;
		rSize = f.slider("Buff size", 31, 59, s.getRP_buff_size(), 1, " px").disableIf(sync).value;
		rGap = f.slider("Buff gap", 0, 5, s.getRP_buff_spacing(), 1, " px").disableIf(sync).value;
		rCol = f.slider("Buffs per row", 5, 20, s.getRP_buff_column(), 1, "").disableIf(sync).value;
		filter = f.pick("Show effects", s.getRP_buff_filter() == 1 ? 1 : 3, new Integer[] { 1, 3 },
				"Hostile only", "Hostile and friendly").value;

		f.section("Target of target");
		totX = f.slider("Move right", -300, 300, s.getTargetOfTargetX() / 2, 1, " px").hint("From the target portrait's center").value;
		totY = f.slider("Spacing", -60, 60, s.getToT_layout_top(), 1, " px").hint("Gap below the portraits; raises both portraits").value;

		mirror(sync.get());
		sync.addListener((o, was, on) -> mirror(on));

		hud.portraitPct.bind(pct);
		hud.lx.bind(lDist.negate());
		hud.ly.bind(ly);
		hud.lbSize.bind(lSize);
		hud.lbGap.bind(lGap);
		hud.lbCol.bind(lCol);
		hud.rx.bind(rDist);
		hud.ry.bind(ry);
		hud.rbSize.bind(rSize);
		hud.rbGap.bind(rGap);
		hud.rbCol.bind(rCol);
		hud.totX.bind(totX);
		hud.totY.bind(totY);
	}

	private void mirror(boolean on) {
		IntegerProperty[] r = { rDist, ry, rSize, rGap, rCol }, l = { lDist, ly, lSize, lGap, lCol };
		for (int i = 0; i < r.length; i++) {
			if (on) r[i].bind(l[i]);
			else r[i].unbind();
		}
	}

	@Override
	protected Node preview(Hud hud) {
		// 탭 순서대로: General(전부), Left portrait, Right portrait, Target of target
		return hud.screen(form.tab, EnumSet.of(Part.PORTRAIT_L, Part.PORTRAIT_R, Part.TOT), EnumSet.of(Part.PORTRAIT_L),
				EnumSet.of(Part.PORTRAIT_R), EnumSet.of(Part.TOT));
	}

	@Override
	protected void commit(Settings s) {
		s.setLPortrait_hp_height(Hud.hpFromPct(pct.get()));
		s.setLPortrait_bg_alpha(bgAlpha.get());
		s.setHPLabelBold(hpBold.get());
		s.setLPortrait_x(-lDist.get());
		s.setLPortrait_y(ly.get());
		s.setLP_buff_size(lSize.get());
		s.setLP_buff_spacing(lGap.get());
		s.setLP_buff_column(lCol.get());
		s.setRPortrait_x(rDist.get());
		s.setRPortrait_y(ry.get());
		s.setRP_buff_size(rSize.get());
		s.setRP_buff_spacing(rGap.get());
		s.setRP_buff_column(rCol.get());
		s.setRP_buff_filter(filter.get());
		s.setTargetOfTargetX(totX.get() * 2);
		s.setToT_layout_top(totY.get());
	}
}

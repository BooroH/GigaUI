package application.gui;

import java.util.EnumSet;

import application.gui.Hud.Part;
import application.setting.Settings;
import javafx.beans.binding.Bindings;
import javafx.beans.binding.BooleanBinding;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.scene.Node;
import javafx.scene.control.Label;

final class ActionBarPage extends Page {
	private ObjectProperty<Integer> row, col;
	private IntegerProperty size, gap, y, alpha, miniCount, miniSize, miniGap, miniX, miniY, sideSize;
	private BooleanProperty hideEmpty, miniHide;
	private BooleanBinding miniAllowed;

	ActionBarPage() {
		super("HUD", "Action Bar", true);
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		f.section("Bottom bar");
		row = f.pick("Rows", s.getBottomBar_row(), new Integer[] { 2, 3 }).value;
		col = f.pick("Columns", s.getBottomBar_column(), new Integer[] { 15, 17, 19, 21, 22, 23, 25, 27, 29 }).value;
		size = f.slider("Slot size", 47, 83, s.getSlot_size(), 2, " px").value;
		gap = f.slider("Gap", -15, 0, s.getIcon_spacing(), 1, " px").hint("space between slots").value;
		y = f.slider("Move up", 0, 800, s.getBottomBar_Pos_Y(), 1, " px").value;
		hideEmpty = f.toggle("Hide empty slots", s.isHideEmptySlots()).value;

		// 22 columns only exists as a 3-row layout.
		Runnable fix22 = () -> { if (col.get() == 22 && row.get() < 3) col.set(23); };
		row.addListener(o -> fix22.run());
		col.addListener(o -> fix22.run());
		BooleanBinding is3x22 = Bindings.createBooleanBinding(() -> row.get() == 3 && col.get() == 22, row, col);
		Label caution = f.note("3 × 22 uses different keybind rules than the other layouts.");
		caution.visibleProperty().bind(is3x22);
		caution.managedProperty().bind(is3x22);

		// Mini bar only fits next to narrow layouts.
		miniAllowed = Bindings.createBooleanBinding(() -> col.get() <= 17 || (col.get() <= 27 && row.get() <= 2), row, col);
		f.section("Mini bar");
		miniCount = f.slider("Columns", 0, 5, miniAllowed.get() ? s.getMiniSlot_count() : 0, 1, "")
				.disableIf(miniAllowed.not())
				.hintIf("Unavailable with 29 columns, or 3 rows of 19+ columns", miniAllowed.not()).value; // 막혔을 때만 이유를 보여준다
		miniAllowed.addListener((o, was, ok) -> { if (!ok) miniCount.set(0); });
		BooleanBinding miniOff = miniAllowed.not().or(miniCount.isEqualTo(0));
		miniSize = f.slider("Slot size", 31, 83, s.getMiniSlot_size(), 2, " px").disableIf(miniOff).value;
		miniGap = f.slider("Gap", -15, 0, s.getMiniSlot_spacing(), 1, " px").disableIf(miniOff).value;
		miniX = f.slider("Move right", -1000, 1000, s.getMiniSlot_pos_x(), 1, " px").disableIf(miniOff).hint("From screen center").value;
		miniY = f.slider("Move up", 0, 800, s.getMiniSlot_pos_y(), 1, " px").disableIf(miniOff).value;
		miniHide = f.toggle("Hide empty slots", s.isMiniSlotHide() || s.isHideEmptySlots())
				.disableIf(miniOff.or(hideEmpty)).hint("Follows the bottom bar when that hides empty slots").value;
		hideEmpty.addListener((o, was, on) -> miniHide.set(on));

		f.section("Side bar");
		sideSize = f.slider("Slot size", 31, 83, s.getSidebar_slot_size(), 2, " px").value;

		f.section("General");
		alpha = f.slider("Background opacity", 20, 100, s.getSlot_bg_alpha(), 1, "%").value;

		hud.barRow.bind(row);
		hud.barCol.bind(col);
		hud.slot.bind(size);
		hud.gap.bind(gap);
		hud.barY.bind(y);
		hud.miniCount.bind(Bindings.when(miniAllowed).then(miniCount).otherwise(0));
		hud.miniSize.bind(miniSize);
		hud.miniGap.bind(miniGap);
		hud.miniX.bind(miniX);
		hud.miniY.bind(miniY);
		hud.sideSize.bind(sideSize);
	}

	@Override
	protected Node preview(Hud hud) {
		// 탭 순서대로: Bottom bar, Mini bar, Side bar, General(배경 불투명도는 셋 다에 적용)
		return hud.screen(form.tab, EnumSet.of(Part.BAR), EnumSet.of(Part.MINI), EnumSet.of(Part.SIDE),
				EnumSet.of(Part.BAR, Part.MINI, Part.SIDE));
	}

	@Override
	protected void commit(Settings s) {
		s.setBottomBar_row(row.get());
		s.setBottomBar_column(col.get());
		s.setSlot_size(size.get());
		s.setIcon_spacing(gap.get());
		s.setBottomBar_Pos_Y(y.get());
		s.setHideEmptySlots(hideEmpty.get());
		s.setSlot_bg_alpha(alpha.get());
		s.setMiniSlot_count(miniAllowed.get() ? miniCount.get() : 0);
		s.setMiniSlot_size(miniSize.get());
		s.setMiniSlot_spacing(miniGap.get());
		s.setMiniSlot_pos_x(miniX.get());
		s.setMiniSlot_pos_y(miniY.get());
		s.setMiniSlotHide(miniHide.get());
		s.setSidebar_slot_size(sideSize.get());
	}
}

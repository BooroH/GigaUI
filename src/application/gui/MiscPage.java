package application.gui;

import java.util.EnumSet;

import application.gui.Hud.Part;
import application.setting.Settings;
import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.scene.Node;

final class MiscPage extends Page {
	private static final int[] PANEL_W = { 389, 469, 525, 605 };
	private IntegerProperty shardH, shardX, shardY, minimap, panel;
	private ObjectProperty<Integer> mapType, inven, trader;
	private ObjectProperty<Boolean> menuRight, menuHorizontal;
	private BooleanProperty noMinimap, noHelp, noRank, noXp;

	MiscPage() {
		super("Other", "Misc", true);
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		f.section("Soulshards");
		shardH = f.slider("Size", 24, 44, s.getSoulshard_height(), 2, v -> (100 - Math.round((44 - v) / 0.28f)) + "%").value;
		shardX = f.slider("Move right", -900, 900, s.getSoulshard_x(), 1, " px").value;
		shardY = f.slider("Move up", 0, 800, s.getSoulshard_y(), 1, " px").value;

		f.section("Minimap & Map");
		minimap = f.slider("Minimap size", 228, 404, s.getMinimap_size(), 2, " px").value;
		mapType = f.pick("Map window", s.getIsSimpleMap() == 0 ? 0 : 1, new Integer[] { 0, 1 }, "Default", "Minimal").value;

		f.section("Side panel & inventory");
		int w = s.getSidePanelWidth(), size = w < 469 ? 1 : w < 525 ? 2 : w < 605 ? 3 : 4;
		panel = f.slider("Side panel size", 1, 4, size, 1, "").value;
		int iv = s.getInventory_layout();
		inven = f.pick("Inventory", iv == 1 || iv == 2 ? iv : 3, new Integer[] { 1, 2, 3 }, "8 × 10", "10 × 13", "12 × 15").value;
		trader = f.pick("Trader", s.getTrader_layout() == 1 ? 1 : 2, new Integer[] { 1, 2 }, "10 × 5", "15 × 7").value;

		f.section("Menu icons");
		menuRight = f.pick("Position", s.isMenuIcon_right(), new Boolean[] { false, true }, "Bottom left", "Bottom right").value;
		menuHorizontal = f.pick("Layout", s.isMenuIcon_horizontal(), new Boolean[] { false, true }, "Vertical", "Horizontal").value;

		f.section("Optimize");
		noMinimap = f.toggle("Hide minimap and clock", s.getShowMiniMap() != 1).value;
		noHelp = f.toggle("Hide help button", s.isRemoveHelpButton()).value;
		noRank = f.toggle("Hide rank button", s.isRemoveRankButton()).value;
		noXp = f.toggle("Hide XP bar", s.isRemoveXpBar()).value;

		hud.shardH.bind(shardH);
		hud.shardX.bind(shardX);
		hud.shardY.bind(shardY);
		hud.minimap.bind(minimap);
		hud.showMinimap.bind(noMinimap.not());
		hud.panelW.bind(Bindings.createIntegerBinding(() -> PANEL_W[panel.get() - 1], panel));
		hud.menuRight.bind(menuRight);
		hud.menuHorizontal.bind(menuHorizontal);
	}

	@Override
	protected Node preview(Hud hud) {
		// 탭 순서대로: Soulshards, Minimap & Map, Side panel & inventory, Menu icons, Optimize(그릴 수 있는 건 미니맵뿐)
		return hud.screen(form.tab, EnumSet.of(Part.SHARD), EnumSet.of(Part.MINIMAP), EnumSet.of(Part.PANEL),
				EnumSet.of(Part.MENU), EnumSet.of(Part.MINIMAP));
	}

	@Override
	protected void commit(Settings s) {
		s.setSoulshard_height(shardH.get());
		s.setSoulshard_x(shardX.get());
		s.setSoulshard_y(shardY.get());
		s.setMinimap_size(minimap.get());
		s.setIsSimpleMap(mapType.get());
		s.setSidePanelWidth(PANEL_W[panel.get() - 1]);
		s.setInventory_layout(inven.get());
		s.setTrader_layout(trader.get());
		s.setMenuIcon_right(menuRight.get());
		s.setMenuIcon_horizontal(menuHorizontal.get());
		s.setShowMiniMap(noMinimap.get() ? 0 : 1);
		s.setRemoveHelpButton(noHelp.get());
		s.setRemoveRankButton(noRank.get());
		s.setRemoveXpBar(noXp.get());
	}
}

package application.installer;

import application.util.FileManager;
import application.xmlManager.*;

public class Installer {
	// 게임 폴더 구조 그대로 병합하는 애드온 폴더들. 설치는 이 목록을 복사하고, 제거는 같은 목록으로 복사본만 지운다
	private static final String[] ADDONS = { "Data/Addons/Analyzer", "Data/Addons/Scripts" };

	public static boolean runInstaller(String aocDir) {
		String installPath = aocDir + "/Data/Gui";
		String customizedDir = installPath + "/Customized";

		FileManager.clearFailure();
		// 기존 Customized 폴더 및 파일 삭제
		FileManager.deleteDirectory(customizedDir);
		// 복사
		FileManager.copyFolder("Data/Gui", installPath);
		for (String addon : ADDONS) FileManager.copyFolder(addon, aocDir);
		
		// 하나라도 지우거나 쓰지 못했으면 실패로 알린다 (어디서 막혔는지는 FileManager.failure())
		return FileManager.failure() == null;
	}

	/**
	 * 설치가 넣은 것을 그대로 지운다: Customized 폴더 전체와, 애드온이 게임 폴더에 복사한 파일들.
	 * 애드온 쪽은 파일만 지우고 폴더(Scripts, Default/Flash)는 남긴다.
	 */
	public static boolean runUninstaller(String aocDir) {
		FileManager.clearFailure();
		FileManager.deleteDirectory(aocDir + "/Data/Gui/Customized");
		for (String addon : ADDONS) FileManager.deleteCopies(addon, aocDir);
		return FileManager.failure() == null;
	}

	public static boolean runEditor(String aocDir) {
		String installPath = aocDir + "/Data/Gui";
		String customizedDir = installPath + "/Customized";
		
		FileManager.clearFailure();
		FileManager.deleteDirectory(customizedDir+"/Views/HUD/BottomBar.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/BuffGUI/BuffListViewIcon.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/HUD/CharPortraitLeft.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/HUD/CharPortraitRight.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/CommandTimerBar.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/ComboSequenceIndicator/CSIView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/HUD/FloatingPortraitView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Fonts.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/HUD/HUDView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/MainGUI/InventoryView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/MainGUI/MainSplitView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/MapGUI/MapWindowSkin.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/MapGUI/MinimapView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/OverheadText.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/PetAndFollowerGUI/PetListView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/TeamGUI/TeamListBigEntryView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/TeamGUI/TeamListEntryView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/TradePostGUI/TradePostMainView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/HUD/FloatingShortcutBarH.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/HUD/FloatingShortcutBarV.bxml");	
		FileManager.deleteDirectory(customizedDir+"/Views/HUD/SoulFragmentBar.bxml");
		FileManager.deleteDirectory(customizedDir+"/WindowSkins/Normal.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/MainGUI/SPWearView.bxml");
		FileManager.deleteDirectory(customizedDir+"/TextColors.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/EmoteGUI/EmoteView.bxml");
		FileManager.deleteDirectory(customizedDir+"/Views/EmoteGUI/emotes.bxml");
		
		BottomBar.writeBottomBar(customizedDir);
		BuffListViewIcon.writeBuffListViewIcon(customizedDir);
		CharPortraitLeft.writeCharPortraitLeft(customizedDir);
		CharPortraitRight.writeCharPortraitRight(customizedDir);
		CommandTimerBar.writeCommandTimerBar(customizedDir);
		CSIView.writeCSIView(customizedDir);
		FloatingPortraitView.writeFloatingPortraitView(customizedDir);
		Fonts.writeFonts(customizedDir);
		HUDView.writeHUDView(customizedDir);
		InventoryView.writeInventoryView(customizedDir);
		MainSplitView.writeMainSplitView(customizedDir);
		MapWindowSkin.writeMapWindowSkin(customizedDir);
		MinimapView.writeMinimapView(customizedDir);
		OverheadText.writeOverheadText(customizedDir);
		PetListView.writePetListView(customizedDir);
		TeamListBigEntryView.writeTeamListBigEntryView(customizedDir);
		TeamListEntryView.writeTeamListEntryView(customizedDir);
		TradePostMainView.writeTradePostMainView(customizedDir);
		FloatingShortcutBarH.writeFloatingShortcutBarH(customizedDir);
		FloatingShortcutBarV.writeFloatingShortcutBarV(customizedDir);
		SoulFragmentBar.writeSoulFragmentBar(customizedDir);
		WindowSkins.writeWindowSkins(customizedDir);
		SPWearView.writeSPWearView(customizedDir);
		TextColors.writeTextColors(customizedDir);
		EmoteView.writeEmoteView(customizedDir);
		Emotes.writeEmotes(customizedDir);
		
		// 하나라도 지우거나 쓰지 못했으면 실패로 알린다 (어디서 막혔는지는 FileManager.failure())
		return FileManager.failure() == null;
	}
}

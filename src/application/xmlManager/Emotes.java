package application.xmlManager;

import application.setting.EmoteLayout;
import application.setting.EmoteLayout.Item;
import application.setting.EmoteLayout.Section;
import application.setting.Settings;
import application.util.FileManager;

public class Emotes {
	
	public static void writeEmotes(String customizedDir) {
		Settings settings = Settings.getInstance();
		String defaultDir = "/Views/EmoteGUI/emotes.xml";
		
		String sourceDir = "Data/format" + defaultDir;
		String targetDir = customizedDir + defaultDir;

		FileManager.copyFile(sourceDir, targetDir);
		String content = FileManager.fileToString(targetDir);

		// 버튼마다 EmoteGroup 하나: link의 번호가 EmoteView.xml의 GroupButton 번호와 같아야 버튼과 명령이 짝이 맞는다.
		// 그래서 EmoteView와 같은 순서로 센다: 실행 버튼을 놓인 순서대로 먼저, 그다음 옵션의 선택지를 차례로
		EmoteLayout l = EmoteLayout.decode(settings.getEmoteViewLayout());
		StringBuilder groups = new StringBuilder();
		int no = 0;
		for (Section s : l.sections())
			for (Item it : s.buttons()) group(groups, ++no, it.custom() ? it.cmd() : command(l, it.id(), 0));
		for (String id : l.items) {
			Item it = l.item(id);
			if (it.option()) for (int c = 0; c < it.choices().length; c++) group(groups, ++no, command(l, it.id(), c));
		}
		content = content.replace("var_emote_groups", groups);

		FileManager.stringToFile(targetDir, content);

	}

	/** 버튼 하나의 EmoteGroup. 명령이 없으면(아직 정해지지 않은 기능) 쓰지 않는다: 버튼은 보이지만 눌러도 아무 일이 없다 */
	private static void group(StringBuilder sb, int no, String cmd) {
		if (cmd == null) return;
		sb.append("\t\t<EmoteGroup link=\"GroupButton").append(no)
				.append("\" display_name=\"&lt;localized token=TXT_Positive category=Emotes /&gt;\">\n\t\t\t<Emote cmd_name=\"")
				.append(EmoteView.xml(cmd)).append("\"/>\n\t\t</EmoteGroup>\n");
	}

	/** 내장 기능이 실행할 채팅 명령('/' 없이). choice는 옵션에서 몇 번째 선택지인지(0부터), 실행 버튼은 0 */
	private static String command(EmoteLayout l, String id, int choice) {
		switch (id) {
		case "analyzer":
			return "GigaUI_Analyzer.txt";
		case "simulator":
			return "GigaUI_Simulator.txt"; // TODO 확인: 시뮬레이터를 여는 스크립트 이름
		case "logcombat":
			return choice == 0 ? "logcombat on" : "logcombat off";
		case "show_castbar":
			return choice == 0 ? "setoption DisplayTimerBar 1" : "setoption DisplayTimerBar 0";
		case "particles": // All, Raid, Self 순서. 값 2는 쓰지 않는다
			return "setoption SpellEffect_DisplayLevel " + (choice == 2 ? 3 : choice);
		case "volume": // 저장값은 0~100(%), 게임은 0~1을 받는다
			return "setoption AudioVolumeMaster " + l.volume.get(choice) / 100.0;
		case "ally_overhead":
			return choice == 0 ? "allyOverhead_on.txt" : "allyOverhead_off.txt";
		default:
			return null; // TODO: particles, overhead_hp, overhead_text의 명령
		}
	}
}
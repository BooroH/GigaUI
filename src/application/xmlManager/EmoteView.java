package application.xmlManager;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import application.setting.EmoteLayout;
import application.setting.EmoteLayout.Block;
import application.setting.EmoteLayout.Item;
import application.setting.EmoteLayout.Section;
import application.setting.Settings;
import application.util.FileManager;

public class EmoteView {

	public static void readEmoteView(String customizedDir) {

		Settings settings = Settings.getInstance();
		String defaultDir = "/Views/EmoteGUI/EmoteView.xml";
		
		String fullDir = customizedDir + defaultDir;
		String content = FileManager.fileToString(fullDir);

		Matcher m;
		Pattern p;
		
		p = Pattern.compile("<!--([01]\\|\\d+x\\d+\\|(?:A|44|56)\\|\\S*?)-->");
		m = p.matcher(content);
		if (m.find()) {
			settings.setEmoteViewLayout(m.group(1));
		}

	}

	public static void writeEmoteView(String customizedDir) {
		Settings settings = Settings.getInstance();
		String defaultDir = "/Views/EmoteGUI/EmoteView.xml";
		
		String sourceDir = "Data/format" + defaultDir;
		String targetDir = customizedDir + defaultDir;

		FileManager.copyFile(sourceDir, targetDir);
		String content = FileManager.fileToString(targetDir);
		
		String emoteViewLayout = settings.getEmoteViewLayout();
		content = content.replaceAll("var_layout_comment", "<!--" + emoteViewLayout + "-->");

		// ── 설정 문자열을 풀어서 XML에 쓸 값들을 받는다 ──
		EmoteLayout l = EmoteLayout.decode(emoteViewLayout);
		l.text.set(settings.getFontSize()); // 반드시 먼저: 아래 값들이 글자 크기로 계산된다. 빼면 Auto 슬롯과 버튼 배치가 프리뷰와 어긋난다

		boolean showList = l.shows(Block.LIST); // 이모트 목록(드롭다운)을 넣을지
		int cols = l.effCols();                 // 패널 폭 = 슬롯 열 수. 버튼 글자가 안 들어가면 유저가 고른 값보다 넓다
		int rows = l.slotRows.get();            // 슬롯 행 수. 0이면 슬롯을 넣지 않는다
		int slot = l.slotPx();                  // 슬롯 크기 44 또는 56 (Auto는 여기서 이미 풀려 있다)
		                                        //   → gfx/emote/slot_{slot}x{slot}.png, oor_{slot}x{slot}.png, slot_size는 Point(slot-1, slot-1)
		int width = l.width();                  // 패널 안쪽 폭(px) = cols * slot
		int btnPerRow = l.perRow();             // 실행 버튼을 한 줄에 몇 개 놓을지
		boolean optWide = l.wide();             // true: "이름 + 선택지"를 한 줄에, 옵션 하나를 한 줄에 / false: 이름 한 줄 + 선택지 한 줄

		// 켜진 기능을 유저가 놓은 순서대로, 종류별로 나눈다
		List<Section> sections = l.sections(); // action buttons in groups, each with its title: Addons first, then the custom groups
		int actionCount = 0;
		for (Section s : sections) actionCount += s.buttons().size();
		List<Item> options = new ArrayList<>(); // 설정 버튼. it.id()로 분기하고 it.label()이 이름, it.choices()가 선택지 글자들
		for (String id : l.items) {
			Item it = l.item(id);
			if (it.option()) options.add(it);
		}
		// 블록은 Block.values() 순서(LIST, SLOTS, ACTIONS, OPTIONS)로 쌓는다. 비어 있는 블록은 건너뛴다:
		//   showList / rows > 0 / !actions.isEmpty() / !options.isEmpty()
		// it.label()과 it.cmd()는 유저가 입력한 그대로라 XML에 넣을 때 이스케이프(&, <, >, ")가 필요하다
		
		String emoteListView= "";
		if(showList) {
			emoteListView = "\t<DropdownMenu view_tooltip_text=\"&lt;localized token=TXT_Allemotes category=Emotes /&gt;\" name=\"FullEmoteList\" var_emostList_size layout_borders=\"Rect(-3,0,-7,-4)\"/>";
		}
		content = content.replace("var_emoteList_view", emoteListView);
		
		//슬롯,oor사이즈
		content = content.replace("var_slot_img", "slot_"+String.valueOf(slot)+"x"+String.valueOf(slot)+".png");
		content = content.replace("var_oor_img", "oor_"+String.valueOf(slot)+"x"+String.valueOf(slot)+".png");
		content = content.replace("var_slot_size", String.valueOf(slot-1));
		
		// 드롭다운의 최소 폭(약 150px)보다 좁은 패널에서만 폭을 묶는다. 그 밖에는 창에 맞춰 늘린다
		String emoteListSize = width < 150 ? "max_size_limit=\"Point(" + (width + 9) + ",40)\"" : "max_size_extend=\"Point(COORD_MAX,0)\"";
		content = content.replace("var_emostList_size", emoteListSize);
		
		StringBuilder grid = new StringBuilder();
		if (rows > 0) {
			for (int r = 0; r < rows; r++) {
				grid.append("\t<ShortcutView name=\"LeftBar").append(r + 1)
						.append("\"\n\t\tfirst_slot=\"").append(10006 + r * cols)
						.append("\"\n\t\tslot_count=\"").append(cols)
						.append("\"\n\t/>\n");
			}
		}
		
		content = content.replace("var_slot_view", grid);
		
		// 실행 버튼과 설정 버튼(옵션)을 ButtonGrid 하나에 담는다. emotes.xml의 명령이 ButtonGrid 안의 GroupButton에만 연결되기 때문이다.
		// 버튼 번호는 실행 버튼부터 매기고 옵션의 선택지가 그 뒤를 잇는다: emotes.xml의 EmoteGroup link와 같은 순서여야 한다
		StringBuilder btns = new StringBuilder();
		Set<Integer> widths = new TreeSet<>(); // every button width in use: each becomes one template, so a button only names its template
		int rowH = (int) l.btnSize() + 11; // 엔진이 1을 더한다: 글자 14px에서 줄 높이 26px
		// When every option name shares one column width, that size is declared once on the OptName template instead of on each name
		double nameCol = l.nameCol();
		boolean shared = optWide && nameCol > 0;
		int sharedCell = (int) Math.ceil(nameCol) + 14;
		content = content.replace("var_name_size", shared ? cell(sharedCell - 1, rowH) : "");
		if (actionCount > 0 || !options.isEmpty()) {
			int no = actionCount; // 옵션의 버튼 번호는 실행 버튼 다음부터. 화면에서는 옵션이 위지만 번호는 emotes.xml과 같아야 한다
			// 옵션: 켜진 옵션이 모두 한 줄에 들어가면 "이름 + 선택지"를 한 줄로, 아니면 이름 한 줄 + 선택지 한 줄로 쌓는다
			int per = l.optPerRow(), placed = 0, cellW = width / per; // options per row: 2 when each fits in half the panel
			for (Item it : options) {
				int n = it.choices().length, rest = cellW;
				if (optWide) { // 한 줄: 이름 칸은 글자 폭 + 14px, 남은 폭을 선택지들이 나눠 갖는다 (프리뷰와 같은 계산)
					int nameCell = shared ? sharedCell : (int) Math.ceil(EmoteLayout.measure(it.label(), EmoteLayout.NAME_FONT, l.nameSize())) + 14;
					rest -= nameCell;
					if (placed % per == 0) btns.append("\t\t<View view_layout=\"horizontal\">\n"); // a new row starts
					btns.append("\t\t\t<TextView template:source=\"OptName\" value=\"").append(it.label()).append('"').append(shared ? "" : cell(nameCell - 1, rowH)).append("/>\n");
				} else { // 두 줄: 이름이 한 줄을 차지하고(기본이 가운데 정렬) 선택지 줄이 그 아래에 온다
					btns.append("\t\t<TextView value=\"").append(it.label()).append("\"/>\n\t\t<View view_layout=\"horizontal\">\n");
				}
				for (String c : it.choices()) button(btns, widths, ++no, rest / n - 1, c);
				if (++placed % per == 0) btns.append("\t\t</View>\n"); // the row is full
			}
			if (placed % per != 0) // odd count: an empty cell fills the right half so the last option stays in the left half
				btns.append("\t\t\t<TextView value=\"\"").append(cell(cellW - 1, rowH)).append("/>\n\t\t</View>\n");

			// 실행 버튼(옵션 아래에 놓인다). 묶음마다 제목 한 줄, 그 아래에 btnPerRow개씩 끊은 가로 줄. 줄마다 실제 개수로 폭을 나눠서, 칸 전체가 클릭 영역이 되게 한다
			no = 0; // numbering starts at 1 and runs on across the groups
			for (Section s : sections) {
				btns.append("\t\t<TextView value=\"").append(xml(s.title())).append("\"/>\n"); // group title, centered on its own line
				List<Item> acts = s.buttons();
				for (int i = 0; i < acts.size(); i += btnPerRow) {
					int n = Math.min(btnPerRow, acts.size() - i);
					btns.append("\t\t<View view_layout=\"horizontal\">\n");
					for (int k = i; k < i + n; k++) button(btns, widths, ++no, width / n - 1, xml(acts.get(k).label()));
					btns.append("\t\t</View>\n");
				}
			}
			btns.insert(0, "\t<View name=\"ButtonGrid\" view_layout=\"vertical\">\n").append("\t</View>\n");
		}
		// One size template per button width in use. The font is on the unnamed ClearButton template in the format file
		StringBuilder sizes = new StringBuilder();
		for (int w : widths)
			sizes.append("\t<template:ClearButton template:source=\"ClearButton\" template:name=\"Btn").append(w).append('"').append(cell(w, rowH)).append("/>\n");
		content = content.replace("var_btn_templates", sizes);
		content = content.replace("var_buttonGrid_view", btns);

		FileManager.stringToFile(targetDir, content);
	}
	
	/** XML 속성값에 넣을 수 있게 특수 문자를 바꾼다. 유저가 지은 버튼 이름에 쓴다 */
	static String xml(String s) {
		return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
	}
	
	/** One command button. Its size comes from the template "Btn" + width, which is declared once per width in use. */
	private static void button(StringBuilder sb, Set<Integer> widths, int no, int w, String label) {
		widths.add(w);
		sb.append("\t\t\t<Button name=\"GroupButton").append(no).append("\" template:source=\"Btn").append(w).append("\" label=\"").append(label).append("\"/>\n");
	}

	/**
	 * Size attributes that pin a view to exactly {@code w} px wide. The engine needs both: min_size_limit is only the floor
	 * a view may be squeezed to when its row is tight, min_size_extend is what widens it when the row has room.
	 */
	private static String cell(int w, int h) {
		return " min_size_limit=\"Point(" + w + ',' + h + ")\" min_size_extend=\"Point(" + w + ",-1)\"";
	}
}
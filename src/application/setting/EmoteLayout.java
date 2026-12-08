package application.setting;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/**
 * 이모트 패널의 배치 모델(core). 설정 문자열을 풀고 묶으며, 그 설정으로 패널이 어떻게 놓이는지를 계산한다.
 *
 * <p>패널은 위에서 아래로 쌓이는 블록 네 종류로 이뤄지고 순서는 고정이다: 이모트 목록, 스킬 슬롯, 설정 버튼, 실행 버튼.
 * 모든 블록은 패널 폭을 꽉 채운다. 폭은 "슬롯 몇 칸"으로 정하므로 슬롯이 항상 폭에 딱 맞는다.
 *
 * <p>역할 구분: 이 클래스는 엔진이 감당하는 한도(CAP_*)와 구조가 깨지지 않게 하는 안전장치만 가진다.
 * 유저에게 어디까지 고르게 할지(슬라이더 범위, 이름 길이, 버튼 개수)와 편집 동작은 gui의 EmotePanelPage가 정한다.
 * 그래서 화면의 선택지를 바꿀 때 이 파일을 열 일이 없고, 화면 범위 밖의 값이 프로필로 들어와도 한도 안이면 그대로 처리한다.
 *
 * <p>Settings에는 {@link #encode()}가 만드는 문자열 하나(emoteViewLayout)만 오간다. xmlManager는
 * {@link #decode(String)}로 되살려 {@link Block} 순서대로, {@link #shows}인 블록만 XML로 내보내면 된다.
 */
public final class EmoteLayout {
	/** 선언 순서가 곧 패널에서 쌓이는 순서다. */
	public enum Block { LIST, SLOTS, OPTIONS, ACTIONS }

	// 엔진 한도: 깨진 문자열이나 손으로 고친 값이 XML을 망가뜨리지 않게 막는 상한. 화면의 선택 범위와는 무관하게 넉넉히 잡는다.
	private static final int CAP_COLS = 16, CAP_ROWS = 16, CAP_CUSTOM = 32, CAP_LABEL = 32, CAP_CMD = 255;
	// 슬롯 한 칸의 화면 크기(px). 프레임 이미지가 gfx/emote에 이 두 크기로만 있다(slot_44x44, slot_56x56).
	public static final int SMALL = 44, LARGE = 56;
	// AUTO: 슬롯 크기를 Text size에서 정한다. 스케일 프리셋이 130%부터 Text size 4 이상을 쓰므로, 프리셋에 이모트 항목을
	// 따로 두지 않아도 큰 배율에서는 큰 슬롯이 된다. 글자 버튼도 Text size로 커지니 가장 가까운 기준이기도 하다.
	public static final int AUTO = 0, AUTO_LARGE_FROM = 4;

	/**
	 * 패널에 넣을 수 있는 기능 하나. {@code choices}가 없으면 누르면 바로 실행되는 버튼(ACTIONS 블록),
	 * 있으면 "이름 + 선택지 버튼들" 한 줄(OPTIONS 블록)이다.
	 * {@code id}는 저장 형식에 그대로 쓰이므로 한번 정하면 바꾸지 않는다.
	 * {@code cmd}는 사용자 정의 버튼만 갖는다: XML의 cmd_name에 그대로 들어갈 채팅 명령('/' 없이). 내장 기능은 null.
	 */
	public record Item(String id, String label, String cmd, String... choices) {
		public boolean option() { return choices.length > 0; }
		public boolean custom() { return cmd != null; }
		/** A user-made heading between button groups: a custom item with an empty command. Its id is "t" + number. */
		public boolean title() { return cmd != null && cmd.isEmpty(); }
		/** A built-in button (Analyzer, Simulator): always listed first, under the fixed "Addons" heading. */
		public boolean addon() { return cmd == null && choices.length == 0; }
		/** Runs something when clicked: an addon or a custom button. Neither an option nor a title. */
		public boolean action() { return choices.length == 0 && !title(); }
	}

	/** One group of action buttons with the heading shown above it. */
	public record Section(String title, List<Item> buttons) {}

	/** Volume 기능의 id. 선택지가 고정이 아니라 {@link #volume}의 값으로 만들어지는 유일한 기능이다. */
	public static final String VOLUME = "volume";

	// TODO(확정 필요): 실제 제공할 기능 목록. 각 기능이 내보낼 XML/명령은 xmlManager에서 id로 분기한다.
	public static final List<Item> CATALOG = List.of(
			new Item("analyzer", "Analyzer", null), new Item("simulator", "Simulator", null),
			new Item("logcombat", "Logcombat", null, "On", "Off"), new Item("show_castbar", "Show castbar", null, "On", "Off"),
			new Item("particles", "Particles", null, "All", "Raid", "Self"), new Item("ally_overhead", "Ally overhead", null, "On", "Off"),
			new Item(VOLUME, "Volume", null, "0%", "30%", "80%"));

	// Nothing saved yet: the panel GigaUI ships with (emote list + 3×3 slots), no functions and no custom buttons.
	private static final String DEFAULT = "1|3x3|A||";

	public final BooleanProperty list = new SimpleBooleanProperty(true);
	/** 패널 폭을 슬롯 칸 수로 센 값. 슬롯을 숨겨도(행 0) 폭은 이 값이 정한다. */
	public final IntegerProperty cols = new SimpleIntegerProperty(3);
	public final IntegerProperty slotRows = new SimpleIntegerProperty(3); // 행 0 = 슬롯 끔
	/** 유저가 고른 슬롯 크기: {@link #AUTO}, {@link #SMALL}, {@link #LARGE}. 실제 픽셀은 {@link #slotPx()}로 얻는다. */
	public final IntegerProperty slot = new SimpleIntegerProperty(AUTO);
	/** 켜진 기능의 id, 놓인 순서대로. 실행 버튼과 설정 버튼이 섞여 있어도 되고, 그릴 때 종류별로 나뉜다. */
	public final ObservableList<String> items = FXCollections.observableArrayList();
	/** 유저가 만든 버튼(이름 + 채팅 명령). 켜져 있든 보관함에 있든 전부 여기 있고, id는 "c숫자"다. */
	// Titles live here too: id "t" + number, empty command, stored as "t1:Raid:".
	/** Heading of the built-in first group: the custom buttons placed before any title. */
	public final StringProperty customTitle = new SimpleStringProperty("Custom");
	public final ObservableList<Item> custom = FXCollections.observableArrayList();

	/** Volume 버튼 세 개가 맞출 마스터 볼륨(%), 작은 값부터. 읽기만 하고, 바꿀 때는 {@link #volume(int, int, int)}를 쓴다. */
	public final ObservableList<Integer> volume = FXCollections.observableArrayList(0, 30, 80);
	private Item volumeItem = CATALOG.get(CATALOG.size() - 1); // 지금 값으로 만든 Volume 기능 (선택지 "0%", "30%", "80%")

	/** Volume 버튼의 값을 정한다. 0~100으로 맞추고 작은 값부터 놓으므로, 화면과 XML의 버튼 순서가 항상 같다. */
	public void volume(int a, int b, int c) {
		int[] v = { a, b, c };
		for (int i = 0; i < 3; i++) v[i] = Math.max(0, Math.min(100, v[i]));
		Arrays.sort(v);
		volumeItem = new Item(VOLUME, "Volume", null, v[0] + "%", v[1] + "%", v[2] + "%"); // 목록보다 먼저: 목록의 변화를 듣는 쪽이 새 선택지를 본다
		volume.setAll(v[0], v[1], v[2]);
	}

	public Item item(String id) {
		if (id.equals(VOLUME)) return volumeItem;
		for (Item i : CATALOG) if (i.id().equals(id)) return i;
		for (Item i : custom) if (i.id().equals(id)) return i;
		return null;
	}

	/** 줄바꿈 같은 제어 문자를 공백으로 바꾸고 길이를 맞춘다. */
	private static String clean(String s, int max) {
		s = s.replaceAll("\\p{Cntrl}", " ").strip();
		return s.length() > max ? s.substring(0, max).strip() : s;
	}

	// ───────── 글자 크기에 따른 배치 계산 ─────────
	// 프리뷰와 XML을 쓰는 쪽이 반드시 아래 메서드들로 같은 답을 얻어야 화면과 게임이 일치한다.
	// XML 쪽 사용법: l = decode(문자열); l.text.set(settings.getFontSize()); 그 뒤 l.width(), l.perRow(), l.wide()

	/** Font 페이지의 Text size(0~10). 저장값이 아니다: 배치 계산에만 쓰고, 쓰는 쪽이 현재 값을 넣어 준다. */
	public final IntegerProperty text = new SimpleIntegerProperty();

	public static final String BTN_FONT = "GG Comic Black", NAME_FONT = "GG Medium";
	private static final double GAP = 10; // 한 줄에 나란히 놓인 글자 버튼 사이

	/** 슬롯 한 칸의 실제 크기(px): 44 또는 56. AUTO면 Text size가 {@link #AUTO_LARGE_FROM} 이상일 때 큰 슬롯이다. */
	public int slotPx() {
		return slot.get() != AUTO ? slot.get() : text.get() >= AUTO_LARGE_FROM ? LARGE : SMALL;
	}

	/** 글자 버튼의 크기(px). Fonts.xml의 SC_BOLD와 같은 식이다. */
	public double btnSize() {
		return 14 + text.get();
	}

	/** 옵션 이름 줄의 글자 크기(px). */
	public double nameSize() {
		return 13 + text.get();
	}

	static public double measure(String s, String font, double size) {
		Text t = new Text(s);
		t.setFont(Font.font(font, size));
		return t.getLayoutBounds().getWidth();
	}

	/** 선택지 버튼들을 한 줄에 나란히 놓았을 때의 폭. */
	public double choicesWidth(Item it) {
		double w = GAP * (it.choices().length - 1);
		for (String c : it.choices()) w += measure(c, BTN_FONT, btnSize());
		return w;
	}

	/** 켜진 기능 중 가장 넓은 한 줄이 들어가는 데 필요한 안쪽 폭(px). 좁은 배치(옵션 두 줄) 기준이다. */
	private double need() {
		double n = 0;
		for (String id : items) {
			Item it = item(id);
			n = Math.max(n, it.option() ? Math.max(measure(it.label(), NAME_FONT, nameSize()), choicesWidth(it))
					: it.title() ? measure(it.label(), NAME_FONT, nameSize()) : measure(it.label(), BTN_FONT, btnSize()));
		}
		return Math.max(n, measure(customTitle.get(), NAME_FONT, nameSize())) + 8;
	}

	/**
	 * 실제 패널 폭(칸 수). 규칙은 하나다: 패널은 켜진 기능 중 가장 넓은 한 줄보다 좁아질 수 없다.
	 * 보통은 {@link #cols} 그대로지만, 이름이 길거나 글자를 키워서 그 폭에 안 들어가면 들어갈 때까지 넓힌다.
	 * 슬롯 열도 같이 늘어난다: 모든 블록이 폭을 꽉 채운다는 원칙을 지키기 위해서다.
	 */
	public int effCols() {
		return Math.min(CAP_COLS, Math.max(cols.get(), (int) Math.ceil(need() / slotPx())));
	}

	/** 패널 안쪽 폭(px): 실제 칸 수 × 슬롯 크기. */
	public int width() {
		return effCols() * slotPx();
	}

	/** 실행 버튼을 한 줄에 몇 개 놓을지: 가장 긴 이름이 옆 칸을 침범하지 않는 만큼. */
	public int perRow() {
		double widest = 0;
		for (String id : items) if (item(id).action()) widest = Math.max(widest, measure(item(id).label(), BTN_FONT, btnSize()));
		return Math.max(1, (int) (width() / (widest + GAP + 6)));
	}

	/** Width one option needs to sit on a single line: its name cell (text + 14 px) and its choices. */
	private double optNeed(Item it) {
		return measure(it.label(), NAME_FONT, nameSize()) + 14 + choicesWidth(it);
	}

	/** Whether every enabled option fits on one line as "name + choices". If any does not, all stack the name above the choices. */
	public boolean wide() {
		for (String id : items) if (item(id).option() && optNeed(item(id)) > width() - 8) return false;
		return true;
	}

	/**
	 * Shared width of the option-name column: the widest enabled name, so every row's first choice starts at the same x.
	 * 0 when that column would not leave room for some option's choices: each row then uses its own name width.
	 * Only meaningful when {@link #wide()}.
	 */
	public double nameCol() {
		double widest = 0, avail = width() / optPerRow() - 8;
		for (String id : items) if (item(id).option()) widest = Math.max(widest, measure(item(id).label(), NAME_FONT, nameSize()));
		for (String id : items) if (item(id).option() && widest + 14 + choicesWidth(item(id)) > avail) return 0;
		return widest;
	}

	/**
	 * How many options share one row: 2 when at least two are enabled and every one fits in half the panel, otherwise 1.
	 * Measured, not tied to a column count: slot size, text size, the enabled options and the volume values all move the result.
	 * 2 implies {@link #wide()}. The half is held to the same 8 px margin as the full row.
	 */
	public int optPerRow() {
		int half = width() / 2, n = 0;
		for (String id : items) {
			Item it = item(id);
			if (!it.option()) continue;
			if (optNeed(it) > half - 8) return 1;
			n++;
		}
		return n > 1 ? 2 : 1;
	}

	/**
	 * The ACTIONS block as groups, top to bottom. Addons come first under "Addons", wherever they sit in {@link #items}.
	 * Custom buttons follow in their own order: each title starts a new group, and buttons placed before any title go under {@link #customTitle}.
	 * A title with no button after it is left out. The preview and both XML writers must walk this list: it also fixes the button numbering.
	 */
	public List<Section> sections() {
		List<Section> out = new ArrayList<>();
		List<Item> cur = new ArrayList<>();
		for (String id : items) if (item(id).addon()) cur.add(item(id));
		if (!cur.isEmpty()) out.add(new Section("Addons", cur));
		String title = customTitle.get();
		cur = new ArrayList<>();
		for (String id : items) {
			Item it = item(id);
			if (it.title()) {
				if (!cur.isEmpty()) out.add(new Section(title, cur));
				title = it.label();
				cur = new ArrayList<>();
			} else if (it.custom()) cur.add(it);
		}
		if (!cur.isEmpty()) out.add(new Section(title, cur));
		return out;
	}

	/** 그 블록에 지금 보여줄 내용이 있는지. */
	public boolean shows(Block b) {
		return switch (b) {
			case LIST -> list.get();
			case SLOTS -> slotRows.get() > 0;
			case ACTIONS -> items.stream().anyMatch(id -> item(id).action());
			case OPTIONS -> items.stream().anyMatch(id -> item(id).option());
		};
	}

	/**
	 * 저장 형식: "목록표시|폭칸수x슬롯행|슬롯크기(A, 44, 56)|켜진 id들|사용자 정의 버튼들|볼륨 값 셋",
	 * 예) "1|3x4|A|c1,analyzer,particles|c1:Kneel:kneel,c2:Log+on:logcombat+on|0,30,80".
	 * 볼륨 값은 Volume을 꺼 두어도 남는다. 이 조각이 없는 예전 문자열은 기본값(0, 30, 80)으로 읽는다.
	 * 사용자 정의 버튼은 "id:이름:명령"이고 이름과 명령은 URL 인코딩한다. 유저가 무엇을 입력하든
	 * 구분자(| , :)와 프로필 파일이 줄을 나누는 '=', 줄바꿈이 저장값에 나타나지 않는다.
	 */
	public String encode() {
		return new StringBuilder().append(list.get() ? 1 : 0).append('|').append(cols.get()).append('x').append(slotRows.get())
				.append('|').append(slot.get() == AUTO ? "A" : String.valueOf(slot.get())).append('|').append(String.join(",", items)).append('|')
				.append(custom.stream().map(i -> i.id() + ":" + enc(i.label()) + ":" + enc(i.cmd())).collect(Collectors.joining(",")))
				.append('|').append(volume.get(0)).append(',').append(volume.get(1)).append(',').append(volume.get(2))
				.append('|').append(enc(customTitle.get())).toString(); // 7th piece: the first group's heading. Missing in older strings: "Custom"
	}

	/** URL 인코딩에 '-'까지 더한다: 이 문자열은 XML 주석에도 적히는데, 주석 안에는 "--"가 올 수 없다. */
	private static String enc(String s) {
		return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("-", "%2D");
	}

	/** 손상된 조각은 빈 문자열로 돌려줘서, 그 버튼 하나만 버려지게 한다. */
	private static String dec(String s) {
		try {
			return URLDecoder.decode(s, StandardCharsets.UTF_8);
		} catch (IllegalArgumentException e) {
			return "";
		}
	}

	/** {@link #encode()}의 반대. null이거나 손상된 부분은 기본값으로 둔다. 모르는 id와 중복은 조용히 버린다. */
	public static EmoteLayout decode(String s) {
		EmoteLayout l = new EmoteLayout();
		String[] f = (s == null ? DEFAULT : s).split("\\|", -1);
		try {
			if (f.length > 0) l.list.set(!f[0].equals("0"));
			if (f.length > 1) {
				String[] cr = f[1].split("x");
				l.cols.set(Math.max(1, Math.min(CAP_COLS, Integer.parseInt(cr[0]))));
				l.slotRows.set(Math.max(0, Math.min(CAP_ROWS, Integer.parseInt(cr[1]))));
			}
			if (f.length > 2) l.slot.set(f[2].equals("56") ? LARGE : f[2].equals("44") ? SMALL : AUTO);
			if (f.length > 4) // 켜진 id를 걸러내기 전에 사용자 정의 버튼부터 되살린다
				for (String c : f[4].split(",")) {
					String[] t = c.split(":", -1); // -1 keeps the empty command of a title ("t1:Raid:")
					if (t.length != 3 || !t[0].matches("[ct]\\d+") || l.item(t[0]) != null || l.custom.size() >= CAP_CUSTOM) continue;
					boolean title = t[0].charAt(0) == 't';
					String label = clean(dec(t[1]), CAP_LABEL), cmd = title ? "" : clean(dec(t[2]), CAP_CMD);
					if (!label.isEmpty() && (title || !cmd.isEmpty())) l.custom.add(new Item(t[0], label, cmd));
				}
			if (f.length > 3) for (String id : f[3].split(",")) if (l.item(id) != null && !l.items.contains(id)) l.items.add(id);
			if (f.length > 6 && !clean(dec(f[6]), CAP_LABEL).isEmpty()) l.customTitle.set(clean(dec(f[6]), CAP_LABEL));
			if (f.length > 5) { // 맨 뒤에 읽는다: 이 조각이 깨져 있어도 앞에서 읽은 값은 남는다
				String[] v = f[5].split(",");
				l.volume(Integer.parseInt(v[0]), Integer.parseInt(v[1]), Integer.parseInt(v[2]));
			}
		} catch (RuntimeException e) {
			// 숫자가 아니거나 형식이 깨진 조각: 거기까지 읽은 값만 쓰고 나머지는 기본값
		}
		return l;
	}
}

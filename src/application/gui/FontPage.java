package application.gui;

import application.setting.Settings;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Arc;
import javafx.scene.shape.ArcType;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

final class FontPage extends Page {
	private static final String[] WEIGHTS = { "GG Text Regular", "GG Medium", "GG Bold" };
	private IntegerProperty general, cdSize;
	private ObjectProperty<String> cdWeight;
	private ObjectProperty<Color> globalChat, groupChat, raidChat;
	private Color[] chat0; // 페이지를 열었을 때의 채팅 색

	FontPage() {
		super("Appearance", "Font");
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		f.section("General");
		general = f.slider("Text size", 0, 10, s.getFontSize(), 1, v -> "+" + v).hint("Added to the default size of all UI text").value;
		general.addListener((o, was, now) -> hud.textSize.set(now.intValue())); // 다른 페이지의 프리뷰도 바로 따라오게

		f.section("Cooldown timer");
		cdSize = f.slider("Size", 12, 24, s.getCDFontSize(), 1, " px").value;
		cdWeight = f.pick("Weight", s.getCDFontWeight(), WEIGHTS, "Regular", "Medium", "Bold").value;
		f.note("Font changes take effect after restarting the game.");

		f.section("Chat color");
		globalChat = f.color("Global", s.getGlobalChatColor()).value;
		groupChat = f.color("Group", s.getGroupChatColor()).value;
		raidChat = f.color("Raid", s.getRaidChatColor()).value;
		chat0 = new Color[] { globalChat.get(), groupChat.get(), raidChat.get() };
	}

	@Override
	protected Node preview(Hud hud) {
		// 스킬 슬롯: 테두리 안에 단색으로 단순화한 스킬 아이콘(위쪽 화살표), 그 위에 시계 방향으로 걷히는 쿨다운 그늘
		Rectangle slot = new Rectangle(52, 52, Color.web("#3a3d42"));
		slot.setStroke(Color.web("#5b5f65"));
		Polygon icon = new Polygon(26, 9, 41, 26, 32, 26, 32, 43, 20, 43, 20, 26, 11, 26);
		icon.setFill(Color.web("#7d8188"));
		Arc shade = new Arc(26, 26, 40, 40, 90, -250); // 12시에서 시작해 아직 남은 쿨다운만큼 덮는다
		shade.setType(ArcType.ROUND);
		shade.setFill(Color.gray(0, 0.6));
		shade.setClip(new Rectangle(1, 1, 50, 50)); // 슬롯 밖으로 나간 부분은 잘라낸다
		Text cd = new Text("12s");
		cd.setFill(Color.web("#FEA100")); // GigaUI의 실제 쿨다운 글자색
		Text body = new Text("Normal UI text"), large = new Text("Large heading");
		body.setFill(Color.WHITE);
		large.setFill(Color.WHITE);
		// 채팅 색 견본 세 줄
		Text[] chat = { new Text(0, 84, "[Global] Anyone up for Kara Korum?"), new Text(0, 102, "[Group] Pull when ready"),
				new Text(0, 120, "[Raid] Stack on the tank") };
		Pane p = new Pane(slot, icon, shade, cd, body, large);
		p.getChildren().addAll(chat);
		Ui.watch(() -> {
			Color[] c = { globalChat.get(), groupChat.get(), raidChat.get() };
			for (int i = 0; i < chat.length; i++) {
				chat[i].setFont(Font.font("GG Medium", 13 + general.get()));
				chat[i].setFill(c[i]);
			}
		}, globalChat, groupChat, raidChat, general);
		Ui.watch(() -> { // Fonts.xml: normal = 13 + N, large = 15 + N
			body.setFont(Font.font("GG Medium", 13 + general.get()));
			large.setFont(Font.font("GG Bold", 15 + general.get()));
			large.setX(72);
			large.setY(20);
			body.setX(72);
			body.setY(46);
		}, general);
		Ui.watch(() -> {
			cd.setFont(Font.font(cdWeight.get(), cdSize.get()));
			cd.setX((52 - cd.getLayoutBounds().getWidth()) / 2);
			cd.setY(31 + cd.getLayoutBounds().getHeight() / 3); // 게임처럼 중앙에서 살짝 아래
		}, cdSize, cdWeight);
		return Ui.closeup(p, 190);
	}

	@Override
	protected void commit(Settings s) {
		s.setFontSize(general.get());
		s.setCDFontSize(cdSize.get());
		s.setCDFontWeight(cdWeight.get());
		// 바꾼 색만 저장한다. 설정에 색이 비어 있던 경우 건드리지 않았는데 흰색으로 덮어쓰는 일을 막는다
		if (!globalChat.get().equals(chat0[0])) s.setGlobalChatColor(Ui.hex(globalChat.get()));
		if (!groupChat.get().equals(chat0[1])) s.setGroupChatColor(Ui.hex(groupChat.get()));
		if (!raidChat.get().equals(chat0[2])) s.setRaidChatColor(Ui.hex(raidChat.get()));
	}
}

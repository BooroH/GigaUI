package application.gui;

import java.util.function.IntUnaryOperator;

import application.setting.Settings;
import application.util.ImageManager;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.IntegerProperty;
import javafx.beans.property.ObjectProperty;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.transform.Scale;

final class CastbarPage extends Page {
	private static final String[] LOC = { "top_", "mid_", "bot_" }; // file prefix by text position (1 Top, 2 Inside, 3 Bottom)
	// Rows of the 56 px source images, by text position: where the fill sits, and the middle of the text plate
	private static final double[] BAR_Y = { 28, 18, 7 }, TEXT_Y = { 14.5, 28, 40.5 };
	private static final double BAR_H = 20, PROGRESS = 0.62;
	private String set; // color set prefix of the fill image: "", "hyb_" or "ols_"
	private double chroma, light; // kept from the installed bar: the page only edits the hue
	private int bgLight; // Dark Mode's castbar darkening
	private IntegerProperty width, height, hue, textY, alpha;
	private ObjectProperty<Integer> textLoc;
	private BooleanProperty sparkle;

	CastbarPage() {
		super("HUD", "Castbar");
	}

	@Override
	protected void build(Form f, Settings s, Hud hud) {
		set = "clr".equals(s.getColorSet()) ? "" : s.getColorSet() + "_";
		chroma = s.getCastBar_chroma();
		light = s.getCastBar_lightness();
		bgLight = s.getCastbar_bg_lightness();
		f.section("Bar");
		width = f.slider("Width", 197, 345, s.getCastBar_width(), 2, " px").value;
		height = f.slider("Height", 31, 55, s.getCastBar_height(), 2, " px").value;
		hue = f.slider("Color shift", -180, 180, (int) s.getCastBar_hue(), 1, "°").hint("Hue rotation of the bar's color").value;
		alpha = f.slider("Background opacity", 50, 90, s.getCastBar_alpha(), 5, "%").value;
		sparkle = f.toggle("Sparkle effect", s.isCastbarSparkleOn()).value;

		f.section("Text");
		textLoc = f.pick("Position", s.getCastBar_text_location(), new Integer[] { 1, 2, 3 }, "Top", "Inside", "Bottom").value;
		textY = f.slider("Move up", -7, 7, s.getCastBar_text_y(), 1, " px").value;
	}

	/**
	 * The castbar as the game draws it: the real background image with the real fill image on top (Data/GUI/Customized/gfx/castbar).
	 * Text position picks the top_ / mid_ / bot_ pair, opacity picks the bg_a## file, the color set prefixes the fill (hyb_, ols_),
	 * and the fill is recolored with the same transform the installer uses when it writes the shifted image.
	 */
	@Override
	protected Node preview(Hud hud) {
		ImageView bg = new ImageView(), fg = new ImageView();
		Scale scale = new Scale(); // the game stretches the images to the bar size
		Group bar = new Group(bg, fg);
		bar.getTransforms().add(scale);
		bar.setManaged(false);
		Rectangle spark = new Rectangle(3, 1, Color.WHITE);
		spark.setEffect(new DropShadow(8, Color.WHITE));
		Text label = new Text("Cleansing Fire");
		label.setFont(Font.font("GG Medium", 13));
		label.setFill(Color.WHITE);
		Pane p = new Pane(bar, spark, label);

		Ui.watch(() -> { // background: by text position and opacity, darkened as Dark Mode has it
			double lit = bgLight / 100.0;
			bg.setImage(image(DarkModePage.load("castbar/" + LOC[textLoc.get() - 1] + "bg_a" + alpha.get() + ".png"), lit == 0 ? null : c -> DarkModePage.shade(c, lit)));
		}, textLoc, alpha);
		Ui.watch(() -> { // fill: by text position and color set, shifted like the installer does
			double h = hue.get();
			fg.setImage(image(DarkModePage.load("castbar/" + set + LOC[textLoc.get() - 1] + "fg.png"), h == 0 && chroma == 0 && light == 0 ? null
					: c -> (c & 0xFF000000) | ImageManager.transform((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, h, chroma, light)));
		}, textLoc, hue);
		Ui.watch(() -> {
			double bw = bg.getImage().getWidth(), bh = bg.getImage().getHeight(), fw = fg.getImage().getWidth(), fh = fg.getImage().getHeight();
			double w = width.get() + 1, h = height.get() + 1, sx = w / bw, sy = h / bh; // the engine adds 1 to a size
			int loc = textLoc.get() - 1;
			double margin = (bw - fw) / 2, end = margin + fw * PROGRESS;
			scale.setX(sx);
			scale.setY(sy);
			fg.setX(margin);
			fg.setViewport(new Rectangle2D(0, 0, fw * PROGRESS, fh)); // the part filled so far
			spark.setVisible(sparkle.get());
			spark.setX(end * sx - 2);
			spark.setY(BAR_Y[loc] * sy);
			spark.setHeight(BAR_H * sy);
			label.setX((w - label.getLayoutBounds().getWidth()) / 2);
			label.setY(TEXT_Y[loc] * sy + label.getLayoutBounds().getHeight() / 3 - 3 - textY.get()); // -3: matches where the game puts the text; positive textY = up
			p.setPrefSize(w, h);
		}, width, height, sparkle, textLoc, textY, bg.imageProperty(), fg.imageProperty());
		return Ui.closeup(p, 180);
	}

	/** Builds an image from {pixels, {width, height}}, passing every ARGB pixel through {@code f} (null = as is). */
	private static Image image(int[][] src, IntUnaryOperator f) {
		int w = src[1][0], h = src[1][1];
		int[] px = src[0];
		if (f != null) {
			px = new int[src[0].length];
			for (int k = 0; k < px.length; k++) px[k] = f.applyAsInt(src[0][k]);
		}
		WritableImage img = new WritableImage(w, h);
		img.getPixelWriter().setPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), px, 0, w);
		return img;
	}

	@Override
	protected void commit(Settings s) {
		s.setCastBar_width(width.get());
		s.setCastBar_height(height.get());
		s.setCastBar_hue(hue.get());
		s.setCastBar_alpha(alpha.get());
		s.setCastbarSparkleOn(sparkle.get());
		s.setCastBar_text_location(textLoc.get());
		s.setCastBar_text_y(textY.get());
	}
}

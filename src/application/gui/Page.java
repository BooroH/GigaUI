package application.gui;

import application.setting.Settings;
import javafx.scene.Node;

/**
 * One section of the Advanced settings window. Built lazily the first time it is shown and kept
 * alive afterwards, so switching pages never loses edits. Nothing reaches {@link Settings} until
 * {@link #commit} runs.
 */
abstract class Page {
	final String title, group;
	final Form form;
	private Node view, preview;

	/** 섹션을 전부 펼쳐 보여주는 페이지. */
	Page(String group, String title) {
		this(group, title, false);
	}

	/** {@code tabbed}면 섹션을 탭으로 나눈다(설정이 많은 페이지용). */
	Page(String group, String title, boolean tabbed) {
		this.group = group;
		this.title = title;
		this.form = new Form(tabbed);
	}

	/** Create the fields from {@code s} and bind whatever the preview needs into {@code hud}. */
	protected abstract void build(Form f, Settings s, Hud hud);

	/** Write the draft values back into {@code s}. */
	protected abstract void commit(Settings s);

	/** Live picture for the right-hand pane. Default: the HUD with nothing highlighted. */
	protected Node preview(Hud hud) {
		return hud.screen();
	}

	final Node view(Settings s, Hud hud) {
		if (view == null) {
			build(form, s, hud);
			form.dirty.set(false); // build-time adjustments are not user edits
			view = form.node();
			preview = preview(hud);
		}
		return view;
	}

	final Node preview() {
		return preview;
	}

	final boolean built() {
		return view != null;
	}
}

package dev.bundlerefs.client;

import dev.bundlerefs.BundleRefsConfig;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;

/** Mod Menu settings: vanilla mode, bundle only mode, and golems using barrels / shulker boxes, and golem memory. Same look as the vanilla Controls screen. */
public class BundleRefsConfigScreen extends Screen {
	private static final Identifier LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/menu_list_background.png");
	private static final Identifier INWORLD_LIST_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/inworld_menu_list_background.png");
	private static final int LABEL = 0xFFFFFFFF, DETAIL = 0xFFB0B0B0, WARN = 0xFFFFAA55;
	private static final int LINE = 10, HEADER = 32, FOOTER = 36, BUTTON_H = 20, SWITCH_W = 44, GAP = 8;
	private static final String[] OPTIONS = {"vanilla", "strict", "barrels", "shulkers", "memory"};

	private final Screen parent;
	/** Vanilla mode, bundle only mode, golems use barrels, golems use shulker boxes, golem memory. While vanilla mode is on the others are disabled. */
	private final boolean[] on = {BundleRefsConfig.vanilla(), BundleRefsConfig.strict(), BundleRefsConfig.barrels(), BundleRefsConfig.shulkerBoxes(), BundleRefsConfig.memory()};
	private final Button[] toggles = new Button[OPTIONS.length];
	/** On someone else's server the server's own file decides, so the switches are read-only here. */
	private boolean remote;
	private int x, w, textW;
	private final int[] rowY = new int[OPTIONS.length];
	private int noteY;

	public BundleRefsConfigScreen(Screen parent) {
		super(Component.translatable("bundlerefs.config.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		remote = minecraft.level != null && !minecraft.hasSingleplayerServer();
		w = Math.min(width - 32, 440);
		x = (width - w) / 2;
		textW = w - SWITCH_W - 12;
		int y = HEADER + 12;
		for (int i = 0; i < OPTIONS.length; i++) {
			rowY[i] = y;
			int lines = font.split(Component.translatable("bundlerefs.config." + OPTIONS[i] + ".desc"), textW).size();
			y += Math.max(BUTTON_H, 12 + lines * LINE) + GAP;
			final int option = i;
			toggles[i] = addRenderableWidget(Button.builder(label(option), b -> {
				on[option] = !on[option];
				b.setMessage(label(option));
				refreshActive();
			}).bounds(x + w - SWITCH_W, rowY[i], SWITCH_W, BUTTON_H).build());
		}
		refreshActive();
		noteY = y;
		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
			.bounds(width / 2 - 100, height - FOOTER + (FOOTER - BUTTON_H) / 2, 200, BUTTON_H).build());
	}

	/** Read-only on a remote server; with vanilla mode on, the feature switches are greyed out (they would do nothing). */
	private void refreshActive() {
		toggles[0].active = !remote;
		for (int i = 1; i < OPTIONS.length; i++) toggles[i].active = !remote && !on[0];
	}

	private Component label(int option) {
		return Component.translatable(on[option] ? "bundlerefs.config.on" : "bundlerefs.config.off");
	}

	private void wrapped(GuiGraphicsExtractor g, Component text, int tx, int ty, int maxWidth, int color) {
		List<FormattedCharSequence> lines = font.split(text, maxWidth);
		for (FormattedCharSequence line : lines) {
			g.text(font, line, tx, ty, color);
			ty += LINE;
		}
	}

	@Override
	public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractBackground(g, mouseX, mouseY, a);
		boolean menu = minecraft.level == null;
		Identifier list = menu ? LIST_BACKGROUND : INWORLD_LIST_BACKGROUND;
		Identifier head = menu ? HEADER_SEPARATOR : INWORLD_HEADER_SEPARATOR;
		Identifier foot = menu ? FOOTER_SEPARATOR : INWORLD_FOOTER_SEPARATOR;
		int top = HEADER, bottom = height - FOOTER;
		g.blit(RenderPipelines.GUI_TEXTURED, list, 0, top, 0.0F, 0.0F, width, bottom - top, 32, 32);
		g.blit(RenderPipelines.GUI_TEXTURED, head, 0, top - 2, 0.0F, 0.0F, width, 2, 32, 2);
		g.blit(RenderPipelines.GUI_TEXTURED, foot, 0, bottom, 0.0F, 0.0F, width, 2, 32, 2);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float a) {
		super.extractRenderState(g, mouseX, mouseY, a);
		g.centeredText(font, title, width / 2, (HEADER - 8) / 2, LABEL);
		for (int i = 0; i < OPTIONS.length; i++) {
			boolean dimmed = i > 0 && on[0]; // disabled by vanilla mode
			g.text(font, Component.translatable("bundlerefs.config." + OPTIONS[i] + ".name"), x, rowY[i] + 1, dimmed ? DETAIL : LABEL);
			wrapped(g, Component.translatable("bundlerefs.config." + OPTIONS[i] + ".desc"), x, rowY[i] + 12, textW, dimmed ? 0xFF707070 : DETAIL);
		}
		if (remote) wrapped(g, Component.translatable("bundlerefs.config.remote"), x, noteY, w, WARN);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		if (!remote) BundleRefsConfig.set(on[0], on[1], on[2], on[3], on[4]);
	}
}

package voidclient;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** GUI settings page opened from the gear: theme, accent colour, menu scale, background blur. */
final class GuiSettingsScreen extends Screen {
    private final Screen parent;
    static final int[] ACCENTS = {0xFFE88963, 0xFF72B9E6, 0xFF9E80D7, 0xFF78C49B, 0xFFE3C76B};
    static int accentIndex;
    static int scalePercent = 100;
    static boolean backgroundBlur;
    /** 0 = single window, 1 = floating category panels. */
    static int style;
    private boolean draggingScale;

    GuiSettingsScreen(Screen parent) {
        super(Text.literal("Void Client GUI Settings"));
        this.parent = parent;
    }

    // layout (unscaled, so dragging the scale slider never moves the slider itself)
    private int x, y, w, h, cx, cw, themeY, themeW, themeH, accentY, scaleY, trackX, trackW, blurY;

    private void layout() {
        w = Math.max(1, Math.min(width - 16, Math.min(830, (int) (width * 0.80))));
        h = Math.max(1, Math.min(height - 16, Math.min(514, (int) (height * 0.75))));
        x = (width - w) / 2;
        y = (height - h) / 2;
        cw = Math.min(660, w - 60);
        cx = x + (w - cw) / 2;
        themeY = y + 144;
        themeH = Math.max(40, Math.min(84, h - 52 - 14 - 294));
        themeW = (cw - 14) / 2;
        accentY = themeY + themeH + 46;
        scaleY = accentY + 56;
        trackX = cx + 4;
        trackW = cw - 8;
        blurY = scaleY + 50;
    }

    @Override public void renderBackground(DrawContext c, int mx, int my, float delta) {
        if (backgroundBlur) super.renderBackground(c, mx, my, delta);
        Ui.background(c, width, height, backgroundBlur ? 0x90070A12 : 0xD2070A12);
    }

    @Override public void render(DrawContext c, int mx, int my, float delta) {
        super.render(c, mx, my, delta);
        Ui.frame();
        layout();
        Ui.P p = Ui.pal();
        int a = ACCENTS[accentIndex];

        if (draggingScale) {
            if (GLFW.glfwGetMouseButton(client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS) setScale(mx);
            else draggingScale = false;
        }

        Ui.shadow(c, x, y, w, h, 12);
        Ui.rrectBorder(c, x, y, w, h, 12, p.border, p.shell);
        Ui.rrect(c, x + 1, y + 1, w - 2, 52, 11, p.header);
        c.fill(x + 1, y + 40, x + w - 1, y + 53, p.header);
        c.fill(x + 1, y + 53, x + w - 1, y + 54, p.border);

        boolean backHover = Ui.in(mx, my, x + 14, y + 10, 34, 34), closeHover = Ui.in(mx, my, x + w - 48, y + 10, 34, 34);
        Ui.rrect(c, x + 14, y + 10, 34, 34, 9, Ui.lerp(p.header, p.sel, Ui.anim("back", backHover, 16f)));
        c.drawCenteredTextWithShadow(textRenderer, "←", x + 31, y + 23, p.text);
        Ui.itext(c, textRenderer, "GUI SETTINGS", x + 60, y + 13, a, true);
        c.drawText(textRenderer, "Personalize your interface", x + 60, y + 29, p.sub, false);
        Ui.rrect(c, x + w - 48, y + 10, 34, 34, 9, Ui.lerp(p.header, 0xFF4A2F33, Ui.anim("close", closeHover, 16f)));
        c.drawCenteredTextWithShadow(textRenderer, "×", x + w - 31, y + 23, 0xFFF0D8CE);

        // theme
        // layout style
        Ui.itext(c, textRenderer, "LAYOUT STYLE", cx, y + 66, p.text, false);
        c.drawText(textRenderer, "Single window or floating panels", cx, y + 80, p.sub, false);
        int segW = 96, segX = cx + cw - segW * 2 - 6, segY = y + 64;
        Ui.rrect(c, segX, segY, segW * 2 + 6, 28, 8, p.field);
        float st = Ui.anim("style", style == 1, 14f);
        Ui.rrectBorder(c, segX + 3 + Math.round(segW * st), segY + 3, segW, 22, 6, Ui.lerp(p.border, a, 0.7f), p.sel);
        String s0 = "WINDOW", s1 = "PANELS";
        Ui.itext(c, textRenderer, s0, segX + 3 + (segW - textRenderer.getWidth(s0)) / 2, segY + 10, Ui.lerp(a, p.sub, st), false);
        Ui.itext(c, textRenderer, s1, segX + 3 + segW + (segW - textRenderer.getWidth(s1)) / 2, segY + 10, Ui.lerp(p.sub, a, st), false);

        Ui.itext(c, textRenderer, "THEME", cx, y + 112, p.text, false);
        c.drawText(textRenderer, "Choose the look of your client", cx, y + 126, p.sub, false);
        themeCard(c, mx, my, p, a, cx, themeY, "MIDNIGHT", 1);
        themeCard(c, mx, my, p, a, cx + themeW + 14, themeY, "WORKSPACE", 0);

        // accent
        Ui.itext(c, textRenderer, "ACCENT COLOR", cx, accentY - 6, p.text, false);
        for (int i = 0; i < ACCENTS.length; i++) {
            int ax = cx + 4 + i * 38, ay = accentY + 10;
            boolean hov = Ui.in(mx, my, ax - 2, ay - 2, 30, 30), sel = i == accentIndex;
            float grow = Ui.anim("acc" + i, hov || sel, 16f);
            int pad = Math.round(2 * grow);
            if (sel) { Ui.rrect(c, ax - 4, ay - 4, 34, 34, 17, 0xFFFFFFFF); Ui.rrect(c, ax - 2, ay - 2, 30, 30, 15, p.shell); }
            Ui.rrect(c, ax - pad, ay - pad, 26 + 2 * pad, 26 + 2 * pad, 13 + pad, ACCENTS[i]);
        }

        // scale
        Ui.itext(c, textRenderer, "MENU SCALE", cx, scaleY, p.text, false);
        String sv = scalePercent + "%";
        c.drawText(textRenderer, sv, cx + cw - textRenderer.getWidth(sv), scaleY, a, false);
        Ui.slider(c, trackX, scaleY + 26, trackW, (scalePercent - 70) / 50f, a, p);

        // blur
        Ui.itext(c, textRenderer, "BACKGROUND BLUR", cx, blurY + 4, p.text, false);
        c.drawText(textRenderer, backgroundBlur ? "ON" : "OFF", cx + cw - 34 - 10 - textRenderer.getWidth(backgroundBlur ? "ON" : "OFF"), blurY + 5, backgroundBlur ? a : p.sub, false);
        Ui.toggle(c, cx + cw - 34, blurY, Ui.anim("blur", backgroundBlur, 14f), a, p);

        c.drawText(textRenderer, "VOID CLIENT  /  GUI SETTINGS", cx, y + h - 22, p.sub, false);
    }

    private void themeCard(DrawContext c, int mx, int my, Ui.P p, int a, int tx, int ty, String name, int theme) {
        boolean selected = ClickGui.theme == theme, hov = Ui.in(mx, my, tx, ty, themeW, themeH + 26);
        float sel = Ui.anim("theme" + theme, selected, 14f), hv = Ui.anim("themeh" + theme, hov, 16f);
        Ui.P q = theme == 1 ? Ui.MIDNIGHT : Ui.WORKSPACE;
        int border = Ui.lerp(Ui.lerp(p.border, p.track, hv), a, sel);
        Ui.rrectBorder(c, tx, ty, themeW, themeH + 26, 10, border, p.panel);
        // miniature of the real window in that theme
        int px = tx + 8, py = ty + 8, pw = themeW - 16, ph = themeH - 8;
        Ui.rrect(c, px, py, pw, ph, 6, q.shell);
        Ui.rrect(c, px, py, pw, Math.min(10, ph / 3), 6, q.header);
        Ui.rrect(c, px + 4, py + ph / 3 + 2, pw / 4, ph - ph / 3 - 6, 3, q.sidebar);
        int cardX = px + pw / 4 + 10, cardW = (pw - pw / 4 - 22) / 2, cardY = py + ph / 3 + 2, cardH = Math.max(6, ph - ph / 3 - 6);
        Ui.rrect(c, cardX, cardY, cardW, cardH, 3, Ui.lerp(q.card, a, 0.18f));
        Ui.rrect(c, cardX, cardY + 2, 2, Math.max(2, cardH - 4), 1, a);
        Ui.rrect(c, cardX + cardW + 4, cardY, cardW, cardH, 3, q.card);
        Ui.itext(c, textRenderer, name, tx + (themeW - textRenderer.getWidth(name)) / 2, ty + themeH + 9, Ui.lerp(p.sub, a, sel), false);
    }

    private void setScale(double mx) {
        double t = Math.max(0, Math.min(1, (mx - trackX) / (double) Math.max(1, trackW)));
        scalePercent = 70 + (int) Math.round(t * 50);
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        layout();
        double mx = click.x(), my = click.y();
        if (Ui.in(mx, my, x + 14, y + 10, 34, 34)) { client.setScreen(parent); return true; }
        if (Ui.in(mx, my, x + w - 48, y + 10, 34, 34)) { client.setScreen(null); return true; }
        int segW = 96, segX = cx + cw - segW * 2 - 6, segY = y + 64;
        if (Ui.in(mx, my, segX, segY, segW + 3, 28)) { style = 0; return true; }
        if (Ui.in(mx, my, segX + segW + 3, segY, segW + 3, 28)) { style = 1; return true; }
        if (Ui.in(mx, my, cx, themeY, themeW, themeH + 26)) { ClickGui.theme = 1; return true; }
        if (Ui.in(mx, my, cx + themeW + 14, themeY, themeW, themeH + 26)) { ClickGui.theme = 0; return true; }
        for (int i = 0; i < ACCENTS.length; i++)
            if (Ui.in(mx, my, cx + 2 + i * 38, accentY + 8, 30, 30)) { accentIndex = i; return true; }
        if (Ui.in(mx, my, cx, scaleY + 12, cw, 28)) { draggingScale = true; setScale(mx); return true; }
        if (Ui.in(mx, my, cx, blurY - 6, cw, 30)) { backgroundBlur = !backgroundBlur; return true; }
        return true;
    }

    @Override public boolean keyPressed(net.minecraft.client.input.KeyInput input) {
        if (input.key() == GLFW.GLFW_KEY_ESCAPE || input.key() == GLFW.GLFW_KEY_BACKSPACE) {
            client.setScreen(parent);
            return true;
        }
        return super.keyPressed(input);
    }

    @Override public boolean shouldPause() { return false; }
}

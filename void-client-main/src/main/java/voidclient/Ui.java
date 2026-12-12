package voidclient;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/** Drawing helpers for the Void GUI: rounded shapes, shadows, animation, palettes, starfield. */
final class Ui {
    private Ui() {}

    /** Colour palette for one theme. */
    static final class P {
        final int shell, header, border, sidebar, panel, card, hover, field, text, sub, track, sel;
        P(int shell, int header, int border, int sidebar, int panel, int card, int hover, int field, int text, int sub, int track, int sel) {
            this.shell = shell; this.header = header; this.border = border; this.sidebar = sidebar; this.panel = panel;
            this.card = card; this.hover = hover; this.field = field; this.text = text; this.sub = sub; this.track = track; this.sel = sel;
        }
    }

    static final P MIDNIGHT = new P(0xFF131722, 0xFF171B28, 0xFF262C3C, 0xFF0F131C, 0xFF1B202B, 0xFF1E2330,
        0xFF262C3C, 0xFF0C0F16, 0xFFE8EBF2, 0xFF9BA2B2, 0xFF353B4B, 0xFF272D3D);
    static final P WORKSPACE = new P(0xFF15191A, 0xFF1A1F20, 0xFF2A3233, 0xFF101415, 0xFF1B2122, 0xFF1F2627,
        0xFF283132, 0xFF0D1011, 0xFFEAEEED, 0xFF9AA5A3, 0xFF38403F, 0xFF29322F);

    static P pal() { return ClickGui.theme == 1 ? MIDNIGHT : WORKSPACE; }

    // ---- colour helpers -------------------------------------------------------------------
    static int alpha(int c, int a) { return (c & 0xFFFFFF) | (Math.max(0, Math.min(255, a)) << 24); }

    static int lerp(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = (int) (((a >>> 24) & 255) + (((b >>> 24) & 255) - ((a >>> 24) & 255)) * t);
        int ar = (int) (((a >> 16) & 255) + (((b >> 16) & 255) - ((a >> 16) & 255)) * t);
        int ag = (int) (((a >> 8) & 255) + (((b >> 8) & 255) - ((a >> 8) & 255)) * t);
        int ab = (int) ((a & 255) + ((b & 255) - (a & 255)) * t);
        return (aa << 24) | (ar << 16) | (ag << 8) | ab;
    }

    static boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ---- animation ------------------------------------------------------------------------
    private static final Map<String, Float> ANIM = new HashMap<>();
    private static long last = System.nanoTime();
    private static float dt = 0.016f;

    /** Call once at the start of every screen render. */
    static void frame() {
        long n = System.nanoTime();
        dt = Math.min(0.05f, (n - last) / 1_000_000_000f);
        last = n;
    }

    static float anim(String key, boolean on, float speed) {
        float target = on ? 1f : 0f;
        float cur = ANIM.getOrDefault(key, target);
        cur += (target - cur) * (1f - (float) Math.exp(-speed * dt));
        if (Math.abs(target - cur) < 0.003f) cur = target;
        ANIM.put(key, cur);
        return cur;
    }

    // ---- shapes ---------------------------------------------------------------------------
    static void rrect(DrawContext c, int x, int y, int w, int h, int r, int col) {
        if (w <= 0 || h <= 0) return;
        r = Math.min(r, Math.min(w, h) / 2);
        if (r <= 0) { c.fill(x, y, x + w, y + h, col); return; }
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            int inset = r - (int) Math.round(Math.sqrt(r * (double) r - dy * dy));
            c.fill(x + inset, y + i, x + w - inset, y + i + 1, col);
            c.fill(x + inset, y + h - i - 1, x + w - inset, y + h - i, col);
        }
        c.fill(x, y + r, x + w, y + h - r, col);
    }

    static void rrectBorder(DrawContext c, int x, int y, int w, int h, int r, int border, int fill) {
        rrect(c, x, y, w, h, r, border);
        rrect(c, x + 1, y + 1, w - 2, h - 2, Math.max(0, r - 1), fill);
    }

    static void shadow(DrawContext c, int x, int y, int w, int h, int r) {
        for (int i = 1; i <= 7; i++) rrect(c, x - i, y - i + 4, w + 2 * i, h + 2 * i, r + i, 0x0E000000);
    }

    // ---- widgets --------------------------------------------------------------------------
    /** 34x18 switch; t is the 0..1 animation state. */
    static void toggle(DrawContext c, int x, int y, float t, int accent, P p) {
        rrect(c, x, y, 34, 18, 9, lerp(p.track, accent, t));
        rrect(c, x + 2 + Math.round(16 * t), y + 2, 14, 14, 7, 0xFFF4F2F5);
    }

    /** Slider with a 4px track centred on cy; t is 0..1. */
    static void slider(DrawContext c, int x, int cy, int w, float t, int accent, P p) {
        t = Math.max(0f, Math.min(1f, t));
        rrect(c, x, cy - 2, w, 4, 2, p.track);
        int fw = Math.round(w * t);
        if (fw > 0) rrect(c, x, cy - 2, Math.max(4, fw), 4, 2, accent);
        rrect(c, x + fw - 7, cy - 7, 14, 14, 7, alpha(accent, 70));
        rrect(c, x + fw - 5, cy - 5, 10, 10, 5, 0xFFF3E9E5);
    }

    static void gear(DrawContext c, int cx, int cy, int col, int hole) {
        rrect(c, cx - 2, cy - 9, 4, 4, 1, col); rrect(c, cx - 2, cy + 5, 4, 4, 1, col);
        rrect(c, cx - 9, cy - 2, 4, 4, 1, col); rrect(c, cx + 5, cy - 2, 4, 4, 1, col);
        rrect(c, cx - 8, cy - 8, 3, 3, 1, col); rrect(c, cx + 5, cy - 8, 3, 3, 1, col);
        rrect(c, cx - 8, cy + 5, 3, 3, 1, col); rrect(c, cx + 5, cy + 5, 3, 3, 1, col);
        rrect(c, cx - 6, cy - 6, 12, 12, 6, col);
        rrect(c, cx - 3, cy - 3, 6, 6, 3, hole);
    }

    /** Small 9px gear used on panel rows. */
    static void miniGear(DrawContext c, int cx, int cy, int col, int hole) {
        c.fill(cx - 1, cy - 4, cx + 1, cy - 2, col); c.fill(cx - 1, cy + 2, cx + 1, cy + 4, col);
        c.fill(cx - 4, cy - 1, cx - 2, cy + 1, col); c.fill(cx + 2, cy - 1, cx + 4, cy + 1, col);
        rrect(c, cx - 3, cy - 3, 6, 6, 3, col);
        c.fill(cx - 1, cy - 1, cx + 1, cy + 1, hole);
    }

    /** Tiny chevron: pointing down when open, right when collapsed. */
    static void chevron(DrawContext c, int cx, int cy, boolean down, int col) {
        for (int k = 0; k < 4; k++) {
            if (down) c.fill(cx - 3 + k, cy - 1 + k, cx + 4 - k, cy + k, col);
            else c.fill(cx - 1 + k, cy - 3 + k, cx + k, cy + 4 - k, col);
        }
    }

    static void itext(DrawContext c, TextRenderer tr, String s, int x, int y, int col, boolean shadow) {
        c.drawText(tr, Text.literal(s).formatted(Formatting.ITALIC), x, y, col, shadow);
    }

    // ---- background -----------------------------------------------------------------------
    private static final float[] SX = new float[150], SY = new float[150], SP = new float[150];
    static {
        Random r = new Random(11);
        for (int i = 0; i < SX.length; i++) { SX[i] = r.nextFloat(); SY[i] = r.nextFloat(); SP[i] = 0.4f + r.nextFloat() * 1.6f; }
    }

    static void background(DrawContext c, int w, int h, int tint) { background(c, w, h, tint, true); }

    static void background(DrawContext c, int w, int h, int tint, boolean stars) {
        c.fill(0, 0, w, h, tint);
        if (!stars) return;
        double t = System.currentTimeMillis() / 1000.0;
        for (int i = 0; i < SX.length; i++) {
            int a = (int) (80 + 70 * Math.sin(t * SP[i] + SP[i] * 10));
            int sz = i % 9 == 0 ? 2 : 1;
            int px = (int) (SX[i] * w), py = (int) (SY[i] * h);
            c.fill(px, py, px + sz, py + sz, alpha(0xFFBFCBFF, a));
        }
    }
}

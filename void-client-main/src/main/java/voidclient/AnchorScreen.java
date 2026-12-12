package voidclient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.Click;
import net.minecraft.text.Text;
import static voidclient.AutoAnchor.*;

public class AnchorScreen extends Screen {
    private final Screen parent;
    AnchorScreen(Screen parent) { super(Text.literal("AutoAnchor settings")); this.parent = parent; }

    private static final float[][] LIMITS = {{1, 20}, {0, 500}, {0, 500}};
    private static final String[] NAMES = {"Aim speed", "Min delay (ms)", "Max delay (ms)"};
    private static String onOff(boolean b) { return b ? "ON" : "OFF"; }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        c.drawCenteredTextWithShadow(textRenderer, "AUTO ANCHOR", width / 2, 10, 0xFFB794FF);
        String[] t = {"Mode: " + (onBind ? "On bind (V)" : "Looking at anchor"), "Detonate: " + onOff(detonate),
            "Double anchor: " + onOff(doubleAnchor), "Explosion item whitelist: " + onOff(whitelist),
            "Safe anchor: " + onOff(safeAnchor), "Aim assist: " + onOff(aimAssist)};
        float[] v = {aimSpeed, minDelay, maxDelay};
        int x = width / 2 - 110;
        for (int i = 0; i < 9; i++) {
            int y = 24 + i * 16;
            c.fill(x, y, x + 220, y + 14, 0xE0191426);
            if (i >= 6) {
                float[] l = LIMITS[i - 6];
                c.fill(x, y, x + (int) ((v[i - 6] - l[0]) / (l[1] - l[0]) * 220), y + 14, 0xFF4C2A85);
            }
            c.drawText(textRenderer, i < 6 ? t[i] : NAMES[i - 6] + ": " + Math.round(v[i - 6]), x + 6, y + 3, 0xFFFFFFFF, false);
        }
    }

    private void slide(int i, double mx) {
        float[] l = LIMITS[i];
        float v = (float) (l[0] + Math.max(0, Math.min(1, (mx - (width / 2 - 110)) / 220)) * (l[1] - l[0]));
        if (i == 0) aimSpeed = v;
        else if (i == 1) { minDelay = v; maxDelay = Math.max(maxDelay, v); }
        else { maxDelay = v; minDelay = Math.min(minDelay, v); }
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx=click.x(), my=click.y(); int button=click.button();
        if (Math.abs(mx - width / 2) > 110 || my < 24) return false;
        int i = (int) (my - 24) / 16;
        switch (i) {
            case 0 -> onBind = !onBind;
            case 1 -> detonate = !detonate;
            case 2 -> doubleAnchor = !doubleAnchor;
            case 3 -> whitelist = !whitelist;
            case 4 -> safeAnchor = !safeAnchor;
            case 5 -> aimAssist = !aimAssist;
            default -> { if (i < 9) slide(i - 6, mx); }
        }
        return true;
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        double mx=click.x(), my=click.y(); int button=click.button();
        int i = (int) (my - 24) / 16;
        if (i >= 6 && i < 9) slide(i - 6, mx);
        return true;
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}

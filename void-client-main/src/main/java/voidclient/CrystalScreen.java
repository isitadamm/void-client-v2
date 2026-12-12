package voidclient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.Click;
import net.minecraft.text.Text;
import static voidclient.CrystalAura.*;

public class CrystalScreen extends Screen {
    private final Screen parent;
    CrystalScreen(Screen parent) { super(Text.literal("CrystalAura settings")); this.parent = parent; }

    private static final float[][] LIMITS = {{1, 6}, {10, 360}, {0.5f, 18}, {0, 100}, {0, 500}, {0, 500}, {0, 36}};
    private static final String[] NAMES = {"Range (m)", "Max angle", "Aim speed", "Min efficiency %",
        "Min delay (ms)", "Max delay (ms)", "Max self damage (HP)"};

    private float[] values() { return new float[]{range, maxAngle, aimSpeed, minEfficiency, minDelay, maxDelay, maxSelf}; }

    private String[] toggles() {
        return new String[]{"Mode: " + (auto ? "Auto" : "Hold right-click"), "Target players: " + onOff(players),
            "Target mobs: " + onOff(mobs), "Target by: " + (byHealth ? "Health" : "Distance"),
            "Auto obsidian: " + onOff(autoObsidian), "Anti suicide: " + onOff(antiSuicide)};
    }
    private static String onOff(boolean b) { return b ? "ON" : "OFF"; }

    private int rowHeight() { return Math.max(10, Math.min(16, (height - 24) / 13)); }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        c.drawCenteredTextWithShadow(textRenderer, "CRYSTAL AURA", width / 2, 6, 0xFFB794FF);
        int x = width / 2 - 110, h = rowHeight();
        String[] t = toggles();
        float[] v = values();
        for (int i = 0; i < 13; i++) {
            int y = 20 + i * h;
            c.fill(x, y, x + 220, y + h - 1, 0xE0191426);
            if (i >= 6) {
                float[] l = LIMITS[i - 6];
                c.fill(x, y, x + (int) ((v[i - 6] - l[0]) / (l[1] - l[0]) * 220), y + h - 1, 0xFF4C2A85);
            }
            String label = i < 6 ? t[i] : NAMES[i - 6] + ": " + Math.round(v[i - 6] * 10) / 10f;
            c.drawText(textRenderer, label, x + 6, y + (h - 9) / 2, 0xFFFFFFFF, false);
        }
    }

    private void slide(int i, double mx) {
        float[] l = LIMITS[i];
        float v = (float) (l[0] + Math.max(0, Math.min(1, (mx - (width / 2 - 110)) / 220)) * (l[1] - l[0]));
        switch (i) {
            case 0 -> range = v;
            case 1 -> maxAngle = v;
            case 2 -> aimSpeed = v;
            case 3 -> minEfficiency = v;
            case 4 -> { minDelay = v; maxDelay = Math.max(maxDelay, v); }
            case 5 -> { maxDelay = v; minDelay = Math.min(minDelay, v); }
            default -> maxSelf = v;
        }
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx=click.x(), my=click.y(); int button=click.button();
        if (Math.abs(mx - width / 2) > 110 || my < 20) return false;
        int i = (int) (my - 20) / rowHeight();
        switch (i) {
            case 0 -> auto = !auto;
            case 1 -> players = !players;
            case 2 -> mobs = !mobs;
            case 3 -> byHealth = !byHealth;
            case 4 -> autoObsidian = !autoObsidian;
            case 5 -> antiSuicide = !antiSuicide;
            default -> { if (i < 13) slide(i - 6, mx); }
        }
        return true;
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        double mx=click.x(), my=click.y(); int button=click.button();
        int i = (int) (my - 20) / rowHeight();
        if (i >= 6 && i < 13) slide(i - 6, mx);
        return true;
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}

package voidclient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.Click;
import net.minecraft.text.Text;

public class HealthScreen extends Screen {
    private final Screen parent;
    HealthScreen(Screen parent) { super(Text.literal("Health settings")); this.parent = parent; }

    private void row(DrawContext c, int y, String label, boolean on) {
        c.fill(width / 2 - 110, y, width / 2 + 110, y + 14, on ? 0xFF4C2A85 : 0xE0191426);
        c.drawText(textRenderer, label, width / 2 - 104, y + 3, 0xFFFFFFFF, false);
    }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        c.drawCenteredTextWithShadow(textRenderer, "HEALTH TAGS", width / 2, 30, 0xFFB794FF);
        row(c, 50, "Players: " + (Esp.healthPlayers ? "ON" : "OFF"), Esp.healthPlayers);
        row(c, 70, "Mobs: " + (Esp.healthMobs ? "ON" : "OFF"), Esp.healthMobs);
        row(c, 90, String.format("Size: %.1fx (drag)", Esp.healthSize), false);
        c.fill(width / 2 - 110, 102, width / 2 - 110 + (int) ((Esp.healthSize - 0.5f) / 2.5f * 220), 104, 0xFF9D6BFF);
    }

    private void slide(double mx) {
        double t = Math.max(0, Math.min(1, (mx - (width / 2 - 110)) / 220));
        Esp.healthSize = (float) (0.5 + t * 2.5);
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx=click.x(), my=click.y(); int button=click.button();
        if (Math.abs(mx - width / 2) > 110) return false;
        if (my >= 50 && my < 64) Esp.healthPlayers = !Esp.healthPlayers;
        else if (my >= 70 && my < 84) Esp.healthMobs = !Esp.healthMobs;
        else if (my >= 90 && my < 104) slide(mx);
        return true;
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        double mx=click.x(), my=click.y(); int button=click.button();
        if (my >= 84 && my < 110) slide(mx);
        return true;
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}

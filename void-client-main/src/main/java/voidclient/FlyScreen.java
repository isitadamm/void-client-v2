package voidclient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.Click;
import net.minecraft.text.Text;

public class FlyScreen extends Screen {
    private final boolean boat;
    private final Screen parent;
    FlyScreen(boolean boat, Screen parent) {
        super(Text.literal("Fly settings"));
        this.boat = boat; this.parent = parent;
    }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        int x = width / 2 - 110, v = boat ? Fly.boatSpeed : Fly.speed;
        c.drawCenteredTextWithShadow(textRenderer, boat ? "BOAT FLY" : "FLY", width / 2, 30, 0xFFB794FF);
        c.fill(x, 50, x + 220, 64, 0xE0191426);
        c.drawText(textRenderer, "Speed: " + v + " blocks/s (drag)", x + 6, 53, 0xFFFFFFFF, false);
        c.fill(x, 62, x + (v - 5) * 220 / 95, 64, 0xFF9D6BFF);
    }

    private boolean slide(double mx, double my) {
        if (my < 44 || my > 70) return false;
        int v = (int) Math.max(5, Math.min(100, 5 + (mx - (width / 2 - 110)) * 95 / 220));
        if (boat) Fly.boatSpeed = v; else Fly.speed = v;
        return true;
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx=click.x(), my=click.y(); int button=click.button(); return slide(mx, my); }
    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        double mx=click.x(), my=click.y(); int button=click.button(); return slide(mx, my); }
    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}

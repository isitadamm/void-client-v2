package voidclient;
import net.minecraft.block.Block;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;

public class EspScreen extends Screen {
    private final boolean blocks;
    private final Screen parent;
    private String query = "";
    private int scroll;
    EspScreen(boolean blocks, Screen parent) {
        super(Text.literal("ESP settings"));
        this.blocks = blocks; this.parent = parent;
    }

    @Override protected void init() {
        if (!blocks) return;
        var field = new TextFieldWidget(textRenderer, width / 2 - 110, 70, 220, 16, Text.literal("Search"));
        field.setPlaceholder(Text.literal("Search blocks..."));
        field.setText(query);
        field.setChangedListener(s -> { query = s.toLowerCase().replace(' ', '_'); scroll = 0; });
        addDrawableChild(field);
    }

    private java.util.List<Block> matches() {
        return Registries.BLOCK.stream()
            .filter(b -> Registries.BLOCK.getId(b).getPath().contains(query))
            .sorted((a, b) -> Boolean.compare(!Esp.targets.contains(a), !Esp.targets.contains(b))).toList();
    }

    private void row(DrawContext c, int y, String label, boolean on) {
        c.fill(width / 2 - 110, y, width / 2 + 110, y + 14, on ? 0xFF4C2A85 : 0xE0191426);
        c.drawText(textRenderer, label, width / 2 - 104, y + 3, 0xFFFFFFFF, false);
    }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        c.drawCenteredTextWithShadow(textRenderer, blocks ? "BLOCK ESP" : "ENTITY ESP", width / 2, 10, 0xFFB794FF);
        int range = blocks ? Esp.blockRange : Esp.entityRange;
        row(c, 24, "Range: " + range + " blocks (drag)", false);
        c.fill(width / 2 - 110, 36, width / 2 - 110 + range * 220 / 512, 38, 0xFF9D6BFF);
        boolean tracers = blocks ? Esp.blockTracers : Esp.entityTracers;
        row(c, 44, "Tracers: " + (tracers ? "ON" : "OFF"), tracers);
        if (!blocks) {
            row(c, 62, "Players: " + (Esp.players ? "ON" : "OFF"), Esp.players);
            row(c, 80, "Mobs: " + (Esp.mobs ? "ON" : "OFF"), Esp.mobs);
            return;
        }
        var list = matches();
        for (int i = 0, y = 92; y < height - 14 && scroll + i < list.size(); i++, y += 16) {
            Block b = list.get(scroll + i);
            row(c, y, Registries.BLOCK.getId(b).getPath(), Esp.targets.contains(b));
        }
    }

    private void slide(double mx) {
        int v = (int) Math.max(16, Math.min(512, (mx - (width / 2 - 110)) * 512 / 220));
        if (blocks) { Esp.blockRange = v; Esp.reset(); } else Esp.entityRange = v;
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx=click.x(), my=click.y(); int button=click.button();
        if (super.mouseClicked(click, doubled)) return true;
        if (Math.abs(mx - width / 2) > 110) return false;
        if (my >= 24 && my < 38) slide(mx);
        else if (my >= 44 && my < 58) {
            if (blocks) Esp.blockTracers = !Esp.blockTracers; else Esp.entityTracers = !Esp.entityTracers;
        } else if (!blocks && my >= 62 && my < 76) Esp.players = !Esp.players;
        else if (!blocks && my >= 80 && my < 94) Esp.mobs = !Esp.mobs;
        else if (blocks && my >= 92 && my < height - 14) {
            var list = matches();
            int i = scroll + (int) (my - 92) / 16;
            if (i < list.size()) {
                Block b = list.get(i);
                if (!Esp.targets.remove(b)) Esp.targets.add(b);
                Esp.reset();
            }
        }
        return true;
    }

    @Override public boolean mouseDragged(Click click, double dx, double dy) {
        double mx=click.x(), my=click.y(); int button=click.button();
        if (my >= 18 && my < 42) { slide(mx); return true; }
        return super.mouseDragged(click, dx, dy);
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (blocks) scroll = Math.max(0, Math.min(matches().size() - 1, scroll - (int) Math.signum(v) * 3));
        return true;
    }

    @Override public void close() { client.setScreen(parent); }
    @Override public boolean shouldPause() { return false; }
}

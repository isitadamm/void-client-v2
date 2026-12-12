package voidclient;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.CharInput;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import java.util.*;
import java.util.function.*;
import org.lwjgl.glfw.GLFW;

/**
 * Single-window click GUI: category sidebar, module cards, and a settings pane with
 * switches / sliders. Pure presentation; every control writes the same fields the old GUI did.
 */
public class ClickGui extends Screen {
    private static final String[] CATS = {"All", "Combat", "ESP", "Fly", "Player", "Protection"};
    private static final String[] SUBS = {"Every module", "Combat modules", "Visual modules", "Movement modules", "Player utilities", "Safety modules"};
    static int theme = 1;

    private static final int HDR = 52, CARD_H = 52, GAP = 8;
    private int selected, moduleScroll, rowScroll, activeSlider = -1;
    private Module focused;
    private String search = "", numericInput = "";
    private boolean searchActive, waitingForBind, waitingForCrystalBind, editingNumber;
    private int sx, sy, sw, sh; // rect of the settings pane (docked in window mode, floating popup in panel mode)
    private boolean popupOpen;
    private int popupPanel, popupRowY, dragPanel = -1, dragDX, dragDY;
    private static final int PR = 22;
    private static final int[] PX = new int[6], PY = new int[6], ORDER = {1, 2, 3, 4, 5};
    private static final boolean[] PCOLL = new boolean[6];
    private static final int[] PSCROLL = new int[6];
    private static boolean panelsInit;
    private List<Row> curRows = List.of();
    private int[] rowY = new int[0];

    ClickGui() { super(Text.literal("Void Client")); }

    // ---- settings row model -------------------------------------------------------------
    private static final class Row {
        int type; // 0 toggle, 1 slider, 2 button, 3 text
        String label;
        Supplier<String> value;
        BooleanSupplier getB;
        Runnable action;
        double min, max, step;
        DoubleSupplier getD;
        DoubleConsumer setD;
        boolean typeable;
        int height() { return type == 1 ? 38 : type == 2 ? 40 : type == 3 ? 16 : 28; }
        static Row toggle(String label, BooleanSupplier get, Runnable flip) {
            Row r = new Row(); r.type = 0; r.label = label; r.getB = get; r.action = flip; return r;
        }
        static Row slider(String label, double min, double max, double step, DoubleSupplier get, DoubleConsumer set, Supplier<String> text) {
            Row r = new Row(); r.type = 1; r.label = label; r.min = min; r.max = max; r.step = step; r.getD = get; r.setD = set; r.value = text; return r;
        }
        static Row button(String label, Supplier<String> value, Runnable action) {
            Row r = new Row(); r.type = 2; r.label = label; r.value = value; r.action = action; return r;
        }
        static Row text(String label) { Row r = new Row(); r.type = 3; r.label = label; return r; }
    }

    private static String on(boolean v) { return v ? "ON" : "OFF"; }

    private List<Row> rows(Module m) {
        List<Row> rows = new ArrayList<>();
        String n = m.name;
        if (n.equals("FriendProtection")) {
            rows.add(Row.text("ONLINE PLAYERS · click to protect"));
            List<? extends PlayerEntity> players = client.world == null ? List.<PlayerEntity>of()
                : client.world.getPlayers().stream().filter(p -> p != client.player).toList();
            for (PlayerEntity p : players) rows.add(Row.toggle(p.getName().getString(), () -> Modules.isFriend(p), () -> Modules.toggleFriend(p)));
            if (players.isEmpty()) rows.add(Row.text("No other players are online"));
            return rows;
        }
        if (n.equals("BlockESP")) {
            rows.add(Row.slider("Range", 32, 512, 32, () -> Esp.blockRange, v -> { Esp.blockRange = (int) Math.round(v); Esp.reset(); }, () -> Esp.blockRange + " blocks"));
            rows.add(Row.button("Block list", () -> Esp.targets.size() + " selected blocks", () -> client.setScreen(new EspScreen(true, this))));
            rows.add(Row.toggle("Tracers", () -> Esp.blockTracers, () -> Esp.blockTracers = !Esp.blockTracers));
            return rows;
        }
        if (n.equals("EntityESP")) {
            rows.add(Row.toggle("Players", () -> Esp.players, () -> Esp.players = !Esp.players));
            rows.add(Row.toggle("Mobs", () -> Esp.mobs, () -> Esp.mobs = !Esp.mobs));
            rows.add(Row.slider("Range", 32, 512, 32, () -> Esp.entityRange, v -> Esp.entityRange = (int) Math.round(v), () -> Esp.entityRange + " blocks"));
            return rows;
        }
        if (n.equals("Health Indicator")) {
            rows.add(Row.toggle("Players", () -> Esp.healthPlayers, () -> Esp.healthPlayers = !Esp.healthPlayers));
            rows.add(Row.toggle("Mobs", () -> Esp.healthMobs, () -> Esp.healthMobs = !Esp.healthMobs));
            rows.add(Row.slider("Size", 0.5, 3, 0.5, () -> Esp.healthSize, v -> Esp.healthSize = (float) v, () -> String.format(Locale.ROOT, "%.1fx", Esp.healthSize)));
            return rows;
        }
        if (n.equals("PlayerCoords")) {
            rows.add(Row.slider("Maximum range", 32, 512, 32, () -> Esp.coordsRange, v -> Esp.coordsRange = (int) Math.round(v), () -> Esp.coordsRange + " blocks"));
            return rows;
        }
        if (m.category.equals("Fly")) {
            boolean boat = n.equals("BoatFly");
            Row r = boat
                ? Row.slider("Boat speed", 5, 100, 5, () -> Fly.boatSpeed, v -> Fly.boatSpeed = (int) Math.round(v), () -> editingNumber && focused == m ? numericInput + "_ (Enter)" : Fly.boatSpeed + " b/s")
                : Row.slider("Speed", 5, 500, 5, () -> Fly.speed, v -> Fly.speed = (int) Math.round(v), () -> editingNumber && focused == m ? numericInput + "_ (Enter)" : Fly.speed + " b/s");
            r.typeable = true;
            rows.add(r);
            rows.add(Row.text("Right click the slider to type a value"));
            return rows;
        }
        if (n.equals("AutoTotem")) {
            rows.add(Row.toggle("Open inventory", () -> Modules.autoTotemOpenInventory, () -> Modules.autoTotemOpenInventory = !Modules.autoTotemOpenInventory));
            rows.add(Row.slider("Delay", 0, 1000, 50, () -> Modules.autoTotemDelayMs, v -> Modules.autoTotemDelayMs = (int) Math.round(v), () -> Modules.autoTotemDelayMs + " ms"));
            return rows;
        }
        if (n.equals("Xray")) {
            rows.add(Row.text("Mode: Normal Xray"));
            rows.add(Row.text("Blocks hidden, ores visible."));
            rows.add(Row.text("Seed prediction mode needs a world-"));
            rows.add(Row.text("generation predictor."));
            return rows;
        }
        if (n.equals("AimAssist")) {
            rows.add(Row.slider("Range", 2, 12, 0.5, () -> Modules.aimAssistRange, v -> Modules.aimAssistRange = v, () -> String.format(Locale.ROOT, "%.1f", Modules.aimAssistRange)));
            rows.add(Row.slider("Turn strength", 0.1, 0.9, 0.1, () -> Modules.aimAssistStrength, v -> Modules.aimAssistStrength = (float) v, () -> Math.round(Modules.aimAssistStrength * 100) + "%"));
            rows.add(Row.slider("Field of view", 20, 180, 20, () -> Modules.aimAssistFov, v -> Modules.aimAssistFov = (float) v, () -> Math.round(Modules.aimAssistFov) + "°"));
            return rows;
        }
        if (n.equals("AutoClicker")) {
            rows.add(Row.slider("Clicks per second", 1, 20, 1, () -> Modules.autoClickerCps, v -> Modules.autoClickerCps = (int) Math.round(v), () -> String.valueOf(Modules.autoClickerCps)));
            return rows;
        }
        if (n.equals("AirPlace")) {
            rows.add(Row.text("Right-click empty air to place at your feet"));
            return rows;
        }
        if (n.equals("AutoAnchor")) {
            rows.add(Row.button("Mode", () -> AutoAnchor.onBind ? "On bind" : "Look at anchor", () -> AutoAnchor.onBind = !AutoAnchor.onBind));
            rows.add(Row.toggle("Detonate", () -> AutoAnchor.detonate, () -> AutoAnchor.detonate = !AutoAnchor.detonate));
            rows.add(Row.toggle("Double anchor", () -> AutoAnchor.doubleAnchor, () -> AutoAnchor.doubleAnchor = !AutoAnchor.doubleAnchor));
            rows.add(Row.toggle("Safe anchor", () -> AutoAnchor.safeAnchor, () -> AutoAnchor.safeAnchor = !AutoAnchor.safeAnchor));
            rows.add(Row.toggle("Aim assist", () -> AutoAnchor.aimAssist, () -> AutoAnchor.aimAssist = !AutoAnchor.aimAssist));
            return rows;
        }
        if (n.equals("CrystalAura")) {
            rows.add(Row.button("Activation", () -> CrystalAura.activationMode == 0 ? "Automatic" : CrystalAura.activationMode == 1 ? "Hold use key" : "Keybind toggle",
                () -> CrystalAura.activationMode = (CrystalAura.activationMode + 1) % 3));
            rows.add(Row.button("Activation key", () -> {
                if (waitingForCrystalBind) return "Press a key · Esc clears";
                if (CrystalAura.activationKeyCode < 0) return "Not bound";
                String k = GLFW.glfwGetKeyName(CrystalAura.activationKeyCode, 0);
                return k == null ? "Key " + CrystalAura.activationKeyCode : k;
            }, () -> waitingForCrystalBind = true));
            rows.add(Row.toggle("Fast crystal placement", () -> CrystalAura.fastPlace, () -> CrystalAura.fastPlace = !CrystalAura.fastPlace));
            rows.add(Row.slider("Fast delay", 0, 100, 5, () -> CrystalAura.fastDelayMs, v -> CrystalAura.fastDelayMs = (int) Math.round(v), () -> CrystalAura.fastDelayMs + " ms"));
            rows.add(Row.toggle("Target players", () -> CrystalAura.players, () -> CrystalAura.players = !CrystalAura.players));
            rows.add(Row.toggle("Target mobs", () -> CrystalAura.mobs, () -> CrystalAura.mobs = !CrystalAura.mobs));
            rows.add(Row.toggle("Target by health", () -> CrystalAura.byHealth, () -> CrystalAura.byHealth = !CrystalAura.byHealth));
            rows.add(Row.toggle("Auto obsidian", () -> CrystalAura.autoObsidian, () -> CrystalAura.autoObsidian = !CrystalAura.autoObsidian));
            rows.add(Row.toggle("Anti suicide", () -> CrystalAura.antiSuicide, () -> CrystalAura.antiSuicide = !CrystalAura.antiSuicide));
            return rows;
        }
        rows.add(Row.toggle("Enabled", () -> m.enabled, m::toggle));
        return rows;
    }

    private Row bindRow() {
        return Row.button("Keybind", () -> {
            if (waitingForBind) return "Press a key · Esc clears";
            String bind = focused.keyCode < 0 ? "Not bound" : String.valueOf(GLFW.glfwGetKeyName(focused.keyCode, 0));
            return bind.equals("null") ? "Key " + focused.keyCode : bind;
        }, () -> waitingForBind = true);
    }

    // ---- layout -------------------------------------------------------------------------
    private int w() { return Math.max(1, Math.min(width - 16, Math.min(830, (int) (width * 0.80)) * GuiSettingsScreen.scalePercent / 100)); }
    private int h() { return Math.max(1, Math.min(height - 16, Math.min(514, (int) (height * 0.75)) * GuiSettingsScreen.scalePercent / 100)); }
    private int x() { return (width - w()) / 2; }
    private int y() { return (height - h()) / 2; }
    private int bodyY() { return y() + HDR + 10; }
    private int bodyH() { return h() - HDR - 10 - 14; }
    private int sideWidth() { return Math.max(108, Math.min(190, w() / 5)); }
    private int rightWidth() { return Math.max(180, Math.min(290, (int) (w() * 0.32))); }
    private int mainX() { return x() + 14 + sideWidth() + 12; }
    private int rightX() { return x() + w() - 14 - rightWidth(); }
    private int mainW() { return rightX() - 12 - mainX(); }
    private int columns() { return mainW() >= 330 ? 2 : 1; }
    private int cardW() { return (mainW() - (columns() - 1) * 10) / columns(); }
    private int listY() { return bodyY() + 66; }
    private int visibleRows() { return Math.max(1, (bodyY() + bodyH() - 26 - listY()) / (CARD_H + GAP)); }
    private int catStep() { return Math.max(20, Math.min(32, (bodyH() - 30 - 44) / CATS.length)); }
    private int catH() { return Math.min(26, catStep() - 2); }
    private int gearX() { return x() + 14 + sideWidth() / 2; }
    private int gearY() { return bodyY() + bodyH() - 24; }
    private int bindY() { return sy + sh - 66; }

    private static String categoryKey(String category) { return category.equals("ESP") ? "Render" : category; }
    private int accent() { return GuiSettingsScreen.ACCENTS[GuiSettingsScreen.accentIndex]; }

    private List<Module> modules() {
        String q = search.toLowerCase(Locale.ROOT);
        return Modules.ALL.stream()
            .filter(m -> selected == 0 || m.category.equals(categoryKey(CATS[selected])))
            .filter(m -> q.isBlank() || m.name.toLowerCase(Locale.ROOT).contains(q) || m.info.toLowerCase(Locale.ROOT).contains(q)).toList();
    }

    private void setFocus(Module m) { focused = m; rowScroll = 0; editingNumber = false; activeSlider = -1; }

    // ---- rendering ----------------------------------------------------------------------
    @Override public void renderBackground(DrawContext c, int mx, int my, float d) {
        if (GuiSettingsScreen.backgroundBlur) super.renderBackground(c, mx, my, d);
        if (GuiSettingsScreen.style == 1) Ui.background(c, width, height, GuiSettingsScreen.backgroundBlur ? 0x50070A12 : 0x70070A12, false);
        else Ui.background(c, width, height, GuiSettingsScreen.backgroundBlur ? 0x90070A12 : 0xD2070A12, true);
    }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        Ui.frame();
        Ui.P p = Ui.pal();
        int a = accent();
        int x = x(), y = y(), w = w(), h = h();
        curRows = focused == null ? List.of() : rows(focused);
        if (activeSlider >= 0) {
            if (activeSlider < curRows.size() && GLFW.glfwGetMouseButton(client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS)
                applySlider(curRows.get(activeSlider), mx);
            else activeSlider = -1;
        }

        if (GuiSettingsScreen.style == 1) { renderPanels(c, mx, my, p, a); return; }

        // window + header
        Ui.shadow(c, x, y, w, h, 12);
        Ui.rrectBorder(c, x, y, w, h, 12, p.border, p.shell);
        Ui.rrect(c, x + 1, y + 1, w - 2, HDR, 11, p.header);
        c.fill(x + 1, y + HDR - 12, x + w - 1, y + HDR, p.header);
        c.fill(x + 1, y + HDR, x + w - 1, y + HDR + 1, p.border);
        Ui.rrect(c, x + 14, y + 11, 3, 28, 1, a);
        Ui.itext(c, textRenderer, "VOID CLIENT", x + 24, y + 11, p.text, true);
        c.drawText(textRenderer, "MODULES", x + 24, y + 29, p.sub, false);
        int pillW = 112, pillX = x + w - 14 - pillW;
        Ui.rrect(c, pillX, y + 12, pillW, 28, 8, p.sel);
        String catLabel = CATS[selected];
        Ui.itext(c, textRenderer, catLabel, pillX + (pillW - textRenderer.getWidth(catLabel)) / 2, y + 22, a, false);

        drawSidebar(c, mx, my, p, a);
        drawMain(c, mx, my, p, a);
        sx = rightX(); sy = bodyY(); sw = rightWidth(); sh = bodyH();
        drawSettingsPane(c, mx, my, p, a, "Right Shift / Esc to close");
    }

    private void drawSidebar(DrawContext c, int mx, int my, Ui.P p, int a) {
        int x = x(), by = bodyY(), side = sideWidth();
        Ui.rrect(c, x + 14, by, side, bodyH(), 10, p.sidebar);
        for (int i = 0; i < CATS.length; i++) {
            int ry = by + 30 + i * catStep(), rh = catH();
            boolean sel = i == selected, hov = Ui.in(mx, my, x + 20, ry, side - 12, rh);
            float t = Ui.anim("cat" + i, sel, 14f), hv = Ui.anim("cath" + i, hov && !sel, 16f);
            Ui.rrect(c, x + 20, ry, side - 12, rh, 7, Ui.lerp(Ui.lerp(p.sidebar, p.hover, hv * 0.6f), p.sel, t));
            Ui.rrect(c, x + 20, ry + rh / 2 - (int) (7 * t), 3, Math.max(2, (int) (14 * t)), 1, Ui.alpha(a, (int) (255 * t)));
            Ui.itext(c, textRenderer, CATS[i].toUpperCase(Locale.ROOT), x + 32, ry + (rh - 8) / 2, Ui.lerp(p.sub, p.text, Math.max(t, hv)), false);
        }
        boolean gh = Ui.in(mx, my, gearX() - 14, gearY() - 14, 28, 28);
        Ui.gear(c, gearX(), gearY(), Ui.lerp(p.sub, a, Ui.anim("gear", gh, 14f)), p.sidebar);
    }

    private void drawMain(DrawContext c, int mx, int my, Ui.P p, int a) {
        int by = bodyY(), mainX = mainX(), mainW = mainW();
        Ui.itext(c, textRenderer, CATS[selected], mainX + 2, by + 2, a, true);
        c.drawText(textRenderer, SUBS[selected], mainX + 2, by + 15, p.sub, false);
        Ui.rrectBorder(c, mainX, by + 32, mainW, 26, 8, searchActive ? Ui.alpha(a, 200) | 0xFF000000 : p.border, p.field);
        boolean caret = searchActive && (System.currentTimeMillis() / 500) % 2 == 0;
        String shown = search.isEmpty() && !searchActive ? "Search modules..." : search + (caret ? "_" : "");
        c.drawText(textRenderer, textRenderer.trimToWidth(shown, mainW - 24), mainX + 11, by + 41, search.isEmpty() ? p.sub : p.text, false);

        int cols = columns(), cw = cardW(), listY = listY(), rows = visibleRows();
        List<Module> list = modules();
        moduleScroll = Math.max(0, Math.min(moduleScroll, Math.max(0, list.size() - rows * cols)));
        for (int i = moduleScroll; i < list.size() && i < moduleScroll + rows * cols; i++) {
            Module m = list.get(i);
            int local = i - moduleScroll, cx = mainX + (local % cols) * (cw + 10), cy = listY + (local / cols) * (CARD_H + GAP);
            boolean hover = Ui.in(mx, my, cx, cy, cw, CARD_H), foc = m == focused;
            float t = Ui.anim("m:" + m.name, m.enabled, 12f), hv = Ui.anim("mh:" + m.name, hover, 16f);
            int bg = Ui.lerp(Ui.lerp(p.card, p.hover, hv), Ui.lerp(p.card, a, 0.14f), t);
            if (foc) Ui.rrectBorder(c, cx, cy, cw, CARD_H, 9, Ui.lerp(p.border, a, 0.65f), bg);
            else Ui.rrect(c, cx, cy, cw, CARD_H, 9, bg);
            Ui.rrect(c, cx + 1, cy + 9, 3, CARD_H - 18, 1, Ui.lerp(hover ? p.border : p.track, a, t));
            Ui.itext(c, textRenderer, textRenderer.trimToWidth(m.name, cw - 66), cx + 14, cy + 11, p.text, false);
            c.drawText(textRenderer, m.enabled ? "ON" : "OFF", cx + 14, cy + 31, Ui.lerp(p.sub, a, t), false);
            Ui.toggle(c, cx + cw - 46, cy + CARD_H / 2 - 9, t, a, p);
        }
        int total = (list.size() + cols - 1) / cols, vis = rows;
        if (total > vis) {
            int th = bodyY() + bodyH() - 26 - listY, bar = Math.max(14, th * vis / total);
            int pos = (th - bar) * (moduleScroll / cols) / Math.max(1, total - vis);
            Ui.rrect(c, mainX + mainW + 4, listY + pos, 3, bar, 1, Ui.alpha(p.sub, 140));
        }
        int active = (int) list.stream().filter(m -> m.enabled).count();
        c.drawText(textRenderer, "VOID CLIENT  /  " + CATS[selected].toUpperCase(Locale.ROOT), mainX + 2, by + bodyH() - 12, p.sub, false);
        String act = active + " active";
        c.drawText(textRenderer, act, mainX + mainW - textRenderer.getWidth(act), by + bodyH() - 12, p.sub, false);
    }

    private void drawSettingsPane(DrawContext c, int mx, int my, Ui.P p, int a, String footer) {
        Ui.rrect(c, sx, sy, sw, sh, 10, p.panel);
        int rx = sx + 16, rw = sw - 32;
        Ui.itext(c, textRenderer, "MODULE SETTINGS", rx, sy + 12, p.sub, false);
        if (focused == null) {
            Ui.itext(c, textRenderer, "Choose a module", rx, sy + 34, p.text, true);
            c.drawText(textRenderer, "Settings appear here.", rx, sy + 49, p.sub, false);
            c.drawText(textRenderer, footer, rx, sy + sh - 20, p.sub, false);
            return;
        }
        Ui.itext(c, textRenderer, textRenderer.trimToWidth(focused.name, rw), rx, sy + 30, p.text, true);
        c.drawText(textRenderer, textRenderer.trimToWidth(focused.info, rw), rx, sy + 44, p.sub, false);
        c.fill(rx, sy + 58, rx + rw, sy + 59, p.border);

        int ry = sy + 68, bottom = bindY() - 6;
        rowY = new int[curRows.size()];
        Arrays.fill(rowY, -1);
        rowScroll = Math.max(0, Math.min(rowScroll, Math.max(0, curRows.size() - 1)));
        for (int i = rowScroll; i < curRows.size(); i++) {
            Row r = curRows.get(i);
            if (ry + r.height() > bottom) break;
            rowY[i] = ry;
            drawRow(c, mx, my, p, a, r, i, rx, ry, rw);
            ry += r.height() + 6;
        }
        if (rowScroll > 0 || lastShown(curRows.size())) {
            String hint = "scroll for more";
            c.drawText(textRenderer, hint, rx + rw - textRenderer.getWidth(hint), sy + 12, p.sub, false);
        }
        drawRow(c, mx, my, p, a, bindRow(), -1, rx, bindY(), rw);
        c.drawText(textRenderer, footer, rx, sy + sh - 14, p.sub, false);
    }

    private boolean lastShown(int count) {
        for (int i = rowY.length - 1; i >= 0; i--) if (rowY[i] >= 0) return i < count - 1;
        return false;
    }

    private void drawRow(DrawContext c, int mx, int my, Ui.P p, int a, Row r, int idx, int rx, int y, int rw) {
        boolean hover = Ui.in(mx, my, rx - 6, y, rw + 12, r.height());
        String key = "row" + (focused == null ? "" : focused.name) + r.label;
        switch (r.type) {
            case 0 -> {
                boolean on = r.getB.getAsBoolean();
                if (hover) Ui.rrect(c, rx - 6, y, rw + 12, r.height(), 7, Ui.alpha(p.hover, 150));
                c.drawText(textRenderer, textRenderer.trimToWidth(r.label, rw - 44), rx, y + 10, p.text, false);
                Ui.toggle(c, rx + rw - 34, y + 5, Ui.anim(key, on, 14f), a, p);
            }
            case 1 -> {
                double v = r.getD.getAsDouble();
                c.drawText(textRenderer, textRenderer.trimToWidth(r.label, rw / 2), rx, y + 2, p.sub, false);
                String val = r.value.get();
                Ui.itext(c, textRenderer, val, rx + rw - textRenderer.getWidth(val), y + 2, a, false);
                Ui.slider(c, rx + 5, y + 25, rw - 10, (float) ((v - r.min) / (r.max - r.min)), a, p);
            }
            case 2 -> {
                c.drawText(textRenderer, r.label, rx, y + 2, p.sub, false);
                float hv = Ui.anim(key + "h", hover, 16f);
                Ui.rrect(c, rx, y + 15, rw, 24, 7, Ui.lerp(p.field, p.hover, hv));
                c.drawText(textRenderer, textRenderer.trimToWidth(r.value.get(), rw - 16), rx + 9, y + 23, p.text, false);
            }
            default -> c.drawText(textRenderer, textRenderer.trimToWidth(r.label, rw + 8), rx, y + 3, p.sub, false);
        }
    }

    private void applySlider(Row r, double mx) {
        int lx = sx + 16 + 5, lw = sw - 32 - 10;
        double t = Math.max(0, Math.min(1, (mx - lx) / (double) Math.max(1, lw)));
        double v = r.min + Math.round((t * (r.max - r.min)) / r.step) * r.step;
        r.setD.accept(Math.max(r.min, Math.min(r.max, v)));
    }

    // ---- input --------------------------------------------------------------------------
    /** Clicks inside the settings pane (docked or floating). */
    private boolean settingsClick(double mx, double my, int button) {
        int rx = sx + 16, rw = sw - 32;
        if (Ui.in(mx, my, rx, bindY(), rw, 40)) { waitingForBind = true; editingNumber = false; return true; }
        for (int i = 0; i < curRows.size() && i < rowY.length; i++) {
            if (rowY[i] < 0) continue;
            Row r = curRows.get(i);
            if (!Ui.in(mx, my, rx - 6, rowY[i], rw + 12, r.height())) continue;
            switch (r.type) {
                case 0, 2 -> { if (button == 0) r.action.run(); }
                case 1 -> {
                    if (r.typeable && button == 1) { editingNumber = true; numericInput = ""; }
                    else if (button == 0) { activeSlider = i; applySlider(r, mx); }
                }
                default -> {}
            }
            return true;
        }
        return false;
    }

    @Override public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        int button = click.button();
        if (waitingForBind || waitingForCrystalBind) return true;
        if (GuiSettingsScreen.style == 1) return panelClick(mx, my, button);
        int x = x(), side = sideWidth(), by = bodyY(), mainX = mainX(), mainW = mainW();

        if (Ui.in(mx, my, gearX() - 14, gearY() - 14, 28, 28)) { client.setScreen(new GuiSettingsScreen(this)); return true; }
        for (int i = 0; i < CATS.length; i++)
            if (Ui.in(mx, my, x + 20, by + 30 + i * catStep(), side - 12, catH())) { selected = i; moduleScroll = 0; setFocus(null); return true; }
        if (Ui.in(mx, my, mainX, by + 32, mainW, 26)) { searchActive = true; editingNumber = false; return true; }
        searchActive = false;

        int cols = columns(), cw = cardW(), listY = listY(), rows = visibleRows();
        List<Module> list = modules();
        for (int i = moduleScroll; i < list.size() && i < moduleScroll + rows * cols; i++) {
            int local = i - moduleScroll, cx = mainX + (local % cols) * (cw + 10), cy = listY + (local / cols) * (CARD_H + GAP);
            if (Ui.in(mx, my, cx, cy, cw, CARD_H)) {
                Module m = list.get(i);
                if (focused != m) setFocus(m);
                if (mx >= cx + cw - 58) m.toggle();
                return true;
            }
        }
        if (focused != null && settingsClick(mx, my, button)) return true;
        return super.mouseClicked(click, doubled);
    }

    // ---- panel layout (floating category panels, right click a module for its config) -------
    private int panelW() { return Math.max(112, Math.min(158, (width - 32 - 40) / 5)); }

    private List<Module> catMods(int i) {
        return Modules.ALL.stream().filter(m -> m.category.equals(categoryKey(CATS[i]))).toList();
    }

    /** Rows that fit on screen for this panel (it scrolls when its category has more). */
    private int visRows(int i) { return Math.max(1, Math.min(catMods(i).size(), (height - PY[i] - 26 - 14) / PR)); }

    private int panelH(int i) { return PCOLL[i] ? 26 : 26 + visRows(i) * PR + 8; }

    private void bringToFront(int panel) {
        int at = 0;
        for (int k = 0; k < ORDER.length; k++) if (ORDER[k] == panel) at = k;
        for (int k = at; k < ORDER.length - 1; k++) ORDER[k] = ORDER[k + 1];
        ORDER[ORDER.length - 1] = panel;
    }

    private void renderPanels(DrawContext c, int mx, int my, Ui.P p, int a) {
        int pw = panelW();
        if (!panelsInit) { for (int i = 1; i < CATS.length; i++) { PX[i] = 16 + (i - 1) * (pw + 10); PY[i] = 50; } panelsInit = true; }
        if (dragPanel >= 0) {
            if (GLFW.glfwGetMouseButton(client.getWindow().getHandle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS) { PX[dragPanel] = mx - dragDX; PY[dragPanel] = my - dragDY; }
            else dragPanel = -1;
        }
        for (int i = 1; i < CATS.length; i++) {
            PX[i] = Math.max(0, Math.min(PX[i], width - pw));
            PY[i] = Math.max(0, Math.min(PY[i], height - 26));
            PSCROLL[i] = Math.max(0, Math.min(PSCROLL[i], Math.max(0, catMods(i).size() - visRows(i))));
        }

        // title + settings gear (top right)
        Ui.rrect(c, 14, 12, 3, 26, 1, a);
        Ui.itext(c, textRenderer, "VOID CLIENT", 24, 12, p.text, true);
        c.drawText(textRenderer, "Left click toggles · right click for settings", 24, 26, p.sub, false);
        boolean gh = Ui.in(mx, my, width - 44, 10, 30, 30);
        float gt = Ui.anim("pgear", gh, 14f);
        Ui.rrectBorder(c, width - 44, 10, 30, 30, 9, Ui.lerp(p.border, a, gt), Ui.lerp(p.shell, p.hover, gt));
        Ui.gear(c, width - 29, 25, Ui.lerp(p.sub, a, gt), Ui.lerp(p.shell, p.hover, gt));

        for (int k = 0; k < ORDER.length; k++) {
            int i = ORDER[k], x = PX[i], y = PY[i], th = panelH(i);
            List<Module> list = catMods(i);
            Ui.shadow(c, x, y, pw, th, 9);
            Ui.rrectBorder(c, x, y, pw, th, 9, p.border, p.shell);
            Ui.rrect(c, x + 1, y + 1, pw - 2, 25, 8, p.header);
            if (!PCOLL[i]) { c.fill(x + 1, y + 14, x + pw - 1, y + 26, p.header); c.fill(x + 1, y + 26, x + pw - 1, y + 27, p.border); }
            Ui.itext(c, textRenderer, CATS[i].toUpperCase(Locale.ROOT), x + 10, y + 9, a, false);
            Ui.chevron(c, x + pw - 12, y + 12, !PCOLL[i], p.sub);
            if (PCOLL[i]) continue;
            int vis = visRows(i), off = PSCROLL[i];
            if (list.size() > vis) {
                int trackH = vis * PR - 2, bar = Math.max(10, trackH * vis / list.size());
                int pos = (trackH - bar) * off / Math.max(1, list.size() - vis);
                Ui.rrect(c, x + pw - 5, y + 30 + pos, 2, bar, 1, Ui.alpha(p.sub, 120));
            }
            for (int r = 0; r < vis; r++) {
                Module m = list.get(r + off);
                int ry = y + 30 + r * PR;
                boolean hover = Ui.in(mx, my, x + 4, ry, pw - 8, PR - 2), pop = popupOpen && focused == m;
                float t = Ui.anim("pm:" + m.name, m.enabled, 12f), hv = Ui.anim("pmh:" + m.name, hover || pop, 16f);
                int bg = Ui.lerp(Ui.lerp(p.shell, p.hover, hv), Ui.lerp(p.shell, a, 0.26f), t);
                Ui.rrect(c, x + 4, ry, pw - 8, PR - 2, 6, bg);
                if (t > 0.01f) Ui.rrect(c, x + 4, ry + 4, 2, PR - 10, 1, Ui.alpha(a, (int) (255 * t)));
                Ui.itext(c, textRenderer, textRenderer.trimToWidth(m.name, pw - 34), x + 12, ry + 7, Ui.lerp(Ui.lerp(p.sub, p.text, hv), a, t), false);
                Ui.miniGear(c, x + pw - 15, ry + (PR - 2) / 2, Ui.lerp(Ui.alpha(p.sub, 150), a, Math.max(t, pop ? 1f : 0f)), bg);
            }
        }

        if (popupOpen && focused != null) {
            int needed = 68 + 6 + 66;
            for (Row r : curRows) needed += r.height() + 6;
            sw = 236;
            sh = Math.min(needed, height - 16);
            sx = PX[popupPanel] + pw + 8;
            if (sx + sw > width - 8) sx = PX[popupPanel] - sw - 8;
            sx = Math.max(8, sx);
            sy = Math.max(8, Math.min(popupRowY - 10, height - sh - 8));
            Ui.shadow(c, sx, sy, sw, sh, 10);
            Ui.rrectBorder(c, sx, sy, sw, sh, 10, Ui.lerp(p.border, a, 0.5f), p.panel);
            drawSettingsPane(c, mx, my, p, a, "Click outside or Esc to close");
        }
    }

    private boolean panelClick(double mx, double my, int button) {
        if (Ui.in(mx, my, width - 44, 10, 30, 30)) { client.setScreen(new GuiSettingsScreen(this)); return true; }
        boolean inPopup = popupOpen && Ui.in(mx, my, sx, sy, sw, sh);
        if (inPopup) { settingsClick(mx, my, button); return true; }
        if (popupOpen && button == 0) popupOpen = false;
        int pw = panelW();
        for (int k = ORDER.length - 1; k >= 0; k--) {
            int i = ORDER[k], x = PX[i], y = PY[i];
            if (!Ui.in(mx, my, x, y, pw, panelH(i))) continue;
            bringToFront(i);
            if (my < y + 26) {
                if (button == 0) { dragPanel = i; dragDX = (int) mx - x; dragDY = (int) my - y; }
                else if (button == 1) PCOLL[i] = !PCOLL[i];
                return true;
            }
            List<Module> list = catMods(i);
            int r = (int) ((my - (y + 30)) / PR);
            if (my >= y + 30 && r >= 0 && r < visRows(i)) {
                Module m = list.get(r + PSCROLL[i]);
                if (button == 0) m.toggle();
                else if (button == 1) {
                    if (popupOpen && focused == m) popupOpen = false;
                    else { setFocus(m); popupOpen = true; popupPanel = i; popupRowY = y + 30 + r * PR; }
                }
            }
            return true;
        }
        if (button == 0) popupOpen = false;
        return true;
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        if (GuiSettingsScreen.style == 1) {
            if (popupOpen && Ui.in(mx, my, sx, sy, sw, sh)) { rowScroll = Math.max(0, rowScroll - (int) Math.signum(v)); return true; }
            for (int k = ORDER.length - 1; k >= 0; k--) {
                int i = ORDER[k];
                if (!PCOLL[i] && Ui.in(mx, my, PX[i], PY[i], panelW(), panelH(i))) {
                    PSCROLL[i] = Math.max(0, Math.min(PSCROLL[i] - (int) Math.signum(v), Math.max(0, catMods(i).size() - visRows(i))));
                    return true;
                }
            }
            return true;
        }
        if (focused != null && mx >= rightX()) rowScroll = Math.max(0, rowScroll - (int) Math.signum(v));
        else moduleScroll = Math.max(0, moduleScroll - (int) Math.signum(v) * columns());
        return true;
    }

    @Override public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();
        if (waitingForCrystalBind) { CrystalAura.activationKeyCode = keyCode == GLFW.GLFW_KEY_ESCAPE ? -1 : keyCode; waitingForCrystalBind = false; return true; }
        if (GuiSettingsScreen.style == 1 && popupOpen && keyCode == GLFW.GLFW_KEY_ESCAPE && !waitingForBind && !editingNumber) { popupOpen = false; return true; }
        if (waitingForBind) {
            focused.keyCode = keyCode == GLFW.GLFW_KEY_ESCAPE ? -1 : keyCode;
            if (focused.keyCode >= 0) Modules.suppressCurrentBindPress(focused);
            waitingForBind = false; return true;
        }
        if (editingNumber) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) { editingNumber = false; return true; }
            if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
                try {
                    int value = Math.max(1, Math.min(500, Integer.parseInt(numericInput)));
                    if (focused.name.equals("BoatFly")) Fly.boatSpeed = Math.min(100, value); else Fly.speed = value;
                } catch (NumberFormatException ignored) {}
                editingNumber = false; return true;
            }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !numericInput.isEmpty()) { numericInput = numericInput.substring(0, numericInput.length() - 1); return true; }
            return true;
        }
        if (searchActive) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) { searchActive = false; return true; }
            if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !search.isEmpty()) { search = search.substring(0, search.length() - 1); moduleScroll = 0; return true; }
            if (keyCode == GLFW.GLFW_KEY_ENTER) { searchActive = false; return true; }
        } else if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) { client.setScreen(null); return true; }
        return super.keyPressed(input);
    }

    @Override public boolean charTyped(CharInput input) {
        char chr = (char) input.codepoint();
        if (editingNumber) { if (chr >= '0' && chr <= '9' && numericInput.length() < 3) numericInput += chr; return true; }
        if (searchActive && chr >= 32 && chr < 127 && search.length() < 32) { search += chr; moduleScroll = 0; return true; }
        return super.charTyped(input);
    }

    @Override public boolean shouldPause() { return false; }
}

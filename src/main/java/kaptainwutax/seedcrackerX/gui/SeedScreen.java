package kaptainwutax.seedcrackerX.gui;

import com.seedfinding.mccore.version.MCVersion;
import com.seedfinding.mcfeature.structure.RegionStructure;
import kaptainwutax.seedcrackerX.SeedCracker;
import kaptainwutax.seedcrackerX.config.Config;
import kaptainwutax.seedcrackerX.config.ConfigScreen;
import kaptainwutax.seedcrackerX.config.StructureSave;
import kaptainwutax.seedcrackerX.cracker.DataAddedEvent;
import kaptainwutax.seedcrackerX.cracker.storage.DataStorage;
import kaptainwutax.seedcrackerX.cracker.storage.TimeMachine;
import kaptainwutax.seedcrackerX.finder.Finder;
import kaptainwutax.seedcrackerX.finder.ReloadFinders;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/**
 * SeedCracker screen: live status and found seeds, finder toggles and settings in one place.
 * Black / grey, drawn directly (no widgets). Opened with a key, see SeedGui.
 */
public final class SeedScreen extends Screen {
    private static final int DIM = 0xB0000000, LINE = 0xFF3A3A3F, PANEL = 0xFF0C0C0E, ROW = 0xFF1A1A1D, ROW_HOVER = 0xFF2A2A2E;
    private static final int TEXT = 0xFFE4E4E6, MUTED = 0xFF8C8C92, OFF = 0xFF55555B, BAR_BG = 0xFF26262A, BAR = 0xFFC8C8CE;

    private static final String[] TABS = {"Status", "Finders", "Settings"};
    private static int lastTab = 0;   // reopen on the tab you left

    private record Hit(int x, int y, int w, int h, IntConsumer click) {}

    private final List<Hit> hits = new ArrayList<>();
    private final List<MCVersion> versions = new ArrayList<>();
    private int tab = lastTab, scroll, contentHeight, areaTop, areaBottom, copiedFrames, refresh;

    // Snapshot of the cracker state, refreshed a few times a second (never computed per frame).
    private double baseBits, wantedBits = 32, liftingBits;
    private int pillarSeeds, structureSeeds;
    private final List<Long> worldSeeds = new ArrayList<>();

    public SeedScreen() {
        super(Component.literal("Seed Cracker"));
        for (MCVersion v : MCVersion.values()) {
            if (!v.isOlderThan(MCVersion.v1_8)) versions.add(v);
        }
        snapshot();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float pt) {}

    @Override
    public void tick() {
        if (copiedFrames > 0) copiedFrames--;
        if (++refresh >= 5) { refresh = 0; snapshot(); }
    }

    private void snapshot() {
        try {
            DataStorage s = SeedCracker.get().getDataStorage();
            baseBits = s.getBaseBits();
            wantedBits = s.getWantedBits();
            liftingBits = s.getLiftingBits();
            TimeMachine t = s.getTimeMachine();
            pillarSeeds = t.pillarSeeds == null ? 0 : t.pillarSeeds.size();
            structureSeeds = t.structureSeeds.size();
            worldSeeds.clear();
            int n = 0;
            for (long seed : t.worldSeeds) {
                worldSeeds.add(seed);
                if (++n >= 6) break;
            }
        } catch (Exception ignored) {
            // the worker threads were changing the data: keep the previous numbers
        }
    }

    // ------------------------------------------------------------------ render

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float pt) {
        hits.clear();
        g.fill(0, 0, width, height, DIM);
        int pw = Math.min(400, width - 16), ph = Math.min(260, height - 16);
        int px = (width - pw) / 2, py = (height - ph) / 2;
        g.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, LINE);
        g.fill(px, py, px + pw, py + ph, PANEL);

        g.text(font, "Seed Cracker", px + 10, py + 9, TEXT);
        boolean on = Config.get().active;
        String state = on ? "Cracker ON" : "Cracker OFF";
        g.text(font, state, px + pw - 10 - font.width(state), py + 9, on ? TEXT : OFF);

        int tx = px + 10;
        for (int i = 0; i < TABS.length; i++) {
            final int idx = i;
            int w = font.width(TABS[i]) + 20;
            boolean sel = tab == i;
            boolean hov = inside(mx, my, tx, py + 24, w, 16);
            g.fill(tx, py + 24, tx + w, py + 40, sel ? ROW_HOVER : hov ? ROW : PANEL);
            if (sel) g.fill(tx, py + 39, tx + w, py + 40, TEXT);
            g.text(font, TABS[i], tx + 10, py + 28, sel ? TEXT : MUTED);
            hits.add(new Hit(tx, py + 24, w, 16, b -> { tab = idx; lastTab = idx; scroll = 0; }));
            tx += w + 4;
        }
        g.fill(px + 10, py + 40, px + pw - 10, py + 41, LINE);

        areaTop = py + 48;
        areaBottom = py + ph - 10;
        int cx = px + 10, cw = pw - 20;
        switch (tab) {
            case 0 -> drawStatus(g, mx, my, cx, areaTop, cw);
            case 1 -> drawFinders(g, mx, my, cx, cw);
            default -> drawSettings(g, mx, my, cx, areaTop, cw);
        }
    }

    private void drawStatus(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w) {
        String head;
        if (worldSeeds.size() == 1) head = "World seed found";
        else if (worldSeeds.size() > 1) head = worldSeeds.size() + "+ world seeds, keep exploring";
        else if (structureSeeds > 0) head = "Structure seed found, searching the world seed...";
        else if (pillarSeeds > 0) head = "Pillar seed found, searching...";
        else head = "Collecting data: explore and look at structures";
        g.text(font, head, x, y, TEXT);
        y += 14;

        for (long seed : worldSeeds) {
            String s = String.valueOf(seed);
            final long copy = seed;
            boolean hov = inside(mx, my, x, y, w, 16);
            g.fill(x, y, x + w, y + 16, hov ? ROW_HOVER : ROW);
            g.text(font, s, x + 6, y + 4, TEXT);
            String hint = copiedFrames > 0 && hov ? "Copied" : "Click to copy";
            g.text(font, hint, x + w - 6 - font.width(hint), y + 4, MUTED);
            hits.add(new Hit(x, y, w, 16, b -> { minecraft.keyboardHandler.setClipboard(String.valueOf(copy)); copiedFrames = 40; }));
            y += 18;
        }
        if (worldSeeds.isEmpty()) y += 2;

        y = bar(g, x, y, w, "Structure data", baseBits, wantedBits);
        y = bar(g, x, y, w, "Lifting data", liftingBits, 40);
        g.text(font, "Pillar seeds: " + pillarSeeds + "     Structure seeds: " + structureSeeds, x, y + 2, MUTED);

        int by = areaBottom - 18, bw = (w - 8) / 3;
        button(g, mx, my, x, by, bw, 18, "Clear data", b -> SeedCracker.get().reset());
        button(g, mx, my, x + bw + 4, by, bw, 18, "Restore data", b -> restore());
        button(g, mx, my, x + 2 * (bw + 4), by, bw, 18, "Reload finders", b -> {
            if (minecraft.player != null && minecraft.level != null) new ReloadFinders().reload();
        });
    }

    private int bar(GuiGraphicsExtractor g, int x, int y, int w, String label, double value, double max) {
        g.text(font, label, x, y, MUTED);
        String num = String.format("%d / %d bits", (int) value, (int) max);
        g.text(font, num, x + w - font.width(num), y, TEXT);
        g.fill(x, y + 11, x + w, y + 15, BAR_BG);
        int fill = (int) (w * Math.max(0, Math.min(1, value / max)));
        g.fill(x, y + 11, x + fill, y + 15, BAR);
        return y + 22;
    }

    private void drawFinders(GuiGraphicsExtractor g, int mx, int my, int x, int w) {
        int y = areaTop - scroll;
        int total = 0;
        g.enableScissor(x - 2, areaTop, x + w + 2, areaBottom);
        for (Finder.Category cat : Finder.Category.values()) {
            String name = cat.name().charAt(0) + cat.name().substring(1).toLowerCase();
            g.text(font, name, x + 2, y + 4, TEXT);
            int bw = 38;
            small(g, mx, my, x + w - 2 * bw - 6, y, bw, 14, "All on", b -> setCategory(cat, true));
            small(g, mx, my, x + w - bw, y, bw, 14, "All off", b -> setCategory(cat, false));
            y += 18; total += 18;
            for (Finder.Type type : Finder.Type.getForCategory(cat)) {
                String label = Component.translatable(type.nameKey).getString();
                toggle(g, mx, my, x, y, w, label, type.enabled.get(), () -> { type.enabled.set(!type.enabled.get()); Config.save(); });
                y += 18; total += 18;
            }
            y += 4; total += 4;
        }
        g.disableScissor();
        contentHeight = total;
        scroll = Math.max(0, Math.min(scroll, contentHeight - (areaBottom - areaTop)));
    }

    private void drawSettings(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w) {
        Config c = Config.get();
        toggle(g, mx, my, x, y, w, "Cracker active", c.active, () -> { c.active = !c.active; Config.save(); });
        y += 18;
        toggle(g, mx, my, x, y, w, "Debug messages in chat", c.debug, () -> { c.debug = !c.debug; Config.save(); });
        y += 18;
        toggle(g, mx, my, x, y, w, "Anti-xray bypass (dungeon floors)", c.antiXrayBypass, () -> { c.antiXrayBypass = !c.antiXrayBypass; Config.save(); });
        y += 18;
        choice(g, mx, my, x, y, w, "Render outlines", c.render.name(), d -> {
            Config.RenderType[] all = Config.RenderType.values();
            c.render = all[(c.render.ordinal() + d + all.length) % all.length];
            Config.save();
        });
        y += 18;
        choice(g, mx, my, x, y, w, "Minecraft version", c.getVersion().name, d -> {
            int i = Math.max(0, versions.indexOf(c.getVersion()));
            c.setVersion(versions.get((i + d + versions.size()) % versions.size()));
            Config.save();
        });
        y += 22;
        g.text(font, "Version choice: left click next, right click previous.", x, y, MUTED);
        button(g, mx, my, x, areaBottom - 18, w, 18, "Advanced settings...", b -> minecraft.gui.setScreen(new ConfigScreen().getConfigScreenByCloth(this)));
    }

    // ------------------------------------------------------------------ widgets

    private void toggle(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, boolean value, Runnable flip) {
        if (y + 8 < areaTop || y + 8 > areaBottom) return;
        boolean hov = inside(mx, my, x, y, w, 16);
        g.fill(x, y, x + w, y + 16, hov ? ROW_HOVER : ROW);
        g.text(font, label, x + 6, y + 4, TEXT);
        String s = value ? "ON" : "OFF";
        int pw = font.width("OFF") + 10;
        g.fill(x + w - pw - 4, y + 2, x + w - 4, y + 14, value ? BAR : BAR_BG);
        g.text(font, s, x + w - 4 - pw / 2 - font.width(s) / 2, y + 4, value ? PANEL : MUTED);
        hits.add(new Hit(x, y, w, 16, b -> flip.run()));
    }

    private void choice(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, String value, IntConsumer step) {
        boolean hov = inside(mx, my, x, y, w, 16);
        g.fill(x, y, x + w, y + 16, hov ? ROW_HOVER : ROW);
        g.text(font, label, x + 6, y + 4, TEXT);
        g.text(font, "< " + value + " >", x + w - 6 - font.width("< " + value + " >"), y + 4, MUTED);
        hits.add(new Hit(x, y, w, 16, b -> step.accept(b == 1 ? -1 : 1)));
    }

    private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, IntConsumer click) {
        boolean hov = inside(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, hov ? ROW_HOVER : ROW);
        if (hov) g.fill(x, y, x + 2, y + h, TEXT);
        g.text(font, label, x + (w - font.width(label)) / 2, y + (h - 8) / 2, TEXT);
        hits.add(new Hit(x, y, w, h, click));
    }

    private void small(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, int h, String label, IntConsumer click) {
        if (y + 7 < areaTop || y + 7 > areaBottom) return;
        boolean hov = inside(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, hov ? ROW_HOVER : ROW);
        g.text(font, label, x + (w - font.width(label)) / 2, y + 3, hov ? TEXT : MUTED);
        hits.add(new Hit(x, y, w, h, click));
    }

    private static boolean inside(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    // ------------------------------------------------------------------ actions

    private static void setCategory(Finder.Category cat, boolean on) {
        Finder.Type.getForCategory(cat).forEach(t -> t.enabled.set(on));
        Config.save();
    }

    private static void restore() {
        var saved = StructureSave.loadStructures();
        for (RegionStructure.Data<?> data : saved) {
            SeedCracker.get().getDataStorage().addBaseData(data, DataAddedEvent.POKE_LIFTING);
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() > 2) return false;   // this launcher also sends a second event (button 3) with a tap
        int mx = (int) event.x(), my = (int) event.y();
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (inside(mx, my, h.x(), h.y(), h.w(), h.h())) {
                h.click().accept(event.button());
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (tab == 1) {
            scroll = Math.max(0, Math.min(scroll - (int) (sy * 18), Math.max(0, contentHeight - (areaBottom - areaTop))));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public void removed() {
        Config.save();
    }
}

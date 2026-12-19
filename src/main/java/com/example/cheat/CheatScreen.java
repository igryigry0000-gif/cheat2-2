package com.example.cheat;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class CheatScreen extends Screen {
    private static final int CW = 118, RH = 15, HH = 20, GAP = 8, ACC = 0xFF4F8CFF;

    private static class Row {
        String n;
        BooleanSupplier on;
        Runnable click, alt;
        Supplier<String> val;
        float min, max;
        Supplier<Float> get;
        Consumer<Float> set;
    }

    private record Col(String title, List<Row> rows) {}

    private final List<Col> cols = new ArrayList<>();
    private Row drag;
    private int dragCol, x0, y0;

    public CheatScreen() {
        super(Text.literal("Cheat Menu"));
    }

    private Row tog(String n) {
        Row r = new Row();
        r.n = n;
        r.on = () -> Modules.get(n);
        r.click = () -> Modules.set(n, !Modules.get(n));
        return r;
    }

    private Row sld(String n, float min, float max, Supplier<Float> g, Consumer<Float> s) {
        Row r = new Row();
        r.n = n; r.min = min; r.max = max; r.get = g; r.set = s;
        return r;
    }

    private Row cyc(String n, Supplier<String> v, Runnable next, Runnable prev) {
        Row r = new Row();
        r.n = n; r.val = v; r.click = next; r.alt = prev;
        return r;
    }

    @Override
    protected void init() {
        cols.clear();
        for (String cat : Modules.CATS) {
            List<Row> rs = new ArrayList<>();
            for (Modules.M m : Modules.ALL) if (m.cat().equals(cat)) rs.add(tog(m.name()));
            cols.add(new Col(cat, rs));
        }
        List<Row> st = new ArrayList<>();
        st.add(sld("Range", 2, 6, () -> Settings.range, v -> Settings.range = v));
        st.add(sld("ESP Range", 8, 64, () -> Settings.espRange, v -> Settings.espRange = v));
        st.add(sld("Aim Smooth", 0.05f, 1f, () -> Settings.aimSmooth, v -> Settings.aimSmooth = v));
        st.add(sld("Turn Speed", 5, 90, () -> Settings.turnSpeed, v -> Settings.turnSpeed = v));
        st.add(cyc("Rotation", () -> Settings.ROT_NAMES[Settings.rotMode],
                () -> Settings.rotMode = (Settings.rotMode + 1) % 3, () -> Settings.rotMode = (Settings.rotMode + 2) % 3));
        st.add(cyc("Targets", () -> Settings.TARGET_NAMES[Settings.targetMode],
                () -> Settings.targetMode = (Settings.targetMode + 1) % 3, () -> Settings.targetMode = (Settings.targetMode + 2) % 3));
        cols.add(new Col("Settings", st));
        int total = cols.size() * CW + (cols.size() - 1) * GAP;
        x0 = (width - total) / 2;
        y0 = Math.max(10, height / 2 - 110);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private String fmt(Row r) {
        float v = r.get.get();
        return r.max - r.min >= 20 ? String.valueOf(Math.round(v)) : String.format("%.2f", v);
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        renderBackground(ctx, mx, my, delta);
        for (int i = 0; i < cols.size(); i++) {
            Col c = cols.get(i);
            int cx = x0 + i * (CW + GAP);
            int h = HH + c.rows().size() * RH + 4;
            ctx.fill(cx - 1, y0 - 1, cx + CW + 1, y0 + h + 1, 0x60000000);
            ctx.fill(cx, y0, cx + CW, y0 + h, 0xE0101218);
            ctx.fill(cx, y0, cx + CW, y0 + HH, 0xFF181B24);
            ctx.fill(cx, y0 + HH - 1, cx + CW, y0 + HH, ACC);
            ctx.drawCenteredTextWithShadow(textRenderer, c.title(), cx + CW / 2, y0 + 6, 0xFFFFFFFF);
            for (int j = 0; j < c.rows().size(); j++) {
                Row r = c.rows().get(j);
                int ry = y0 + HH + j * RH;
                boolean hov = mx >= cx && mx < cx + CW && my >= ry && my < ry + RH;
                if (hov || r == drag) ctx.fill(cx, ry, cx + CW, ry + RH, 0x30FFFFFF);
                if (r.get != null) {
                    float t = (r.get.get() - r.min) / (r.max - r.min);
                    ctx.fill(cx + 3, ry + RH - 3, cx + 3 + (int) ((CW - 6) * t), ry + RH - 1, ACC);
                    String s = fmt(r);
                    ctx.drawText(textRenderer, r.n, cx + 6, ry + 3, 0xFFDDDDDD, false);
                    ctx.drawText(textRenderer, s, cx + CW - 6 - textRenderer.getWidth(s), ry + 3, ACC, false);
                } else if (r.val != null) {
                    String s = r.val.get();
                    ctx.drawText(textRenderer, r.n, cx + 6, ry + 3, 0xFFDDDDDD, false);
                    ctx.drawText(textRenderer, s, cx + CW - 6 - textRenderer.getWidth(s), ry + 3, ACC, false);
                } else {
                    boolean on = r.on.getAsBoolean();
                    if (on) ctx.fill(cx, ry, cx + 2, ry + RH, ACC);
                    ctx.drawText(textRenderer, r.n, cx + 6, ry + 3, on ? ACC : 0xFF9AA3B8, false);
                }
            }
        }
        ctx.drawCenteredTextWithShadow(textRenderer, "ЛКМ вкл/выкл  |  ПКМ назад  |  Только одиночный мир",
                width / 2, y0 + 190, 0xFF7F89A0);
    }

    private void upd(double mx) {
        float t = (float) MathHelper.clamp((mx - (x0 + dragCol * (CW + GAP))) / CW, 0, 1);
        float v = drag.min + t * (drag.max - drag.min);
        v = drag.max - drag.min >= 20 ? Math.round(v) : Math.round(v * 100) / 100f;
        drag.set.accept(v);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        for (int i = 0; i < cols.size(); i++) {
            int cx = x0 + i * (CW + GAP);
            if (mx < cx || mx >= cx + CW) continue;
            List<Row> rows = cols.get(i).rows();
            for (int j = 0; j < rows.size(); j++) {
                int ry = y0 + HH + j * RH;
                if (my < ry || my >= ry + RH) continue;
                Row r = rows.get(j);
                if (r.get != null) {
                    drag = r;
                    dragCol = i;
                    upd(mx);
                } else if (button == 1 && r.alt != null) {
                    r.alt.run();
                } else {
                    r.click.run();
                }
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag != null) {
            upd(mx);
            return true;
        }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        drag = null;
        return super.mouseReleased(mx, my, button);
    }
}

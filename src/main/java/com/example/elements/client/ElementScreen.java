package com.example.elements.client;

import com.example.elements.*;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.util.text.StringTextComponent;

import java.util.Random;

/** Открыто, пока зажата H. Наведи мышь и отпусти клавишу (или кликни). */
public class ElementScreen extends Screen {
    private Element hovered;
    private final float[] lift = new float[Element.values().length];
    private final long opened = System.currentTimeMillis();
    private long last = opened;

    public ElementScreen() {
        super(new StringTextComponent("Выбор стихии"));
    }

    @Override
    public void render(MatrixStack ms, int mouseX, int mouseY, float partial) {
        long now = System.currentTimeMillis();
        float time = (now - opened) / 1000F, step = Math.min(1F, (now - last) / 90F);
        last = now;
        fillGradient(ms, 0, 0, width, height, 0xD0080A18, 0xF0150A20);

        int count = Element.values().length, gap = 6, h = 108;
        int w = Math.min(88, (width - 16 - gap * (count - 1)) / count);
        int left = (width - (w * count + gap * (count - 1))) / 2;
        int top = Math.max(34, height / 2 - 90);
        int level = minecraft.player.experienceLevel;
        Draw.center(ms, "✦  ВЫБЕРИ СТИХИЮ  ✦", width / 2F, top - 26, 0xFFE9B0);
        Draw.center(ms, "Твой уровень: " + level, width / 2F, top - 14, 0x80FF80);

        Element before = hovered;
        hovered = null;
        String current = ClientData.data.getString("element");
        for (Element e : Element.values()) {
            int i = e.ordinal(), x = left + i * (w + gap);
            boolean open = level >= e.level;
            boolean over = mouseX >= x && mouseX < x + w && mouseY >= top - 8 && mouseY < top + h;
            if (over) hovered = e;
            lift[i] += ((over ? 1F : 0F) - lift[i]) * step;
            int y = top - (int) (lift[i] * 8) + (int) (Math.max(0F, 0.4F - time + i * 0.07F) * 120);
            int rgb = e.color & 0xFFFFFF;
            int glow = (int) (lift[i] * 150) << 24 | rgb;
            Draw.image(ms, Draw.fx("glow"), x - 24, y - 20, w + 48, glow);
            Draw.panel(ms, x, y, w, h, 0xF0121420, open ? (over ? 0xFFFFFFFF : e.color) : 0xFF44444C);
            fillGradient(ms, x + 3, y + 3, x + w - 3, y + 52, (open ? 0x70000000 : 0x25000000) | rgb, rgb);

            // искры, поднимающиеся по карточке
            if (open) {
                Random r = new Random(i);
                for (int n = 0; n < 7; n++) {
                    float phase = (time * (0.25F + r.nextFloat() * 0.3F) + r.nextFloat()) % 1F;
                    int px = x + 6 + r.nextInt(Math.max(1, w - 18));
                    int py = y + h - 14 - (int) (phase * (h - 24));
                    Draw.image(ms, Draw.fx(Draw.id(e)), px, py, 7, (int) ((1F - phase) * 170) << 24 | rgb);
                }
            }
            int bob = open ? (int) (Math.sin(time * 2.5 + i) * 2) : 0;
            Draw.image(ms, Draw.gui(Draw.id(e)), x + w / 2 - 22, y + 9 + bob, 44, open ? 0xFFFFFFFF : 0xFF505058);
            if (!open) Draw.image(ms, Draw.gui("lock"), x + w / 2 - 13, y + 20, 26, 0xFFFFFFFF);
            Draw.center(ms, e.title, x + w / 2F, y + 62, open ? rgb : 0x80808A);

            // прогресс до нужного уровня
            fill(ms, x + 8, y + 76, x + w - 8, y + 80, 0xFF2A2C38);
            int bar = (int) ((w - 16) * Math.min(1F, level / (float) e.level));
            fill(ms, x + 8, y + 76, x + 8 + bar, y + 80, open ? 0xFF55E070 : 0xFFE0A030);
            Draw.center(ms, Math.min(level, e.level) + " / " + e.level, x + w / 2F, y + 84, 0xC8C8D0);
            String state = e.name().equals(current) ? "✔ НАДЕТА" : open ? "Доступна" : "Закрыта";
            Draw.center(ms, state, x + w / 2F, y + 96, e.name().equals(current) ? 0xFFDD55 : open ? 0x66FF88 : 0xFF6666);
        }
        if (hovered != null && hovered != before) Draw.sound(ModSounds.HOVER.get(), 0.9F + hovered.ordinal() * 0.1F);

        int pw = Math.min(408, width - 16), px = (width - pw) / 2, py = top + h + 10;
        if (hovered == null) {
            Draw.center(ms, "Наведи на стихию и отпусти H", width / 2F, py + 8, 0x9090A0);
            return;
        }
        Draw.panel(ms, px, py, pw, 62, 0xE0121420, hovered.color);
        Draw.center(ms, hovered.passive, width / 2F, py + 6, 0xFFFFAA);
        for (int i = 0; i < 6; i++) {
            int x = px + 10 + (i % 2) * (pw / 2);
            String key = ClientSetup.ABILITIES[i].getTranslatedKeyMessage().getString();
            Draw.text(ms, "[" + key + "] " + hovered.abilities[i].replace("УЛЬТА: ", "★ "), x, py + 20 + (i / 2) * 13,
                    i == 5 ? 0xFFCC44 : 0xDDDDE4);
        }
    }

    private void choose() {
        if (hovered != null) Network.CHANNEL.sendToServer(new Network.Action(Network.SELECT, hovered.name()));
        onClose();
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        if (button == 0 && hovered != null) {
            choose();
            return true;
        }
        return false;
    }

    @Override
    public boolean keyReleased(int key, int scan, int mods) {
        if (ClientSetup.SELECT.matches(key, scan)) {
            choose();
            return true;
        }
        return super.keyReleased(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

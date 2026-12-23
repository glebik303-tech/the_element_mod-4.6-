package com.example.elements.client;

import com.example.elements.*;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.StringTextComponent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

public class QuestScreen extends Screen {
    private static final String[] TABS = {"Все", "Охота", "Добыча", "Сдача", "Прочее"};
    private static final int ROW = 34;
    private int scroll, tab;

    public QuestScreen() {
        super(new StringTextComponent("Задания"));
    }

    private int pw() {
        return Math.min(380, width - 16);
    }

    private int left() {
        return (width - pw()) / 2;
    }

    private int rows() {
        return Math.max(1, (height - 80) / ROW);
    }

    private List<Quest> shown() {
        List<Quest> list = new ArrayList<>();
        for (Quest q : Quest.ALL) {
            int group = q.type == Quest.Type.KILL ? 1 : q.type == Quest.Type.BREAK ? 2 : q.type == Quest.Type.BRING ? 3 : 4;
            if (tab == 0 || tab == group) list.add(q);
        }
        return list;
    }

    private boolean claimed(Quest q) {
        return ClientData.data.getCompound("claimed").getBoolean(q.id);
    }

    private int have(Quest q) {
        if (q.type != Quest.Type.BRING) return ClientData.data.getCompound("progress").getInt(q.id);
        int n = 0;
        for (ItemStack s : minecraft.player.inventory.items) {
            if (s.getItem().getRegistryName().getPath().equals(q.target)) n += s.getCount();
        }
        return n;
    }

    private ItemStack icon(Quest q) {
        String name;
        if (q.type == Quest.Type.KILL) {
            name = q.target.equals("wither") ? "nether_star" : q.target.equals("ender_dragon") ? "dragon_head" : q.target + "_spawn_egg";
        } else if (q.type == Quest.Type.FISH) name = "fishing_rod";
        else if (q.type == Quest.Type.BREED) name = "wheat";
        else name = q.target;
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("minecraft", name));
        return new ItemStack(item);
    }

    @Override
    public void render(MatrixStack ms, int mouseX, int mouseY, float partial) {
        fillGradient(ms, 0, 0, width, height, 0xD0080A18, 0xF0150A20);
        int w = pw(), left = left();
        Draw.panel(ms, left - 4, 4, w + 8, height - 8, 0xE0101220, 0xFFB08A3C);

        int completed = 0;
        for (Quest q : Quest.ALL) if (claimed(q)) completed++;
        Draw.text(ms, "✦ ЗАДАНИЯ", left + 6, 12, 0xFFE9B0);
        String stats = "Выполнено " + completed + "/" + Quest.ALL.size() + "   Уровень " + minecraft.player.experienceLevel;
        Draw.text(ms, stats, left + w - 6 - font.width(stats), 12, 0x80FF80);
        fill(ms, left + 6, 24, left + w - 6, 27, 0xFF2A2C38);
        fill(ms, left + 6, 24, left + 6 + (w - 12) * completed / Quest.ALL.size(), 27, 0xFFE0B040);

        int tw = (w - 12) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            int x = left + 6 + i * tw;
            boolean over = mouseX >= x && mouseX < x + tw - 3 && mouseY >= 31 && mouseY < 47;
            Draw.panel(ms, x, 31, tw - 3, 16, i == tab ? 0xFF6A5020 : over ? 0xFF2E3044 : 0xFF1A1C2A, i == tab ? 0xFFFFD060 : 0xFF404458);
            Draw.center(ms, TABS[i], x + (tw - 3) / 2F, 35, i == tab ? 0xFFFFFF : 0xB0B0C0);
        }

        List<Quest> list = shown();
        int rows = rows();
        float pulse = (float) (Math.sin(System.currentTimeMillis() / 200.0) * 0.5 + 0.5);
        for (int i = 0; i < rows && i + scroll < list.size(); i++) {
            Quest q = list.get(i + scroll);
            int y = 52 + i * ROW;
            boolean done = claimed(q);
            int n = Math.min(have(q), q.count);
            boolean ready = !done && n >= q.count;
            int border = ready ? (0xFF000000 | (int) (150 + pulse * 100) << 8 | 0x40) : 0xFF353850;
            Draw.panel(ms, left + 4, y, w - 12, ROW - 3, done ? 0xFF121E18 : 0xFF191B29, border);
            Draw.panel(ms, left + 9, y + 5, 21, 21, 0xFF0C0D14, 0xFF50546A);
            itemRenderer.renderAndDecorateItem(icon(q), left + 11, y + 7);

            Draw.text(ms, font.plainSubstrByWidth(q.title, w - 130), left + 36, y + 5, done ? 0x70A080 : 0xFFFFFF);
            int barW = w - 180;
            fill(ms, left + 36, y + 19, left + 36 + barW, y + 24, 0xFF2A2C38);
            int filled = done ? barW : barW * n / q.count;
            fillGradient(ms, left + 36, y + 19, left + 36 + filled, y + 24, ready || done ? 0xFF6CF08A : 0xFF66B8FF,
                    ready || done ? 0xFF2A9A48 : 0xFF2A60C0);
            Draw.text(ms, done ? q.count + "/" + q.count : n + "/" + q.count, left + 42 + barW, y + 17, 0xAAAAB8);
            String reward = "+" + q.reward + " ур.";
            Draw.text(ms, reward, left + w - 14 - font.width(reward), y + 4, 0x90FF60);

            if (done) Draw.text(ms, "✔ готово", left + w - 64, y + 18, 0x55CC77);
            else {
                boolean over = ready && mouseX >= left + w - 68 && mouseX < left + w - 12 && mouseY >= y + 15 && mouseY < y + 29;
                Draw.panel(ms, left + w - 68, y + 15, 56, 14, ready ? (over ? 0xFF46B050 : 0xFF2E7D38) : 0xFF2A2C38,
                        ready ? 0xFF90FFA0 : 0xFF404458);
                Draw.center(ms, q.type == Quest.Type.BRING ? "Сдать" : "Забрать", left + w - 40, y + 18, ready ? 0xFFFFFF : 0x707080);
            }
        }
        if (list.size() > rows) {
            int track = rows * ROW - 3, thumb = Math.max(12, track * rows / list.size());
            int y = 52 + (track - thumb) * scroll / (list.size() - rows);
            fill(ms, left + w - 4, 52, left + w - 1, 52 + track, 0xFF22242F);
            fill(ms, left + w - 4, y, left + w - 1, y + thumb, 0xFFB08A3C);
        }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        int w = pw(), left = left(), tw = (w - 12) / TABS.length;
        if (my >= 31 && my < 47) {
            for (int i = 0; i < TABS.length; i++) {
                if (mx >= left + 6 + i * tw && mx < left + 3 + (i + 1) * tw) {
                    tab = i;
                    scroll = 0;
                    Draw.sound(ModSounds.HOVER.get(), 1.0F);
                    return true;
                }
            }
        }
        if (mx < left + w - 68 || mx >= left + w - 12 || my < 52) return false;
        List<Quest> list = shown();
        int i = (int) (my - 52) / ROW, inRow = (int) (my - 52) % ROW;
        if (i >= rows() || i + scroll >= list.size() || inRow < 15 || inRow >= 29) return false;
        Network.CHANNEL.sendToServer(new Network.Action(Network.CLAIM, list.get(i + scroll).id));
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        int max = Math.max(0, shown().size() - rows());
        scroll = Math.max(0, Math.min(max, scroll - (int) Math.signum(delta)));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (ClientSetup.QUESTS.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

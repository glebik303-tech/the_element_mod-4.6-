package com.example.elements.client;

import com.example.elements.*;
import com.mojang.blaze3d.matrix.MatrixStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.AbstractGui;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = ElementsMod.ID, value = Dist.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END || mc.player == null || mc.isPaused()) return;
        for (int i = 0; i < 6; i++) if (ClientData.cooldowns[i] > 0) ClientData.cooldowns[i]--;
        if (mc.screen != null) return;
        if (ClientSetup.SELECT.consumeClick()) mc.setScreen(new ElementScreen());
        else if (ClientSetup.QUESTS.consumeClick()) mc.setScreen(new QuestScreen());
        while (ClientSetup.BOSS.consumeClick()) Network.CHANNEL.sendToServer(new Network.Action(Network.SUMMON, ""));
        for (int i = 0; i < 6; i++) {
            while (ClientSetup.ABILITIES[i].consumeClick()) {
                Network.CHANNEL.sendToServer(new Network.Action(Network.ABILITY, String.valueOf(i)));
            }
        }
    }

    @SubscribeEvent
    public static void hud(RenderGameOverlayEvent.Post event) {
        if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
        Minecraft mc = Minecraft.getInstance();
        Element e = Element.byName(ClientData.data.getString("element"));
        if (e == null || mc.options.renderDebug) return;
        MatrixStack ms = event.getMatrixStack();
        int rgb = e.color & 0xFFFFFF;
        Draw.panel(ms, 4, 4, 172, 110, 0x90101220, 0xC0000000 | rgb);
        Draw.image(ms, Draw.gui(Draw.id(e)), 8, 7, 22, 0xFFFFFFFF);
        int mastery = e.mastery(ClientData.data);
        Draw.text(ms, e.title, 34, 9, rgb);
        Draw.text(ms, "Мастерство " + mastery + "/10", 34, 20, 0xFFE9B0);
        for (int i = 0; i < 6; i++) {
            int cd = ClientData.cooldowns[i], y = 32 + i * 13;
            float ready = 1F - Math.min(1F, cd / (e.cooldowns[i] * 20F * Element.cooldownScale(mastery)));
            AbstractGui.fill(ms, 8, y, 172, y + 12, 0x60000000);
            AbstractGui.fill(ms, 8, y, 8 + (int) (164 * ready), y + 12, (cd > 0 ? 0x35000000 : 0x60000000) | rgb);
            String key = ClientSetup.ABILITIES[i].getTranslatedKeyMessage().getString();
            Draw.text(ms, key + "  " + e.abilities[i].replace("УЛЬТА: ", "★ "), 11, y + 2, cd > 0 ? 0x909098 : 0xFFFFFF);
            if (cd > 0) Draw.text(ms, String.valueOf(cd / 20 + 1), 156, y + 2, 0xFFCC66);
        }
    }
}

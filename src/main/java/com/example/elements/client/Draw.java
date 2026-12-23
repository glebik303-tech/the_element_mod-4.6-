package com.example.elements.client;

import com.example.elements.Element;
import com.example.elements.ElementsMod;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SimpleSound;
import net.minecraft.client.gui.AbstractGui;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundEvent;

import java.util.Locale;

class Draw {
    static ResourceLocation gui(String name) {
        return new ResourceLocation(ElementsMod.ID, "textures/gui/" + name + ".png");
    }

    static ResourceLocation fx(String name) {
        return new ResourceLocation(ElementsMod.ID, "textures/fx/" + name + ".png");
    }

    static String id(Element e) {
        return e.name().toLowerCase(Locale.ROOT);
    }

    static void image(MatrixStack ms, ResourceLocation tex, int x, int y, int size, int argb) {
        Minecraft.getInstance().getTextureManager().bind(tex);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.color4f((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
        AbstractGui.blit(ms, x, y, 0F, 0F, size, size, size, size);
        RenderSystem.color4f(1F, 1F, 1F, 1F);
    }

    /** Панель со скошенными углами и цветной рамкой. */
    static void panel(MatrixStack ms, int x, int y, int w, int h, int fill, int border) {
        AbstractGui.fill(ms, x + 2, y, x + w - 2, y + 1, border);
        AbstractGui.fill(ms, x + 2, y + h - 1, x + w - 2, y + h, border);
        AbstractGui.fill(ms, x, y + 2, x + 1, y + h - 2, border);
        AbstractGui.fill(ms, x + w - 1, y + 2, x + w, y + h - 2, border);
        AbstractGui.fill(ms, x + 1, y + 1, x + 2, y + 2, border);
        AbstractGui.fill(ms, x + w - 2, y + 1, x + w - 1, y + 2, border);
        AbstractGui.fill(ms, x + 1, y + h - 2, x + 2, y + h - 1, border);
        AbstractGui.fill(ms, x + w - 2, y + h - 2, x + w - 1, y + h - 1, border);
        AbstractGui.fill(ms, x + 2, y + 1, x + w - 2, y + 2, fill);
        AbstractGui.fill(ms, x + 1, y + 2, x + w - 1, y + h - 2, fill);
        AbstractGui.fill(ms, x + 2, y + h - 2, x + w - 2, y + h - 1, fill);
    }

    static void text(MatrixStack ms, String s, float x, float y, int color) {
        Minecraft.getInstance().font.drawShadow(ms, s, x, y, color);
    }

    static void center(MatrixStack ms, String s, float x, float y, int color) {
        text(ms, s, x - Minecraft.getInstance().font.width(s) / 2F, y, color);
    }

    static void sound(SoundEvent s, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSound.forUI(s, pitch));
    }
}

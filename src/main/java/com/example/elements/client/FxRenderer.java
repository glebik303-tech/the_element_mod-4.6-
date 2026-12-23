package com.example.elements.client;

import com.example.elements.*;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.vector.Matrix4f;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.opengl.GL11;

import java.util.Random;

/** Все эффекты рисуются своими текстурами со свечением, без ванильных частиц. */
@Mod.EventBusSubscriber(modid = ElementsMod.ID, value = Dist.CLIENT)
public class FxRenderer {
    private static final int[] MAIN = {0xC98A45, 0x2F8DFF, 0xBFF4FF, 0xFF5A14, 0x8A3CFF};
    private static final int[] LIGHT = {0x9BE060, 0x9FF0FF, 0xFFFFFF, 0xFFD23C, 0xE8D8FF};

    private static BufferBuilder buffer;
    private static Matrix4f matrix;
    private static Vector3d camera;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.phase != TickEvent.Phase.END) return;
        if (mc.level == null) {
            ClientData.effects.clear();
            return;
        }
        if (!mc.isPaused()) ClientData.effects.removeIf(f -> ++f.age >= f.duration);
    }

    @SubscribeEvent
    public static void render(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ClientData.effects.isEmpty()) return;
        camera = mc.gameRenderer.getMainCamera().getPosition();
        MatrixStack ms = event.getMatrixStack();
        ms.pushPose();
        ms.translate(-camera.x, -camera.y, -camera.z);
        matrix = ms.last().pose();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.disableLighting();
        RenderSystem.disableAlphaTest();
        RenderSystem.enableTexture();

        // два прохода: свечение и фигурные частицы
        draw(mc, "glow", -1, event.getPartialTicks());
        for (Element e : Element.values()) draw(mc, Draw.id(e), e.ordinal(), event.getPartialTicks());

        RenderSystem.enableAlphaTest();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        ms.popPose();
    }

    private static void draw(Minecraft mc, String texture, int element, float partial) {
        mc.getTextureManager().bind(Draw.fx(texture));
        Tessellator tessellator = Tessellator.getInstance();
        buffer = tessellator.getBuilder();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR_TEX);
        for (Fx f : ClientData.effects) {
            if (element < 0 || f.element == element) effect(mc, f, f.age + partial, element >= 0, partial);
        }
        tessellator.end();
    }

    private static void effect(Minecraft mc, Fx f, float age, boolean shapes, float partial) {
        float life = Math.min(1F, age / f.duration);
        float fade = Math.min(1F, (1F - life) * 3F);
        int main = MAIN[f.element], light = LIGHT[f.element];
        Vector3d o = new Vector3d(f.x, f.y, f.z);
        if (f.entity >= 0) {
            Entity e = mc.level.getEntity(f.entity);
            if (e == null) return;
            o = new Vector3d(e.xOld + (e.getX() - e.xOld) * partial, e.yOld + (e.getY() - e.yOld) * partial,
                    e.zOld + (e.getZ() - e.zOld) * partial);
        }
        boolean self = f.entity == mc.player.getId() && mc.options.getCameraType().isFirstPerson();
        Random r = new Random(Double.doubleToLongBits(f.x + f.z * 31 + f.kind));
        Vector3d dir = new Vector3d(f.dx, f.dy, f.dz);

        switch (f.kind) {
            case Fx.BURST: {
                float ease = 1F - (1F - life) * (1F - life);
                if (!shapes) sprite(o.add(0, 0.6, 0), f.size * (0.6F + ease), light, fade * (1F - life));
                for (int i = 0; i < 40; i++) {
                    Vector3d v = new Vector3d(r.nextGaussian(), Math.abs(r.nextGaussian()), r.nextGaussian()).normalize();
                    double d = f.size * (0.4 + r.nextFloat()) * ease;
                    Vector3d at = o.add(v.x * d, v.y * d - life * life * 1.5 + 0.3, v.z * d);
                    sprite(at, (shapes ? 0.22F : 0.4F) * (1F - life * 0.6F), i % 3 == 0 ? light : main, fade);
                }
                break;
            }
            case Fx.RING: {
                double radius = f.size * (1 - Math.pow(1 - life, 3));
                if (!shapes) {
                    circle(o.add(0, 0.15, 0), radius, 0.7F, main, fade);
                    circle(o.add(0, 0.18, 0), radius * 0.85, 0.3F, light, fade * 0.8F);
                } else {
                    for (int i = 0; i < 28; i++) {
                        double a = Math.PI * 2 * i / 28 + life;
                        sprite(o.add(Math.cos(a) * radius, 0.3 + r.nextFloat() * 0.6 * life, Math.sin(a) * radius), 0.25F, light, fade);
                    }
                }
                break;
            }
            case Fx.PILLAR: {
                double height = 6 * Math.min(1F, life * 4F);
                if (!shapes) {
                    ribbon(o, o.add(0, height, 0), f.size * (1F - life * 0.5F), main, fade);
                    ribbon(o, o.add(0, height, 0), f.size * 0.35F, light, fade);
                    sprite(o.add(0, 0.2, 0), f.size * 1.8F, main, fade);
                } else {
                    for (int i = 0; i < 10; i++) {
                        double y = (r.nextFloat() * 6 + life * 5) % 6;
                        sprite(o.add(r.nextGaussian() * 0.3, y, r.nextGaussian() * 0.3), 0.2F, light, fade);
                    }
                }
                break;
            }
            case Fx.BEAM: {
                Vector3d side = dir.cross(new Vector3d(0, 1, 0)).normalize();
                Vector3d up = side.cross(dir).normalize();
                Vector3d last = o;
                for (int i = 1; i <= 24; i++) {
                    double t = i / 24.0, a = i * 0.8 - age * 1.5, w = Math.sin(t * Math.PI) * 0.5;
                    Vector3d at = o.add(dir.scale(t * Math.min(1F, life * 4F))).add(side.scale(Math.cos(a) * w)).add(up.scale(Math.sin(a) * w));
                    if (!shapes) {
                        ribbon(last, at, f.size, main, fade);
                        ribbon(last, at, f.size * 0.35F, light, fade);
                    } else if (i % 2 == 0) sprite(at, 0.2F, light, fade);
                    last = at;
                }
                break;
            }
            case Fx.VORTEX: {
                float grow = Math.min(1F, age / 10F);
                int count = (int) (40 + f.size * 20);
                for (int i = 0; i < count; i++) {
                    double h = (i / (double) count + age * 0.012) % 1.0;
                    double radius = f.size * (0.25 + h * 0.75) * grow;
                    double a = i * 2.4 + age * 0.35;
                    Vector3d at = o.add(Math.cos(a) * radius, h * (1.5 + f.size), Math.sin(a) * radius);
                    if (self && at.distanceToSqr(camera) < 2.5) continue;
                    if (!shapes) {
                        Vector3d tail = o.add(Math.cos(a - 0.5) * radius, h * (1.5 + f.size), Math.sin(a - 0.5) * radius);
                        ribbon(tail, at, 0.12F + f.size * 0.03F, main, fade * 0.7F);
                    } else sprite(at, 0.18F + f.size * 0.03F, i % 4 == 0 ? light : main, fade);
                }
                break;
            }
            case Fx.SHIELD: {
                float alpha = self ? fade * 0.45F : fade;
                for (int i = 0; i < 8; i++) {
                    double a = Math.PI * 2 * i / 8 + age * 0.15;
                    double y = 1 + Math.sin(age * 0.1 + i) * 0.6;
                    Vector3d at = o.add(Math.cos(a) * f.size, y, Math.sin(a) * f.size);
                    Vector3d tail = o.add(Math.cos(a - 0.6) * f.size, y, Math.sin(a - 0.6) * f.size);
                    if (!shapes) ribbon(tail, at, 0.15F, main, alpha);
                    else sprite(at, 0.28F, light, alpha);
                }
                if (!shapes) circle(o.add(0, 0.1, 0), f.size, 0.25F, main, alpha);
                break;
            }
            case Fx.METEOR: {
                Vector3d from = o.add(6, 18, 4);
                Vector3d at = from.add(o.subtract(from).scale(life));
                Vector3d back = from.subtract(o).normalize();
                if (!shapes) {
                    ribbon(at, at.add(back.scale(5)), f.size * 0.8F, main, 1F);
                    sprite(at, f.size * 1.8F, main, 1F);
                    sprite(at, f.size, light, 1F);
                    circle(o.add(0, 0.15, 0), 3.5 * (1 - life) + 0.3, 0.2F, main, life);
                } else comet(r, at, back, f.size, main, light, age);
                break;
            }
            case Fx.COMET: {
                Vector3d at = o.add(dir.scale(life));
                Vector3d back = dir.normalize().scale(-1);
                if (!shapes) {
                    ribbon(at, at.add(back.scale(Math.min(3, dir.length() * life))), f.size * 0.6F, main, 1F);
                    sprite(at, f.size * 1.4F, main, 1F);
                    sprite(at, f.size * 0.6F, light, 1F);
                } else comet(r, at, back, f.size, main, light, age);
                break;
            }
            case Fx.TRAIL: {
                for (int i = 0; i < 14; i++) {
                    double phase = (age * 0.08 + i / 14.0) % 1.0;
                    double a = i * 2.4 + age * 0.2;
                    Vector3d at = o.add(Math.cos(a) * f.size * 0.7, phase * 1.6, Math.sin(a) * f.size * 0.7);
                    if (self && at.y > o.y + 0.9) continue;
                    sprite(at, (shapes ? 0.18F : 0.35F) * f.size * (float) (1 - phase * 0.6), shapes ? light : main,
                            fade * (float) (1 - phase));
                }
                break;
            }
            case Fx.WAVE: {
                Vector3d flat = new Vector3d(f.dx, 0, f.dz).normalize();
                double base = Math.atan2(flat.z, flat.x);
                double dist = 1 + f.size * life;
                for (int row = 0; row < 3; row++) {
                    Vector3d last = null;
                    for (int i = 0; i <= 16; i++) {
                        double a = base - 0.9 + 1.8 * i / 16;
                        double d = dist - row * 0.5;
                        Vector3d at = o.add(Math.cos(a) * d, 0.3 + row * 0.6 + Math.sin(i + age) * 0.15, Math.sin(a) * d);
                        if (!shapes && last != null) ribbon(last, at, 0.35F, row == 1 ? light : main, fade);
                        if (shapes) sprite(at, 0.3F, light, fade);
                        last = at;
                    }
                }
                break;
            }
            case Fx.IMPLODE: {
                for (int i = 0; i < 36; i++) {
                    Vector3d v = new Vector3d(r.nextGaussian(), Math.abs(r.nextGaussian()) * 0.6, r.nextGaussian()).normalize();
                    Vector3d at = o.add(v.scale(f.size * (1 - life))).add(0, 0.6, 0);
                    if (!shapes) ribbon(at, at.add(v.scale(0.9)), 0.12F, main, life);
                    else sprite(at, 0.22F, light, 0.4F + life * 0.6F);
                }
                if (!shapes) sprite(o.add(0, 0.6, 0), f.size * 0.6F * life, light, fade);
                break;
            }
            case Fx.BOLT: {
                if (shapes) {
                    sprite(o.add(dir), f.size * 2.5F, light, fade);
                    break;
                }
                // форма молнии меняется каждые 2 тика
                Random jitter = new Random(Double.doubleToLongBits(f.x + f.dx) + (int) age / 2);
                int parts = Math.max(6, (int) dir.length());
                Vector3d last = o;
                for (int i = 1; i <= parts; i++) {
                    Vector3d at = o.add(dir.scale(i / (double) parts));
                    if (i < parts) at = at.add(jitter.nextGaussian() * 0.3, jitter.nextGaussian() * 0.3, jitter.nextGaussian() * 0.3);
                    ribbon(last, at, f.size, main, fade);
                    ribbon(last, at, f.size * 0.3F, 0xFFFFFF, fade);
                    if (jitter.nextInt(4) == 0) {
                        ribbon(at, at.add(jitter.nextGaussian(), jitter.nextGaussian(), jitter.nextGaussian()), f.size * 0.4F, light, fade);
                    }
                    last = at;
                }
                sprite(o.add(dir), f.size * 5F, main, fade);
                break;
            }
            default:
                break;
        }
    }

    private static void comet(Random r, Vector3d at, Vector3d back, float size, int main, int light, float age) {
        for (int i = 0; i < 18; i++) {
            double t = (i / 18.0 + age * 0.1) % 1.0;
            Vector3d p = at.add(back.scale(t * 3)).add(r.nextGaussian() * size * 0.25, r.nextGaussian() * size * 0.25,
                    r.nextGaussian() * size * 0.25);
            sprite(p, size * 0.45F * (float) (1 - t), i % 3 == 0 ? light : main, (float) (1 - t));
        }
    }

    /** Квадрат, всегда повёрнутый к камере. */
    private static void sprite(Vector3d p, float size, int rgb, float alpha) {
        Vector3d look = camera.subtract(p).normalize();
        Vector3d right = look.cross(new Vector3d(0, 1, 0)).normalize().scale(size);
        Vector3d up = right.cross(look);
        vertex(p.subtract(right).subtract(up), 0, 1, rgb, alpha);
        vertex(p.add(right).subtract(up), 1, 1, rgb, alpha);
        vertex(p.add(right).add(up), 1, 0, rgb, alpha);
        vertex(p.subtract(right).add(up), 0, 0, rgb, alpha);
    }

    /** Светящаяся полоса между двумя точками (рисуется в проходе с текстурой glow). */
    private static void ribbon(Vector3d a, Vector3d b, float width, int rgb, float alpha) {
        Vector3d side = b.subtract(a).cross(camera.subtract(a)).normalize().scale(width);
        vertex(a.subtract(side), 0.5F, 0, rgb, alpha);
        vertex(a.add(side), 0.5F, 1, rgb, alpha);
        vertex(b.add(side), 0.5F, 1, rgb, alpha);
        vertex(b.subtract(side), 0.5F, 0, rgb, alpha);
    }

    private static void circle(Vector3d c, double radius, float width, int rgb, float alpha) {
        for (int i = 0; i < 48; i++) {
            double a = Math.PI * 2 * i / 48, b = Math.PI * 2 * (i + 1) / 48;
            double in = Math.max(0, radius - width), out = radius + width;
            vertex(c.add(Math.cos(a) * in, 0, Math.sin(a) * in), 0.5F, 0, rgb, alpha);
            vertex(c.add(Math.cos(a) * out, 0, Math.sin(a) * out), 0.5F, 1, rgb, alpha);
            vertex(c.add(Math.cos(b) * out, 0, Math.sin(b) * out), 0.5F, 1, rgb, alpha);
            vertex(c.add(Math.cos(b) * in, 0, Math.sin(b) * in), 0.5F, 0, rgb, alpha);
        }
    }

    private static void vertex(Vector3d p, float u, float v, int rgb, float alpha) {
        int a = (int) (Math.max(0F, Math.min(1F, alpha)) * 255);
        buffer.vertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .color(rgb >> 16 & 255, rgb >> 8 & 255, rgb & 255, a)
                .uv(u, v).endVertex();
    }

    /** Тряска камеры рядом с мощными ударами. */
    @SubscribeEvent
    public static void shake(EntityViewRenderEvent.CameraSetup event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.isPaused()) return;
        float power = 0;
        for (Fx f : ClientData.effects) {
            boolean heavy = f.kind == Fx.RING && f.size >= 8 || f.kind == Fx.BURST && f.size >= 3.5F;
            if (heavy && f.age < 12 && mc.player.distanceToSqr(f.x, f.y, f.z) < 400) power = Math.max(power, 1F - f.age / 12F);
        }
        if (power > 0) {
            float time = mc.player.tickCount + (float) event.getRenderPartialTicks();
            event.setRoll(event.getRoll() + (float) Math.sin(time * 2.7F) * 2.5F * power);
            event.setPitch(event.getPitch() + (float) Math.sin(time * 3.9F) * 1.2F * power);
        }
    }
}

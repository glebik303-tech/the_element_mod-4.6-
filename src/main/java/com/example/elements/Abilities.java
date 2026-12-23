package com.example.elements;

import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.item.ArmorStandEntity;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.potion.Effect;
import net.minecraft.potion.EffectInstance;
import net.minecraft.potion.Effects;
import net.minecraft.util.DamageSource;
import net.minecraft.util.Direction;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.world.server.ServerWorld;

import net.minecraftforge.fml.network.PacketDistributor;

import java.util.*;
import java.util.function.IntConsumer;

public class Abilities {
    private static final Map<String, Long> COOLDOWNS = new HashMap<>();
    private static final Map<UUID, Long> NO_FALL = new HashMap<>();
    private static final List<Task> TASKS = new ArrayList<>();
    private static final List<TempBlock> BLOCKS = new ArrayList<>();

    private static class Task {
        ServerPlayerEntity player;
        ServerWorld world;
        int age, duration, interval;
        IntConsumer action;
    }

    private static class TempBlock {
        ServerWorld world;
        BlockPos pos;
        Block block;
        long expires;
    }

    private static String key(ServerPlayerEntity p, Element e, int slot) {
        return p.getUUID() + ":" + e.name() + ":" + slot;
    }

    public static int[] remaining(ServerPlayerEntity p) {
        int[] result = new int[6];
        Element e = PlayerData.element(p);
        if (e == null) return result;
        long now = System.currentTimeMillis();
        for (int i = 0; i < 6; i++) {
            long end = COOLDOWNS.getOrDefault(key(p, e, i), 0L);
            result[i] = (int) Math.max(0, (end - now) / 50);
        }
        return result;
    }

    public static void use(ServerPlayerEntity p, int slot) {
        Element e = PlayerData.element(p);
        if (e == null) {
            Network.message(p, "Сначала выбери стихию (зажми H)");
            return;
        }
        int left = remaining(p)[slot];
        if (left > 0) {
            Network.message(p, "Перезарядка: " + (left / 20 + 1) + " с");
            return;
        }
        COOLDOWNS.put(key(p, e, slot), System.currentTimeMillis()
                + (long) (e.cooldowns[slot] * 1000L * Element.cooldownScale(e.mastery(PlayerData.get(p)))));
        sound(p, p.position(), slot == 5 ? ModSounds.ult(e) : ModSounds.cast(e), slot == 5 ? 2.5F : 1.0F);
        if (e == Element.EARTH) earth(p, slot);
        else if (e == Element.WATER) water(p, slot);
        else if (e == Element.AIR) air(p, slot);
        else if (e == Element.FIRE) fire(p, slot);
        else storm(p, slot);
        Network.message(p, e.abilities[slot]);
        Network.sync(p);
    }

    // ---------- ЗЕМЛЯ ----------
    private static void earth(ServerPlayerEntity p, int slot) {
        Element el = Element.EARTH;
        Vector3d pos = p.position();
        if (slot == 0) {
            for (LivingEntity t : around(p, pos, 4)) {
                hit(p, t, 7);
                effect(t, Effects.MOVEMENT_SLOWDOWN, 3, 1);
            }
            spawn(p, el, Fx.RING, pos, 4.5F, 14, -1);
            spawn(p, el, Fx.BURST, pos, 3.0F, 20, -1);
        } else if (slot == 1) {
            wall(p);
        } else if (slot == 2) {
            effect(p, Effects.DAMAGE_RESISTANCE, 10, 2);
            effect(p, Effects.ABSORPTION, 20, 1);
            spawn(p, el, Fx.SHIELD, pos, 1.2F, 200, p.getId());
        } else if (slot == 3) {
            Vector3d look = p.getLookAngle();
            launch(p, look.x * 1.2, 1.0, look.z * 1.2);
            noFall(p, 8);
            spawn(p, el, Fx.BURST, pos, 2.0F, 18, -1);
            spawn(p, el, Fx.TRAIL, pos, 0.8F, 30, p.getId());
        } else if (slot == 4) {
            Vector3d c = aim(p, 20);
            for (LivingEntity t : around(p, c, 5)) {
                effect(t, Effects.MOVEMENT_SLOWDOWN, 8, 4);
                effect(t, Effects.WEAKNESS, 8, 1);
            }
            spawn(p, el, Fx.IMPLODE, c, 5.0F, 30, -1);
            spawn(p, el, Fx.VORTEX, c, 4.0F, 160, -1);
        } else {
            task(p, 120, 20, age -> {
                Vector3d c = p.position();
                for (LivingEntity t : around(p, c, 10)) {
                    hit(p, t, 6);
                    launch(t, 0, 0.6, 0);
                }
                spawn(p, el, Fx.RING, c, 10.0F, 20, -1);
                for (int i = 0; i < 6; i++) {
                    double a = p.getRandom().nextDouble() * Math.PI * 2, r = 2 + p.getRandom().nextDouble() * 7;
                    Vector3d at = c.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                    spawn(p, el, Fx.PILLAR, at, 0.7F, 16, -1);
                    spawn(p, el, Fx.BURST, at, 2.0F, 18, -1);
                }
                sound(p, c, ModSounds.IMPACT.get(), 2.0F);
            });
        }
    }

    // ---------- ВОДА ----------
    private static void water(ServerPlayerEntity p, int slot) {
        Element el = Element.WATER;
        Vector3d pos = p.position();
        Vector3d look = p.getLookAngle();
        if (slot == 0) {
            for (LivingEntity t : cone(p, 9, 0.9)) hit(p, t, 8);
            Vector3d from = p.getEyePosition(1.0F).add(0, -0.4, 0);
            spawn(p, el, Fx.BEAM, from, look.scale(9), 0.35F, 12, -1);
            spawn(p, el, Fx.BURST, from.add(look.scale(9)), Vector3d.ZERO, 1.5F, 16, -1);
        } else if (slot == 1) {
            p.heal(10);
            effect(p, Effects.REGENERATION, 6, 1);
            p.clearFire();
            spawn(p, el, Fx.VORTEX, pos, 1.2F, 50, p.getId());
            spawn(p, el, Fx.PILLAR, pos, 1.0F, 30, -1);
        } else if (slot == 2) {
            for (LivingEntity t : cone(p, 8, 0.5)) {
                hit(p, t, 4);
                push(pos, t, 1.8, 0.5);
                t.clearFire();
            }
            spawn(p, el, Fx.WAVE, pos, look, 8.0F, 18, -1);
        } else if (slot == 3) {
            effect(p, Effects.DOLPHINS_GRACE, 15, 1);
            effect(p, Effects.CONDUIT_POWER, 15, 0);
            if (p.isInWater()) launch(p, look.x * 2, look.y * 2, look.z * 2);
            spawn(p, el, Fx.TRAIL, pos, 0.7F, 300, p.getId());
        } else if (slot == 4) {
            Vector3d c = aim(p, 20);
            for (LivingEntity t : around(p, c, 3)) {
                hit(p, t, 4);
                effect(t, Effects.MOVEMENT_SLOWDOWN, 6, 6);
                effect(t, Effects.DIG_SLOWDOWN, 6, 3);
            }
            spawn(p, el, Fx.IMPLODE, c, 4.0F, 14, -1);
            spawn(p, el, Fx.SHIELD, c, 2.5F, 120, -1);
        } else {
            effect(p, Effects.REGENERATION, 10, 2);
            spawn(p, el, Fx.VORTEX, pos, 3.0F, 60, -1);
            task(p, 60, 5, age -> {
                double r = 2 + age / 5.0;
                for (LivingEntity t : around(p, pos, r)) {
                    hit(p, t, 6);
                    push(pos, t, 1.2, 0.4);
                }
                spawn(p, el, Fx.RING, pos, (float) r, 14, -1);
                if (age % 20 == 0) sound(p, pos, ModSounds.cast(el), 1.5F);
            });
        }
    }

    // ---------- ВОЗДУХ ----------
    private static void air(ServerPlayerEntity p, int slot) {
        Element el = Element.AIR;
        Vector3d pos = p.position();
        Vector3d look = p.getLookAngle();
        if (slot == 0) {
            launch(p, look.x * 2.2, look.y * 1.1 + 0.2, look.z * 2.2);
            noFall(p, 5);
            spawn(p, el, Fx.TRAIL, pos, 0.9F, 20, p.getId());
            spawn(p, el, Fx.RING, pos, 2.5F, 10, -1);
        } else if (slot == 1) {
            for (LivingEntity t : cone(p, 8, 0.4)) {
                hit(p, t, 4);
                push(pos, t, 2.5, 0.6);
            }
            spawn(p, el, Fx.WAVE, pos, look, 9.0F, 12, -1);
        } else if (slot == 2) {
            launch(p, p.getDeltaMovement().x, 1.5, p.getDeltaMovement().z);
            effect(p, Effects.SLOW_FALLING, 8, 0);
            noFall(p, 10);
            spawn(p, el, Fx.PILLAR, pos, 1.2F, 20, -1);
            spawn(p, el, Fx.RING, pos, 3.0F, 14, -1);
        } else if (slot == 3) {
            effect(p, Effects.MOVEMENT_SPEED, 20, 2);
            effect(p, Effects.JUMP, 20, 2);
            spawn(p, el, Fx.TRAIL, pos, 0.5F, 400, p.getId());
        } else if (slot == 4) {
            Vector3d c = aim(p, 24);
            for (LivingEntity t : around(p, c, 7)) {
                hit(p, t, 3);
                Vector3d pull = c.subtract(t.position()).scale(0.25);
                launch(t, pull.x, 0.7, pull.z);
            }
            spawn(p, el, Fx.IMPLODE, c, 7.0F, 20, -1);
            spawn(p, el, Fx.VORTEX, c, 2.5F, 40, -1);
        } else {
            spawn(p, el, Fx.VORTEX, pos, 6.0F, 160, p.getId());
            task(p, 160, 4, age -> {
                Vector3d c = p.position();
                for (LivingEntity t : around(p, c, 8)) {
                    Vector3d d = t.position().subtract(c);
                    launch(t, (-d.z - d.x * 0.3) * 0.15, 0.3, (d.x - d.z * 0.3) * 0.15);
                    if (age % 20 == 0) hit(p, t, 4);
                }
                if (age % 20 == 0) spawn(p, el, Fx.RING, c, 8.0F, 16, -1);
            });
        }
    }

    // ---------- ОГОНЬ ----------
    private static void fire(ServerPlayerEntity p, int slot) {
        Element el = Element.FIRE;
        Vector3d pos = p.position();
        Vector3d look = p.getLookAngle();
        if (slot == 0) {
            fireball(p);
        } else if (slot == 1) {
            for (LivingEntity t : around(p, pos, 5)) {
                hit(p, t, 5);
                t.setSecondsOnFire(6);
            }
            spawn(p, el, Fx.RING, pos, 5.5F, 20, -1);
            for (int i = 0; i < 12; i++) {
                double a = Math.PI * 2 * i / 12;
                spawn(p, el, Fx.PILLAR, pos.add(Math.cos(a) * 5, 0, Math.sin(a) * 5), 0.5F, 20, -1);
            }
        } else if (slot == 2) {
            launch(p, look.x * 1.8, look.y * 0.9 + 0.3, look.z * 1.8);
            noFall(p, 5);
            spawn(p, el, Fx.TRAIL, pos, 1.1F, 20, p.getId());
            task(p, 15, 1, age -> {
                for (LivingEntity t : around(p, p.position(), 2)) {
                    t.setSecondsOnFire(4);
                    hit(p, t, 5);
                }
            });
        } else if (slot == 3) {
            effect(p, Effects.DAMAGE_BOOST, 15, 1);
            effect(p, Effects.MOVEMENT_SPEED, 15, 0);
            spawn(p, el, Fx.SHIELD, pos, 1.0F, 300, p.getId());
            spawn(p, el, Fx.PILLAR, pos, 1.0F, 20, -1);
        } else if (slot == 4) {
            blast(p, aim(p, 30), 4.0F, 14);
        } else {
            Vector3d center = aim(p, 40);
            spawn(p, el, Fx.RING, center, 9.0F, 40, -1);
            task(p, 110, 5, age -> {
                Random r = p.getRandom();
                Vector3d c = center.add(r.nextInt(15) - 7, 0, r.nextInt(15) - 7);
                if (age < 90) spawn(p, el, Fx.METEOR, c, 1.2F, 20, -1);
                // метеор долетает за 20 тиков, урон наносим в момент удара
                if (age < 90) later(p, 20, () -> blast(p, c, 3.5F, 10));
            });
        }
    }

    private static void fireball(ServerPlayerEntity p) {
        Vector3d from = p.getEyePosition(1.0F).add(0, -0.2, 0);
        Vector3d look = p.getLookAngle();
        Vector3d end = aim(p, 32);
        double length = end.subtract(from).length();
        for (LivingEntity t : around(p, p.position(), 32)) {
            Optional<Vector3d> at = t.getBoundingBox().inflate(0.5).clip(from, end);
            if (at.isPresent()) length = Math.min(length, at.get().subtract(from).length());
        }
        Vector3d target = from.add(look.scale(length));
        int ticks = Math.max(1, (int) Math.ceil(length / 1.6));
        spawn(p, Element.FIRE, Fx.COMET, from, target.subtract(from), 0.6F, ticks, -1);
        later(p, ticks, () -> blast(p, target, 2.5F, 9));
    }

    private static void blast(ServerPlayerEntity p, Vector3d c, float radius, float damage) {
        for (LivingEntity t : around(p, c, radius)) {
            hit(p, t, damage);
            t.setSecondsOnFire(5);
            push(c, t, 0.9, 0.5);
        }
        spawn(p, Element.FIRE, Fx.BURST, c, radius, 22, -1);
        spawn(p, Element.FIRE, Fx.RING, c, radius * 1.4F, 14, -1);
        sound(p, c, ModSounds.IMPACT.get(), 2.0F);
    }

    // ---------- МОЛНИЯ ----------
    private static void storm(ServerPlayerEntity p, int slot) {
        Element el = Element.STORM;
        Vector3d pos = p.position();
        Vector3d look = p.getLookAngle();
        Vector3d hand = p.getEyePosition(1.0F).add(0, -0.4, 0);
        if (slot == 0) {
            for (LivingEntity t : cone(p, 16, 0.96)) hit(p, t, 9);
            Vector3d end = aim(p, 16);
            bolt(p, hand, end, 0.25F);
            spawn(p, el, Fx.BURST, end, 1.5F, 14, -1);
        } else if (slot == 1) {
            List<LivingEntity> first = cone(p, 14, 0.85);
            first.sort(Comparator.comparingDouble(t -> t.distanceToSqr(p)));
            LivingEntity next = first.isEmpty() ? null : first.get(0);
            if (next == null) bolt(p, hand, aim(p, 14), 0.2F);
            Vector3d from = hand;
            Set<LivingEntity> done = new HashSet<>();
            for (int i = 0; i < 6 && next != null; i++) {
                LivingEntity current = next;
                Vector3d to = current.getBoundingBox().getCenter();
                bolt(p, from, to, 0.22F);
                hit(p, current, 8);
                done.add(current);
                from = to;
                next = around(p, to, 7).stream().filter(t -> !done.contains(t))
                        .min(Comparator.comparingDouble(t -> t.distanceToSqr(current))).orElse(null);
            }
        } else if (slot == 2) {
            Vector3d dest = aim(p, 16).subtract(look);
            // не телепортируемся внутрь блоков: отступаем назад, пока не освободится место
            for (int i = 0; i < 16 && !p.level.noCollision(p, p.getBoundingBox().move(dest.subtract(pos))); i++) {
                dest = dest.subtract(look);
            }
            if (p.level.noCollision(p, p.getBoundingBox().move(dest.subtract(pos)))) {
                spawn(p, el, Fx.BURST, pos, 1.5F, 14, -1);
                p.teleportTo(dest.x, dest.y, dest.z);
                p.fallDistance = 0;
                noFall(p, 5);
                bolt(p, pos.add(0, 1, 0), dest.add(0, 1, 0), 0.35F);
                spawn(p, el, Fx.RING, dest, 3.0F, 12, -1);
            }
        } else if (slot == 3) {
            effect(p, Effects.DAMAGE_RESISTANCE, 10, 1);
            spawn(p, el, Fx.SHIELD, pos, 1.3F, 200, p.getId());
            task(p, 200, 10, age -> {
                for (LivingEntity t : around(p, p.position(), 4)) {
                    bolt(p, p.position().add(0, 1.2, 0), t.getBoundingBox().getCenter(), 0.12F);
                    hit(p, t, 3);
                }
            });
        } else if (slot == 4) {
            strike(p, aim(p, 30), 4.0F, 14);
        } else {
            spawn(p, el, Fx.VORTEX, pos, 5.0F, 130, p.getId());
            task(p, 120, 6, age -> {
                List<LivingEntity> targets = around(p, p.position(), 16);
                Random r = p.getRandom();
                Vector3d at = targets.isEmpty() ? p.position().add(r.nextInt(17) - 8, 0, r.nextInt(17) - 8)
                        : targets.get(r.nextInt(targets.size())).position();
                strike(p, at, 3.5F, 9);
            });
        }
    }

    private static void bolt(ServerPlayerEntity p, Vector3d from, Vector3d to, float width) {
        spawn(p, Element.STORM, Fx.BOLT, from, to.subtract(from), width, 9, -1);
    }

    private static void strike(ServerPlayerEntity p, Vector3d c, float radius, float damage) {
        bolt(p, c.add(0, 25, 0), c, 0.6F);
        for (LivingEntity t : around(p, c, radius)) hit(p, t, damage);
        spawn(p, Element.STORM, Fx.BURST, c, radius, 18, -1);
        spawn(p, Element.STORM, Fx.RING, c, radius * 1.5F, 12, -1);
        sound(p, c, ModSounds.cast(Element.STORM), 2.0F);
    }

    // ---------- Вспомогательное ----------
    private static List<LivingEntity> around(ServerPlayerEntity p, Vector3d c, double r) {
        return p.level.getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().move(c.subtract(p.position())).inflate(r),
                t -> t != p && t.isAlive() && !(t instanceof ArmorStandEntity) && !p.isAlliedTo(t)
                        && !(t instanceof TameableEntity && ((TameableEntity) t).isOwnedBy(p)));
    }

    private static List<LivingEntity> cone(ServerPlayerEntity p, double range, double minDot) {
        List<LivingEntity> list = around(p, p.position(), range);
        list.removeIf(t -> {
            Vector3d d = t.getBoundingBox().getCenter().subtract(p.getEyePosition(1.0F));
            return d.length() > range || d.normalize().dot(p.getLookAngle()) < minDot || !p.canSee(t);
        });
        return list;
    }

    private static void hit(ServerPlayerEntity p, LivingEntity t, float damage) {
        Element e = PlayerData.element(p);
        if (e == null) return;
        CompoundNBT data = PlayerData.get(p);
        int before = e.mastery(data);
        if (!t.hurt(DamageSource.playerAttack(p), damage * (1F + 0.08F * (before - 1)))) return;
        data.putInt("mastery_" + e.name(), data.getInt("mastery_" + e.name()) + 1);
        if (e.mastery(data) > before) {
            Network.message(p, "Мастерство стихии «" + e.title + "»: уровень " + e.mastery(data) + "!");
            p.playNotifySound(ModSounds.QUEST.get(), SoundCategory.PLAYERS, 1.0F, 1.2F);
            Network.sync(p);
        }
    }

    private static void effect(LivingEntity t, Effect effect, int seconds, int amplifier) {
        t.addEffect(new EffectInstance(effect, seconds * 20, amplifier, false, false, true));
    }

    private static void launch(LivingEntity t, double x, double y, double z) {
        t.setDeltaMovement(x, y, z);
        t.hurtMarked = true; // отправить новую скорость клиенту
    }

    private static void push(Vector3d from, LivingEntity t, double force, double up) {
        Vector3d d = t.position().subtract(from).normalize().scale(force);
        launch(t, d.x, up, d.z);
    }

    private static Vector3d aim(ServerPlayerEntity p, double distance) {
        return p.pick(distance, 1.0F, false).getLocation();
    }

    public static void spawn(ServerPlayerEntity p, Element e, int kind, Vector3d at, float size, int duration, int entity) {
        spawn(p, e, kind, at, Vector3d.ZERO, size, duration, entity);
    }

    private static void spawn(ServerPlayerEntity p, Element e, int kind, Vector3d at, Vector3d dir, float size, int duration, int entity) {
        Fx f = new Fx();
        f.kind = kind;
        f.element = e.ordinal();
        f.x = at.x;
        f.y = at.y;
        f.z = at.z;
        f.dx = dir.x;
        f.dy = dir.y;
        f.dz = dir.z;
        f.size = size;
        f.duration = duration;
        f.entity = entity;
        Network.CHANNEL.send(PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> p), f);
    }

    private static void sound(ServerPlayerEntity p, Vector3d at, SoundEvent s, float volume) {
        float pitch = 0.9F + p.getRandom().nextFloat() * 0.2F;
        p.level.playSound(null, at.x, at.y, at.z, s, SoundCategory.PLAYERS, volume, pitch);
    }

    private static void later(ServerPlayerEntity p, int ticks, Runnable action) {
        task(p, ticks + 1, 1, age -> {
            if (age == ticks) action.run();
        });
    }

    private static void wall(ServerPlayerEntity p) {
        if (!p.mayBuild()) return;
        Direction forward = p.getDirection();
        Direction side = forward.getClockWise();
        BlockPos base = p.blockPosition().relative(forward, 3);
        for (int x = -2; x <= 2; x++) {
            for (int y = 0; y < 3; y++) {
                BlockPos pos = base.relative(side, x).above(y);
                if (!p.level.getBlockState(pos).isAir()) continue;
                p.level.setBlockAndUpdate(pos, Blocks.COARSE_DIRT.defaultBlockState());
                TempBlock b = new TempBlock();
                b.world = p.getLevel();
                b.pos = pos;
                b.block = Blocks.COARSE_DIRT;
                b.expires = System.currentTimeMillis() + 10000;
                BLOCKS.add(b);
                if (y == 0) spawn(p, Element.EARTH, Fx.BURST, new Vector3d(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), 1.2F, 16, -1);
            }
        }
    }

    public static boolean isTemp(Object world, BlockPos pos) {
        for (TempBlock b : BLOCKS) if (b.world == world && b.pos.equals(pos)) return true;
        return false;
    }

    private static void task(ServerPlayerEntity p, int duration, int interval, IntConsumer action) {
        Task t = new Task();
        t.player = p;
        t.world = p.getLevel();
        t.duration = duration;
        t.interval = interval;
        t.action = action;
        TASKS.add(t);
    }

    public static void stopTasks(ServerPlayerEntity p) {
        TASKS.removeIf(t -> t.player.getUUID().equals(p.getUUID()));
    }

    private static void noFall(ServerPlayerEntity p, int seconds) {
        NO_FALL.put(p.getUUID(), System.currentTimeMillis() + seconds * 1000L);
    }

    public static boolean hasNoFall(ServerPlayerEntity p) {
        return NO_FALL.getOrDefault(p.getUUID(), 0L) > System.currentTimeMillis();
    }

    public static void tick() {
        List<Task> current = new ArrayList<>(TASKS);
        for (Task t : current) {
            if (!TASKS.contains(t)) continue;
            if (!t.player.isAlive() || t.player.level != t.world || t.age >= t.duration) {
                TASKS.remove(t);
                continue;
            }
            if (t.age % t.interval == 0) t.action.accept(t.age);
            t.age++;
        }
        long now = System.currentTimeMillis();
        for (Iterator<TempBlock> it = BLOCKS.iterator(); it.hasNext(); ) {
            TempBlock b = it.next();
            if (b.expires <= now) {
                restore(b);
                it.remove();
            }
        }
    }

    private static void restore(TempBlock b) {
        if (b.world.getBlockState(b.pos).getBlock() == b.block) b.world.removeBlock(b.pos, false);
    }

    public static void shutdown() {
        BLOCKS.forEach(Abilities::restore);
        BLOCKS.clear();
        TASKS.clear();
        COOLDOWNS.clear();
        NO_FALL.clear();
    }
}

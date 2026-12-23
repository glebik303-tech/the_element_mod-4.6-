package com.example.elements;

import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.MobEntity;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.inventory.EquipmentSlotType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.nbt.CompoundNBT;
import net.minecraft.util.DamageSource;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.vector.Vector3d;
import net.minecraft.util.text.StringTextComponent;
import net.minecraft.world.BossInfo;
import net.minecraft.world.Difficulty;
import net.minecraft.world.server.ServerBossInfo;
import net.minecraft.world.server.ServerWorld;

import java.util.*;

/** Стражи стихий: вызываются клавишей K. */
public class Bosses {
    public static final String TAG = "elements_boss";
    private static final Map<UUID, Fight> FIGHTS = new HashMap<>();
    private static final Map<UUID, Long> NEXT = new HashMap<>();
    private static final String[] NAMES = {"Страж Земли", "Страж Воды", "Страж Воздуха", "Страж Огня", "Страж Молний"};
    private static final BossInfo.Color[] COLORS = {BossInfo.Color.GREEN, BossInfo.Color.BLUE,
            BossInfo.Color.WHITE, BossInfo.Color.RED, BossInfo.Color.PURPLE};

    private static class Fight {
        ServerPlayerEntity player;
        MobEntity mob;
        Element element;
        ServerBossInfo bar;
        Vector3d mark;
        int age;
        boolean enraged;
    }

    private static EntityType<? extends MobEntity> type(Element e) {
        switch (e) {
            case EARTH: return EntityType.HUSK;
            case WATER: return EntityType.ZOMBIE;
            case AIR: return EntityType.VINDICATOR;
            case FIRE: return EntityType.WITHER_SKELETON;
            default: return EntityType.STRAY;
        }
    }

    public static void summon(ServerPlayerEntity p) {
        Element e = PlayerData.element(p);
        if (e == null) {
            Network.message(p, "Сначала выбери стихию (зажми H)");
            return;
        }
        if (FIGHTS.containsKey(p.getUUID())) {
            Network.message(p, "Ты уже сражаешься со Стражем!");
            return;
        }
        if (e.mastery(PlayerData.get(p)) < 2) {
            Network.message(p, "Нужно мастерство 2 (25 попаданий способностями)");
            return;
        }
        long wait = NEXT.getOrDefault(p.getUUID(), 0L) - System.currentTimeMillis();
        if (wait > 0) {
            Network.message(p, "Страж вернётся через " + (wait / 1000 + 1) + " с");
            return;
        }
        ServerWorld world = p.getLevel();
        if (world.getDifficulty() == Difficulty.PEACEFUL) {
            Network.message(p, "На мирной сложности Стражи спят");
            return;
        }
        MobEntity mob = type(e).create(world);
        if (mob == null) return;

        Vector3d look = p.getLookAngle();
        Vector3d flat = new Vector3d(look.x, 0, look.z).normalize().scale(6);
        mob.moveTo(p.getX() + flat.x, p.getY(), p.getZ() + flat.z, p.yRot + 180, 0);
        if (!world.noCollision(mob)) mob.moveTo(p.getX(), p.getY(), p.getZ(), p.yRot, 0);

        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(250);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.8);
        mob.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(48);
        mob.setHealth(250);
        equip(mob, EquipmentSlotType.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        equip(mob, EquipmentSlotType.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        equip(mob, EquipmentSlotType.MAINHAND, new ItemStack(Items.IRON_AXE));
        mob.setCustomName(new StringTextComponent(NAMES[e.ordinal()]));
        mob.setCustomNameVisible(true);
        mob.setPersistenceRequired();
        mob.getPersistentData().putBoolean(TAG, true);
        mob.setTarget(p);

        Fight f = new Fight();
        f.player = p;
        f.mob = mob;
        f.element = e;
        f.bar = new ServerBossInfo(new StringTextComponent(NAMES[e.ordinal()]), COLORS[e.ordinal()], BossInfo.Overlay.PROGRESS);
        f.bar.addPlayer(p);
        FIGHTS.put(p.getUUID(), f); // до addFreshEntity, иначе событие входа отменит моба
        if (!world.addFreshEntity(mob)) {
            end(p.getUUID());
            return;
        }
        Abilities.spawn(p, e, Fx.PILLAR, mob.position(), 2.0F, 40, -1);
        Abilities.spawn(p, e, Fx.VORTEX, mob.position(), 2.5F, 60, -1);
        world.playSound(null, mob.getX(), mob.getY(), mob.getZ(), ModSounds.ult(e), SoundCategory.HOSTILE, 2.0F, 0.7F);
    }

    private static void equip(MobEntity mob, EquipmentSlotType slot, ItemStack stack) {
        mob.setItemSlot(slot, stack);
        mob.setDropChance(slot, 0);
    }

    public static boolean isActive(Entity entity) {
        for (Fight f : FIGHTS.values()) if (f.mob == entity) return true;
        return false;
    }

    public static void tick() {
        for (UUID id : new ArrayList<>(FIGHTS.keySet())) {
            Fight f = FIGHTS.get(id);
            ServerPlayerEntity p = f.player;
            MobEntity mob = f.mob;
            if (mob.isDeadOrDying()) {
                win(f);
                end(id);
                continue;
            }
            if (mob.removed || !p.isAlive() || p.level != mob.level || p.distanceToSqr(mob) > 64 * 64) {
                Network.message(p, "Страж исчез");
                end(id);
                continue;
            }
            f.age++;
            f.bar.setPercent(mob.getHealth() / mob.getMaxHealth());
            mob.setTarget(p);
            if (!f.enraged && mob.getHealth() < mob.getMaxHealth() / 2) {
                f.enraged = true;
                mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.34);
                Abilities.spawn(p, f.element, Fx.RING, mob.position(), 9.0F, 24, -1);
                Network.message(p, NAMES[f.element.ordinal()] + " в ярости!");
            }
            int period = f.enraged ? 50 : 80;
            if (f.age % period == 0) {
                // метка: у игрока есть 1,25 секунды, чтобы отбежать
                f.mark = p.position();
                Abilities.spawn(p, f.element, Fx.IMPLODE, f.mark, 4.0F, 25, -1);
            } else if (f.mark != null && f.age % period == 25) {
                strike(f);
            }
        }
    }

    private static void strike(Fight f) {
        ServerPlayerEntity p = f.player;
        Abilities.spawn(p, f.element, Fx.PILLAR, f.mark, 2.0F, 16, -1);
        Abilities.spawn(p, f.element, Fx.BURST, f.mark, 4.0F, 20, -1);
        p.level.playSound(null, f.mark.x, f.mark.y, f.mark.z, ModSounds.IMPACT.get(), SoundCategory.HOSTILE, 2.0F, 1.0F);
        if (p.position().distanceToSqr(f.mark) < 16 && p.hurt(DamageSource.mobAttack(f.mob), f.enraged ? 10 : 7)) {
            if (f.element == Element.FIRE) p.setSecondsOnFire(4);
            p.setDeltaMovement(0, 0.8, 0);
            p.hurtMarked = true;
        }
        f.mark = null;
    }

    private static void win(Fight f) {
        ServerPlayerEntity p = f.player;
        CompoundNBT data = PlayerData.get(p);
        String key = "mastery_" + f.element.name();
        data.putInt(key, data.getInt(key) + 25);
        p.giveExperienceLevels(8);
        NEXT.put(p.getUUID(), System.currentTimeMillis() + 600_000L);
        p.playNotifySound(ModSounds.QUEST.get(), SoundCategory.PLAYERS, 1.0F, 0.8F);
        Network.message(p, "Победа! +8 уровней и +1 мастерство");
        Network.sync(p);
    }

    public static void end(UUID id) {
        Fight f = FIGHTS.remove(id);
        if (f == null) return;
        f.bar.removeAllPlayers();
        if (!f.mob.isDeadOrDying()) f.mob.remove();
    }

    public static void shutdown() {
        for (UUID id : new ArrayList<>(FIGHTS.keySet())) end(id);
        NEXT.clear();
    }
}

package com.example.elements;

import net.minecraft.nbt.CompoundNBT;

/** Копия данных на клиенте (без клиентских классов, безопасно для сервера). */
public class ClientData {
    public static CompoundNBT data = new CompoundNBT();
    public static int[] cooldowns = new int[6];
    public static final java.util.List<Fx> effects = new java.util.ArrayList<>();
}

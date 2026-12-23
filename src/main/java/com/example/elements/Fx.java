package com.example.elements;

import net.minecraft.network.PacketBuffer;

/** Один визуальный эффект. Сервер описывает, клиент рисует. */
public class Fx {
    public static final int BURST = 0, RING = 1, PILLAR = 2, BEAM = 3, VORTEX = 4,
            SHIELD = 5, METEOR = 6, TRAIL = 7, WAVE = 8, IMPLODE = 9, COMET = 10, BOLT = 11;

    public int kind, element, duration, entity = -1;
    public double x, y, z, dx, dy, dz;
    public float size;
    public int age; // только на клиенте

    public void encode(PacketBuffer b) {
        b.writeByte(kind);
        b.writeByte(element);
        b.writeInt(duration);
        b.writeInt(entity);
        b.writeDouble(x);
        b.writeDouble(y);
        b.writeDouble(z);
        b.writeDouble(dx);
        b.writeDouble(dy);
        b.writeDouble(dz);
        b.writeFloat(size);
    }

    public static Fx decode(PacketBuffer b) {
        Fx f = new Fx();
        f.kind = b.readByte();
        f.element = b.readByte();
        f.duration = b.readInt();
        f.entity = b.readInt();
        f.x = b.readDouble();
        f.y = b.readDouble();
        f.z = b.readDouble();
        f.dx = b.readDouble();
        f.dy = b.readDouble();
        f.dz = b.readDouble();
        f.size = b.readFloat();
        return f;
    }
}

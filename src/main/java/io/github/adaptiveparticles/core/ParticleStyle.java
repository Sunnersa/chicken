package io.github.adaptiveparticles.core;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * The small part of a player's settings other clients need to render that player's swarm identically.
 * Only this travels over the network (a few dozen bytes); counts, sizes and speeds stay local so each
 * client keeps control of its own performance.
 *
 * <p>{@link #decode} treats its input as untrusted: strings are length- and charset-checked, enums and
 * bit masks range-checked, and anything malformed raises {@link IllegalArgumentException}.
 */
public final class ParticleStyle {
    public static final int VERSION = 1;
    private static final int MAX_STRING = 64;
    private static final String ID_PATTERN = "[a-z0-9_.:/-]*";

    /** Formation id or "auto". */
    public String formation = "auto";
    public ColorMode colorMode = ColorMode.TEXTURE;
    public int primaryColor = 0xFFFFAA33;
    public int secondaryColor = 0xFF33AAFF;
    public int effects = Effect.ALL;
    /** Registry id of the block the cube is disguised as (e.g. "minecraft:oak_log"), or empty. */
    public String disguiseBlock = "";

    public static ParticleStyle from(ParticleConfig c, String disguiseBlock) {
        ParticleStyle s = new ParticleStyle();
        s.formation = c.formation;
        s.colorMode = c.colorMode;
        s.primaryColor = c.primaryColor;
        s.secondaryColor = c.secondaryColor;
        s.effects = c.effects;
        s.disguiseBlock = disguiseBlock == null ? "" : disguiseBlock;
        return s;
    }

    /** Copies the shared fields onto a (remote player's) config. */
    public void applyTo(ParticleConfig c) {
        c.formation = formation;
        c.colorMode = colorMode;
        c.primaryColor = primaryColor;
        c.secondaryColor = secondaryColor;
        c.effects = effects;
    }

    public byte[] encode() {
        check(formation);
        check(disguiseBlock);
        try {
            ByteArrayOutputStream bos = new ByteArrayOutputStream(48);
            DataOutputStream out = new DataOutputStream(bos);
            out.writeByte(VERSION);
            out.writeUTF(formation);
            out.writeByte(colorMode.ordinal());
            out.writeInt(primaryColor);
            out.writeInt(secondaryColor);
            out.writeByte(effects);
            out.writeUTF(disguiseBlock);
            return bos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException(e); // cannot happen with an in-memory stream
        }
    }

    public static ParticleStyle decode(byte[] data) {
        if (data == null || data.length > 256) throw new IllegalArgumentException("bad payload size");
        try {
            DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
            if (in.readUnsignedByte() != VERSION) throw new IllegalArgumentException("unsupported version");
            ParticleStyle s = new ParticleStyle();
            s.formation = in.readUTF();
            int cm = in.readUnsignedByte();
            if (cm >= ColorMode.values().length) throw new IllegalArgumentException("bad color mode");
            s.colorMode = ColorMode.values()[cm];
            s.primaryColor = in.readInt();
            s.secondaryColor = in.readInt();
            int fx = in.readUnsignedByte();
            if ((fx & ~Effect.ALL) != 0) throw new IllegalArgumentException("bad effects mask");
            s.effects = fx;
            s.disguiseBlock = in.readUTF();
            if (in.available() != 0) throw new IllegalArgumentException("trailing bytes");
            check(s.formation);
            check(s.disguiseBlock);
            if (s.formation.isEmpty()) throw new IllegalArgumentException("empty formation");
            return s;
        } catch (IOException e) {
            throw new IllegalArgumentException("truncated payload", e);
        }
    }

    private static void check(String v) {
        if (v == null || v.length() > MAX_STRING || !v.matches(ID_PATTERN)) {
            throw new IllegalArgumentException("invalid id string");
        }
    }
}

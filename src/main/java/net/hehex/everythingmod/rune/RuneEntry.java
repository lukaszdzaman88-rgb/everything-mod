package net.hehex.everythingmod.rune;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Jedna runa w gnieździe broni: id, poziom (0-10) i zebrane XP do następnego poziomu. */
public record RuneEntry(String id, int level, float xp) {

    public static final Codec<RuneEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(RuneEntry::id),
            Codec.INT.fieldOf("level").forGetter(RuneEntry::level),
            Codec.FLOAT.fieldOf("xp").forGetter(RuneEntry::xp)
    ).apply(instance, RuneEntry::new));
}

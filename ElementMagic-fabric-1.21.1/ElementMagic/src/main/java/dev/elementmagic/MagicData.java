package dev.elementmagic;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public record MagicData(Element element, Rarity rarity, float mana) {
    public static final Codec<MagicData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("element").forGetter(m -> m.element().id),
            Codec.INT.fieldOf("rarity").forGetter(m -> m.rarity().ordinal()),
            Codec.FLOAT.fieldOf("mana").forGetter(MagicData::mana)
    ).apply(i, (e, r, m) -> new MagicData(Element.byName(e), Rarity.byIndex(r), m)));

    public MagicData withMana(float m) {
        return new MagicData(element, rarity, m);
    }
}

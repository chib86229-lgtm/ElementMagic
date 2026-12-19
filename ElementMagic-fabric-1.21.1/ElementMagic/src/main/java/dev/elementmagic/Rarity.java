package dev.elementmagic;

import net.minecraft.util.Formatting;
import net.minecraft.util.math.random.Random;

public enum Rarity {
    //            tên          tỉ lệ  sát thương  mana tối đa  hồi mana/giây
    COMMON("Phổ thông", 60, 1.0f, 100, 2, Formatting.WHITE),
    RARE("Hiếm", 40, 1.3f, 150, 3, Formatting.AQUA),
    EPIC("Sử thi", 10, 1.7f, 220, 4, Formatting.LIGHT_PURPLE),
    LEGENDARY("Huyền thoại", 2, 2.5f, 350, 6, Formatting.GOLD),
    SUPREME("Vô địch", 0.1, 4.0f, 600, 10, Formatting.RED);

    public final String viName;
    public final double weight;
    public final float mult;
    public final int maxMana;
    public final int regen;
    public final Formatting color;

    Rarity(String viName, double weight, float mult, int maxMana, int regen, Formatting color) {
        this.viName = viName;
        this.weight = weight;
        this.mult = mult;
        this.maxMana = maxMana;
        this.regen = regen;
        this.color = color;
    }

    /** Random theo trọng số (60 / 40 / 10 / 2 / 0,1 được chuẩn hóa). */
    public static Rarity roll(Random r) {
        double total = 0;
        for (Rarity x : values()) total += x.weight;
        double v = r.nextDouble() * total;
        for (Rarity x : values()) {
            v -= x.weight;
            if (v < 0) return x;
        }
        return COMMON;
    }

    public static Rarity byIndex(int i) {
        Rarity[] v = values();
        return v[Math.max(0, Math.min(v.length - 1, i))];
    }
}

package dev.elementmagic;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.particle.BlockStateParticleEffect;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;

public final class Skills {
    // Hồi chiêu (tick) cho chiêu 1..5
    private static final int[] FIRE_CD = {10, 40, 100, 800, 1200};
    private static final int[] ICE_CD = {10, 40, 160, 800, 1000};
    private static final Map<UUID, long[]> COOLDOWN = new HashMap<>();

    private static void msg(ServerPlayerEntity p, String s) {
        p.sendMessage(Text.literal(s).formatted(Formatting.RED), true);
    }

    public static void cast(ServerPlayerEntity p, int slot) {
        if (slot < 0 || slot > 4 || !p.isAlive()) return;
        MagicDataHolder h = new MagicDataHolder(p);
        if (h.d.element() != Element.FIRE && h.d.element() != Element.ICE) {
            msg(p, "Bạn không có ma pháp!");
            return;
        }
        long now = p.getServer().getTicks();
        long[] cd = COOLDOWN.computeIfAbsent(p.getUuid(), k -> new long[5]);
        if (now < cd[slot]) {
            msg(p, "Đang hồi chiêu: " + ((cd[slot] - now + 19) / 20) + "s");
            return;
        }
        boolean fire = h.d.element() == Element.FIRE;
        boolean ok = fire ? fire(p, h.d, slot) : ice(p, h.d, slot);
        if (ok) cd[slot] = now + (fire ? FIRE_CD[slot] : ICE_CD[slot]);
    }

    private static final class MagicDataHolder {
        final MagicData d;
        MagicDataHolder(ServerPlayerEntity p) { d = Magic.get(p); }
    }

    // =====================================================================
    //  LỬA
    // =====================================================================
    private static boolean fire(ServerPlayerEntity p, MagicData d, int slot) {
        ServerWorld w = p.getServerWorld();
        int lvl = Magic.level(p, d);
        float pw = Magic.power(p, d);
        Vec3d look = p.getRotationVector();

        switch (slot) {
            case 0 -> { // Quả cầu lửa (giữ Shift để cường hóa: to hơn, tốn mana gấp đôi+)
                boolean boost = p.isSneaking();
                double size = Math.min(0.6 + lvl * 0.08, 2.5) * (boost ? 1.6 : 1.0);
                float cost = (15 + lvl * 2) * (boost ? 2.2f : 1f);
                float dmg = 8f * pw * (boost ? 1.8f : 1f);
                if (!Magic.spend(p, cost)) return false;
                launch(w, p, p.getEyePos().add(look.multiply(1.2)), look, 1.4, size, dmg,
                        Element.FIRE, ParticleTypes.FLAME, size * 2.5, 60);
                return true;
            }
            case 1 -> { // Lốc xoáy lửa
                int dur = Math.min(100 + lvl * 6, 240);
                double r = Math.min(2.5 + lvl * 0.25, 9);
                if (!Magic.spend(p, Math.min(30 + lvl * 3, 80))) return false;
                final float dmg = 2.5f * pw;
                Scheduler.add(new Scheduler.Task() {
                    int t = 0;
                    public boolean tick() {
                        if (p.isRemoved() || !p.isAlive()) return true;
                        Vec3d c = p.getPos();
                        if (t % 5 == 0) {
                            p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 10, 2, false, false, false));
                            p.addStatusEffect(new StatusEffectInstance(StatusEffects.SPEED, 10, 1, false, false, false));
                        }
                        for (int arm = 0; arm < 2; arm++) {
                            for (int k = 0; k < 20; k++) {
                                double h = k * 0.35;
                                double ang = t * 0.4 + k * 0.6 + arm * Math.PI;
                                double rad = r * (0.25 + 0.75 * h / 7.0);
                                w.spawnParticles(ParticleTypes.FLAME, c.x + Math.cos(ang) * rad, c.y + h,
                                        c.z + Math.sin(ang) * rad, 1, 0, 0, 0, 0);
                            }
                        }
                        if (t % 4 == 0) {
                            Box b = new Box(c.x - r, c.y - 1, c.z - r, c.x + r, c.y + 8, c.z + r);
                            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, b, x -> x.isAlive() && x != p)) {
                                Magic.hurt(w, p, e, dmg, Element.FIRE);
                                e.setOnFireFor(5);
                                Vec3d to = c.subtract(e.getPos()).multiply(0.15, 0, 0.15);
                                Magic.push(e, new Vec3d(to.x, 0.35, to.z));
                            }
                        }
                        return ++t >= dur;
                    }
                });
                return true;
            }
            case 2 -> { // Bom lửa: bay lên rồi nổ, càng ít máu càng đau
                if (!Magic.spend(p, 35)) return false;
                Magic.push(p, new Vec3d(0, 2.0, 0));
                Scheduler.add(new Scheduler.Task() {
                    int t = 0;
                    public boolean tick() {
                        if (p.isRemoved() || !p.isAlive()) return true;
                        p.fallDistance = 0;
                        if (t % 2 == 0) {
                            w.spawnParticles(ParticleTypes.FLAME, p.getX(), p.getY(), p.getZ(), 15, 0.5, 0.5, 0.5, 0.05);
                            w.spawnParticles(ParticleTypes.SMOKE, p.getX(), p.getY(), p.getZ(), 5, 0.4, 0.4, 0.4, 0.02);
                        }
                        if (++t < 35) return false;

                        float max = p.getMaxHealth();
                        float hp = Math.max(1f, p.getHealth());
                        float ratio = max / hp;
                        float dmg = Math.min(5000f, 12.5f * ratio * ratio); // 20/1 máu => 5000
                        double R = 10;
                        Vec3d c = p.getPos();
                        Box b = new Box(c.x - R, c.y - R, c.z - R, c.x + R, c.y + R, c.z + R);
                        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, b,
                                x -> x.isAlive() && x != p && x.squaredDistanceTo(c) <= R * R)) {
                            float fall = (float) (1.0 - 0.5 * e.getPos().distanceTo(c) / R);
                            Magic.hurt(w, p, e, dmg * fall, Element.FIRE);
                            e.setOnFireFor(6);
                        }
                        explosionFx(w, c, 3, 10);
                        p.setHealth(Math.max(1f, hp - max * 0.25f)); // hy sinh một phần máu, không tự chết
                        p.fallDistance = 0;
                        p.addStatusEffect(new StatusEffectInstance(StatusEffects.SLOW_FALLING, 200, 0, false, false, false));
                        return true;
                    }
                });
                return true;
            }
            case 3 -> { // Vùng lửa
                if (!Magic.spend(p, 50)) return false;
                if (!Domains.create(p, Element.FIRE, pw)) {
                    // hoàn mana nếu tạo thất bại
                    MagicData cur = Magic.get(p);
                    p.setAttached(Magic.DATA, cur.withMana(cur.mana() + 50));
                    return false;
                }
                return true;
            }
            default -> { // Mặt trời rơi
                if (p.getHealth() >= p.getMaxHealth() / 2f) {
                    msg(p, "Chỉ dùng được khi máu dưới một nửa!");
                    return false;
                }
                if (Domains.of(p.getUuid()) == null) {
                    msg(p, "Cần đang mở vùng (chiêu 4)!");
                    return false;
                }
                if (!Magic.spend(p, 90)) return false;
                final Vec3d g = p.getPos();
                final float dmg = 300f * pw;
                p.addStatusEffect(new StatusEffectInstance(StatusEffects.RESISTANCE, 220, 4, false, false, false));
                Scheduler.add(new Scheduler.Task() {
                    int t = 0;
                    public boolean tick() {
                        double f = t / 80.0;
                        double y = g.y + 45 * (1 - f * f);
                        w.spawnParticles(ParticleTypes.FLAME, g.x, y, g.z, 150, 3, 3, 3, 0.03);
                        w.spawnParticles(ParticleTypes.LAVA, g.x, y, g.z, 10, 3, 3, 3, 0);
                        if (++t < 80) return false;
                        double R = 18;
                        Box b = new Box(g.x - R, g.y - R, g.z - R, g.x + R, g.y + R, g.z + R);
                        for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, b,
                                x -> x.isAlive() && x != p && x.squaredDistanceTo(g) <= R * R)) {
                            float fall = (float) (1.0 - 0.5 * e.getPos().distanceTo(g) / R);
                            Magic.hurt(w, p, e, dmg * fall, Element.FIRE);
                            e.setOnFireFor(10);
                        }
                        explosionFx(w, g, 8, 18);
                        return true;
                    }
                });
                return true;
            }
        }
    }

    // =====================================================================
    //  BĂNG
    // =====================================================================
    private static boolean ice(ServerPlayerEntity p, MagicData d, int slot) {
        ServerWorld w = p.getServerWorld();
        int lvl = Magic.level(p, d);
        float pw = Magic.power(p, d);
        Vec3d look = p.getRotationVector();

        switch (slot) {
            case 0 -> { // Mảnh băng lớn
                double size = Math.min(0.5 + lvl * 0.1, 2.5);
                if (!Magic.spend(p, Math.min(20 + lvl * 3, 70))) return false;
                float dmg = 8f * pw * (1f + (float) size * 0.3f);
                launch(w, p, p.getEyePos().add(look.multiply(1.2)), look, 1.5, size, dmg,
                        Element.ICE, new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.ICE.getDefaultState()),
                        size * 2.0, 60);
                return true;
            }
            case 1 -> { // Bắn liên tục mảnh nhỏ
                if (!Magic.spend(p, Math.min(25 + lvl * 2, 70))) return false;
                final float dmg = (2f + 0.3f * lvl) * pw;
                Scheduler.add(new Scheduler.Task() {
                    int t = 0;
                    final Random rnd = new Random();
                    public boolean tick() {
                        if (p.isRemoved() || !p.isAlive()) return true;
                        if (t % 3 == 0) {
                            Vec3d dir = p.getRotationVector().add(
                                    (rnd.nextDouble() - 0.5) * 0.12, (rnd.nextDouble() - 0.5) * 0.12, (rnd.nextDouble() - 0.5) * 0.12).normalize();
                            launch(w, p, p.getEyePos().add(dir), dir, 1.7, 0.3, dmg,
                                    Element.ICE, ParticleTypes.SNOWFLAKE, 1.0, 40);
                        }
                        return ++t >= 60;
                    }
                });
                return true;
            }
            case 2 -> { // Hơi lạnh quanh người
                if (!Magic.spend(p, 30)) return false;
                final double r = Math.min(6 + lvl * 0.2, 12);
                final float dmg = 1.5f * pw;
                Scheduler.add(new Scheduler.Task() {
                    int t = 0;
                    public boolean tick() {
                        if (p.isRemoved() || !p.isAlive()) return true;
                        Vec3d c = p.getPos();
                        if (t % 2 == 0) w.spawnParticles(ParticleTypes.SNOWFLAKE, c.x, c.y + 1, c.z, 40, r * 0.5, 1.2, r * 0.5, 0.02);
                        if (t % 10 == 0) {
                            Box b = new Box(c.x - r, c.y - 2, c.z - r, c.x + r, c.y + 3, c.z + r);
                            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, b,
                                    x -> x.isAlive() && x != p && x.squaredDistanceTo(c) <= r * r)) {
                                Magic.hurt(w, p, e, dmg, Element.ICE);
                                Magic.chill(e, 60, 2);
                            }
                        }
                        return ++t >= 160;
                    }
                });
                return true;
            }
            case 3 -> { // Vùng tuyết rơi
                if (!Magic.spend(p, 50)) return false;
                if (!Domains.create(p, Element.ICE, pw)) {
                    MagicData cur = Magic.get(p);
                    p.setAttached(Magic.DATA, cur.withMana(cur.mana() + 50));
                    return false;
                }
                return true;
            }
            default -> { // Băng chồi lên: đóng băng + hất lên trời (chỉ trong vùng của mình)
                Domains.Domain dom = Domains.of(p.getUuid());
                if (dom == null || dom.element != Element.ICE) {
                    msg(p, "Cần đang mở vùng băng (chiêu 4)!");
                    return false;
                }
                HitResult hit = p.raycast(45, 1f, false);
                final Vec3d tp = hit.getPos();
                if (tp.squaredDistanceTo(dom.center) > dom.radius * dom.radius) {
                    msg(p, "Chỉ dùng được ở chỗ nằm trong vùng của bạn!");
                    return false;
                }
                if (!Magic.spend(p, 90)) return false;
                final float dmg = 20f * pw;
                final List<BlockPos> placed = new ArrayList<>();
                Scheduler.add(new Scheduler.Task() {
                    int t = 0;
                    public boolean tick() {
                        if (t == 0) {
                            Box b = new Box(tp, tp).expand(5, 4, 5);
                            for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, b, x -> x.isAlive() && x != p)) {
                                double dx = e.getX() - tp.x, dz = e.getZ() - tp.z;
                                if (dx * dx + dz * dz > 25) continue;
                                Magic.hurt(w, p, e, dmg, Element.ICE);
                                Magic.chill(e, 100, 4);
                                e.setFrozenTicks(300);
                                Magic.push(e, new Vec3d(0, 1.6, 0));
                            }
                            w.spawnParticles(ParticleTypes.SNOWFLAKE, tp.x, tp.y + 1, tp.z, 200, 3, 2, 3, 0.2);
                            w.playSound(null, tp.x, tp.y, tp.z, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.PLAYERS, 3f, 0.6f);
                        } else if (t == 3) {
                            placePillars(w, tp, placed);
                        } else if (t >= 110) {
                            for (BlockPos bp : placed) {
                                if (w.getBlockState(bp).isOf(Blocks.PACKED_ICE)) w.setBlockState(bp, Blocks.AIR.getDefaultState());
                            }
                            return true;
                        }
                        t++;
                        return false;
                    }
                });
                return true;
            }
        }
    }

    private static void placePillars(ServerWorld w, Vec3d tp, List<BlockPos> placed) {
        int cx = (int) Math.floor(tp.x), cy = (int) Math.floor(tp.y), cz = (int) Math.floor(tp.z);
        Random rnd = new Random();
        BlockState ice = Blocks.PACKED_ICE.getDefaultState();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dz = -5; dz <= 5; dz++) {
                double d2 = dx * dx + dz * dz;
                if (d2 > 25) continue;
                if (d2 > 9 && rnd.nextDouble() < 0.5) continue;
                int height = 1 + (int) ((5 - Math.sqrt(d2)) * 0.7) + rnd.nextInt(2);
                BlockPos ground = null;
                for (int y = cy + 4; y >= cy - 5; y--) {
                    BlockPos bp = new BlockPos(cx + dx, y, cz + dz);
                    if (w.getBlockState(bp).isAir() && !w.getBlockState(bp.down()).isAir()) {
                        ground = bp;
                        break;
                    }
                }
                if (ground == null) continue;
                for (int h = 0; h < height; h++) {
                    BlockPos b = ground.up(h);
                    if (w.getBlockState(b).isAir()) {
                        w.setBlockState(b, ice);
                        placed.add(b);
                    }
                }
            }
        }
    }

    // =====================================================================
    //  Đạn phép tự viết (không dùng entity) + hiệu ứng nổ
    // =====================================================================
    private static void launch(ServerWorld w, ServerPlayerEntity owner, Vec3d start, Vec3d dir, double speed,
                               double size, float dmg, Element el, ParticleEffect trail, double aoe, int maxTicks) {
        final Vec3d dirN = dir.normalize();
        Scheduler.add(new Scheduler.Task() {
            Vec3d pos = start;
            int t = 0;

            public boolean tick() {
                for (int i = 0; i < 2; i++) {
                    pos = pos.add(dirN.multiply(speed * 0.5));
                    if (hits()) {
                        impact();
                        return true;
                    }
                }
                int n = (int) (3 + size * 6);
                w.spawnParticles(trail, pos.x, pos.y, pos.z, n, size * 0.3, size * 0.3, size * 0.3, 0.01);
                return ++t >= maxTicks;
            }

            boolean hits() {
                BlockPos bp = BlockPos.ofFloored(pos);
                BlockState st = w.getBlockState(bp);
                if (!st.getCollisionShape(w, bp).isEmpty()) return true;
                Box b = new Box(pos, pos).expand(size);
                return !w.getEntitiesByClass(LivingEntity.class, b, e -> e != owner && e.isAlive()).isEmpty();
            }

            void impact() {
                Box b = new Box(pos, pos).expand(aoe);
                for (LivingEntity e : w.getEntitiesByClass(LivingEntity.class, b,
                        x -> x != owner && x.isAlive() && x.squaredDistanceTo(pos) <= aoe * aoe)) {
                    Magic.hurt(w, owner, e, dmg, el);
                    if (el == Element.FIRE) e.setOnFireFor(5);
                    else Magic.chill(e, 100, 2);
                }
                if (el == Element.FIRE) {
                    explosionFx(w, pos, (int) (2 + size * 2), aoe);
                } else {
                    w.spawnParticles(new BlockStateParticleEffect(ParticleTypes.BLOCK, Blocks.ICE.getDefaultState()),
                            pos.x, pos.y, pos.z, (int) (20 + size * 30), aoe * 0.4, aoe * 0.4, aoe * 0.4, 0.1);
                    w.spawnParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y, pos.z, 40, aoe * 0.5, aoe * 0.5, aoe * 0.5, 0.1);
                    w.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BLOCK_GLASS_BREAK, SoundCategory.PLAYERS, 1.5f, 1.0f);
                }
            }
        });
    }

    private static void explosionFx(ServerWorld w, Vec3d c, int emitters, double spread) {
        w.spawnParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, emitters, spread * 0.3, spread * 0.1, spread * 0.3, 0);
        w.spawnParticles(ParticleTypes.FLAME, c.x, c.y, c.z, 200, spread * 0.4, spread * 0.2, spread * 0.4, 0.2);
        w.playSound(null, c.x, c.y, c.z, SoundEvents.ENTITY_GENERIC_EXPLODE, SoundCategory.PLAYERS, 3f, 0.8f);
    }
}

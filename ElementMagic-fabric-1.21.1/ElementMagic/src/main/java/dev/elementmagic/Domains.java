package dev.elementmagic;

import net.minecraft.entity.LivingEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.*;

/**
 * Vùng (domain) của người chơi.
 * - Hai vùng chồng nhau: vùng bấm trước chiếm nửa TRÊN, vùng bấm sau chiếm nửa DƯỚI
 *   (mặt phân cách là độ cao tâm vùng bấm trước). Hiệu ứng mỗi tầng vẫn hoạt động.
 * - Bấm cùng 1 tick: vùng chồng bị chia nửa (gần tâm nào thuộc vùng đó) trong 5 giây,
 *   sau đó ai thấp máu hơn sẽ mất vùng, vùng kia chiếm.
 */
public final class Domains {
    /** Bán kính vùng (block). Đổi số này nếu muốn vùng to hơn. */
    public static final double RADIUS = 20.0;
    public static final int DURATION = 600;       // 30 giây
    public static final int CONTEST_TICKS = 100;  // 5 giây

    public static final class Domain {
        public final UUID owner;
        public final Element element;
        public final ServerWorld world;
        public final Vec3d center;
        public final double radius;
        public final float power;
        public final long created;
        int ticksLeft = DURATION;
        UUID contestWith;
        long contestEnd;

        Domain(UUID owner, Element element, ServerWorld world, Vec3d center, double radius, float power) {
            this.owner = owner;
            this.element = element;
            this.world = world;
            this.center = center;
            this.radius = radius;
            this.power = power;
            this.created = world.getTime();
        }
    }

    private static final List<Domain> ALL = new ArrayList<>();

    public static void clear() {
        ALL.clear();
    }

    public static Domain of(UUID owner) {
        for (Domain d : ALL) if (d.owner.equals(owner)) return d;
        return null;
    }

    public static boolean create(ServerPlayerEntity p, Element el, float power) {
        if (of(p.getUuid()) != null) {
            p.sendMessage(Text.literal("Bạn đang có vùng rồi!").formatted(Formatting.RED), true);
            return false;
        }
        ServerWorld w = p.getServerWorld();
        Domain d = new Domain(p.getUuid(), el, w, p.getPos(), RADIUS, power);
        for (Domain o : ALL) {
            if (o.world != w) continue;
            if (o.center.distanceTo(d.center) < o.radius + d.radius) {
                if (o.created == d.created) {
                    o.contestWith = d.owner;
                    d.contestWith = o.owner;
                    o.contestEnd = d.contestEnd = w.getTime() + CONTEST_TICKS;
                    MinecraftServer s = w.getServer();
                    s.getPlayerManager().broadcast(Text.literal("Hai vùng va chạm cùng lúc! Sau 5 giây, người thấp máu hơn sẽ mất vùng.")
                            .formatted(Formatting.GOLD), false);
                } else {
                    p.sendMessage(Text.literal("Vùng của bạn chồng lên vùng khác: bên bấm trước ở trên, bên bấm sau ở dưới.")
                            .formatted(Formatting.YELLOW));
                }
            }
        }
        ALL.add(d);
        return true;
    }

    /** Vùng đang chi phối tại một vị trí (xử lý chồng vùng). */
    public static Domain governing(ServerWorld w, Vec3d pos) {
        List<Domain> c = new ArrayList<>();
        for (Domain d : ALL) {
            if (d.world == w && d.center.squaredDistanceTo(pos) <= d.radius * d.radius) c.add(d);
        }
        if (c.isEmpty()) return null;
        c.sort(Comparator.comparingLong(d -> d.created));
        Domain win = c.get(0);
        for (int i = 1; i < c.size(); i++) {
            Domain o = c.get(i);
            boolean contested = o.owner.equals(win.contestWith) || win.owner.equals(o.contestWith);
            if (contested) {
                win = win.center.squaredDistanceTo(pos) <= o.center.squaredDistanceTo(pos) ? win : o;
            } else {
                win = pos.y >= win.center.y ? win : o;
            }
        }
        return win;
    }

    public static void tick(MinecraftServer server) {
        if (ALL.isEmpty()) return;

        // 1) Phân xử vùng cùng lúc
        for (Domain d : new ArrayList<>(ALL)) {
            if (d.contestWith == null || d.world.getTime() < d.contestEnd) continue;
            Domain o = of(d.contestWith);
            UUID otherId = d.contestWith;
            d.contestWith = null;
            if (o == null) continue;
            o.contestWith = null;
            ServerPlayerEntity a = server.getPlayerManager().getPlayer(d.owner);
            ServerPlayerEntity b = server.getPlayerManager().getPlayer(otherId);
            float ha = a == null ? 0 : a.getHealth();
            float hb = b == null ? 0 : b.getHealth();
            if (ha < hb) d.ticksLeft = 0;
            else if (hb < ha) o.ticksLeft = 0;
            server.getPlayerManager().broadcast(Text.literal("Phân xử vùng: người thấp máu hơn đã mất vùng!")
                    .formatted(Formatting.GOLD), false);
        }

        // 2) Cập nhật từng vùng
        Iterator<Domain> it = ALL.iterator();
        while (it.hasNext()) {
            Domain d = it.next();
            ServerPlayerEntity owner = server.getPlayerManager().getPlayer(d.owner);
            if (owner == null || !owner.isAlive() || --d.ticksLeft <= 0) {
                it.remove();
                if (owner != null) owner.sendMessage(Text.literal("Vùng của bạn đã tan biến.").formatted(Formatting.GRAY), true);
                continue;
            }
            long t = d.world.getTime();
            if (t % 4 == 0) particles(d);
            if (t % 10 == 0) effects(d, owner);
        }
    }

    private static void particles(Domain d) {
        boolean fire = d.element == Element.FIRE;
        // viền vùng
        for (int i = 0; i < 48; i++) {
            double a = i * Math.PI * 2 / 48;
            d.world.spawnParticles(fire ? ParticleTypes.FLAME : ParticleTypes.END_ROD,
                    d.center.x + Math.cos(a) * d.radius, d.center.y + 0.2, d.center.z + Math.sin(a) * d.radius,
                    1, 0, 0.3, 0, 0.0);
        }
        // hiệu ứng quanh người chơi trong vùng
        for (ServerPlayerEntity pl : d.world.getPlayers()) {
            if (pl.squaredDistanceTo(d.center) > d.radius * d.radius) continue;
            if (fire) {
                d.world.spawnParticles(ParticleTypes.FLAME, pl.getX(), pl.getY() + 0.3, pl.getZ(), 25, 8, 1.5, 8, 0.02);
                d.world.spawnParticles(ParticleTypes.LAVA, pl.getX(), pl.getY() + 1, pl.getZ(), 3, 6, 1, 6, 0.0);
            } else {
                d.world.spawnParticles(ParticleTypes.SNOWFLAKE, pl.getX(), pl.getY() + 4, pl.getZ(), 40, 9, 4, 9, 0.02);
            }
        }
    }

    private static void effects(Domain d, ServerPlayerEntity owner) {
        double r = d.radius;
        Box box = new Box(d.center.x - r, d.center.y - r, d.center.z - r, d.center.x + r, d.center.y + r, d.center.z + r);
        List<LivingEntity> list = d.world.getEntitiesByClass(LivingEntity.class, box,
                e -> e.isAlive() && !e.getUuid().equals(d.owner) && e.squaredDistanceTo(d.center) <= r * r);
        for (LivingEntity e : list) {
            if (governing(d.world, e.getPos()) != d) continue;
            if (d.element == Element.FIRE) {
                Magic.hurt(d.world, owner, e, 2.0f * d.power, Element.FIRE);
                e.setOnFireFor(4);
            } else {
                Magic.hurt(d.world, owner, e, 1.2f * d.power, Element.ICE);
                Magic.chill(e, 40, 1);
                if (e instanceof ServerPlayerEntity sp) {
                    Magic.hurt(d.world, owner, e, 1.0f, Element.ICE); // hít thở đau rát
                    sp.sendMessage(Text.literal("Hơi lạnh khiến bạn hít thở đau rát!").formatted(Formatting.AQUA), true);
                }
            }
        }
    }
}

package dev.elementmagic;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

/** Lệnh test: /magic info | reroll | set <none|fire|ice> <1-5>  (bản test: ai cũng dùng được). */
public final class Commands {
    public static void register(CommandDispatcher<ServerCommandSource> dispatcher, CommandRegistryAccess access,
                                CommandManager.RegistrationEnvironment env) {
        dispatcher.register(CommandManager.literal("magic")
                .then(CommandManager.literal("info").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    MagicData d = Magic.get(p);
                    String s = d.element() == Element.NONE ? "Vô ma pháp"
                            : d.element().viName + " | " + d.rarity().viName + " | Cấp " + Magic.level(p, d)
                            + " | Mana " + (int) d.mana() + "/" + d.rarity().maxMana;
                    ctx.getSource().sendFeedback(() -> Text.literal(s).formatted(Formatting.YELLOW), false);
                    return 1;
                }))
                .then(CommandManager.literal("reroll").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                    Magic.set(p, Magic.roll(p.getRandom()));
                    Magic.onJoin(p);
                    return 1;
                }))
                .then(CommandManager.literal("set")
                        .then(CommandManager.argument("element", StringArgumentType.word())
                                .then(CommandManager.argument("rarity", IntegerArgumentType.integer(1, 5))
                                        .executes(ctx -> {
                                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                                            Element e = Element.byName(StringArgumentType.getString(ctx, "element"));
                                            Rarity r = Rarity.byIndex(IntegerArgumentType.getInteger(ctx, "rarity") - 1);
                                            Magic.set(p, new MagicData(e, r, r.maxMana));
                                            Magic.onJoin(p);
                                            return 1;
                                        })))));
    }
}

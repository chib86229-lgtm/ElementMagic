package dev.elementmagic;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public class ElementMagic implements ModInitializer {
    public static final String MOD_ID = "elementmagic";

    @Override
    public void onInitialize() {
        Magic.init();

        PayloadTypeRegistry.playC2S().register(CastPayload.ID, CastPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CastPayload.ID,
                (payload, ctx) -> Skills.cast(ctx.player(), payload.slot()));

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> Magic.onJoin(handler.player));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldP, newP, alive) -> Magic.passives(newP));

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Scheduler.tick();
            Domains.tick(server);
            Magic.tickPlayers(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            Scheduler.clear();
            Domains.clear();
        });

        CommandRegistrationCallback.EVENT.register(Commands::register);
    }
}

package pl.fsfaketp;

import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;

public class FsFakeTpClient implements ClientModInitializer {

    private static PlayerEntity target = null;

    public static boolean isActive() {
        return target != null;
    }

    @Override
    public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(
                ClientCommandManager.literal("fs-tp")
                    .executes(ctx -> {
                        MinecraftClient mc = MinecraftClient.getInstance();
                        if (!isActive()) {
                            ctx.getSource().sendFeedback(Text.literal("§cNie jestes w fake-spectatorze. Uzyj /fs-tp <nick>"));
                        } else {
                            stop(mc, true);
                        }
                        return 1;
                    })
                    .then(ClientCommandManager.argument("nick", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            MinecraftClient mc = MinecraftClient.getInstance();
                            if (mc.world != null) {
                                String typed = builder.getRemaining().toLowerCase();
                                for (PlayerEntity p : mc.world.getPlayers()) {
                                    String n = p.getName().getString();
                                    if (p != mc.player && n.toLowerCase().startsWith(typed)) {
                                        builder.suggest(n);
                                    }
                                }
                            }
                            return builder.buildFuture();
                        })
                        .executes(ctx -> {
                            MinecraftClient mc = MinecraftClient.getInstance();
                            String nick = StringArgumentType.getString(ctx, "nick");
                            if (mc.world == null || mc.player == null) return 0;

                            if (nick.equalsIgnoreCase("off")) {
                                stop(mc, true);
                                return 1;
                            }

                            PlayerEntity found = null;
                            for (PlayerEntity p : mc.world.getPlayers()) {
                                if (p != mc.player && p.getName().getString().equalsIgnoreCase(nick)) {
                                    found = p;
                                    break;
                                }
                            }
                            if (found == null) {
                                ctx.getSource().sendFeedback(Text.literal(
                                    "§cNie znaleziono gracza §e" + nick
                                    + "§c w zasiegu (musi byc zaladowany u ciebie)."));
                                return 0;
                            }

                            target = found;
                            mc.setCameraEntity(found);
                            ctx.getSource().sendFeedback(Text.literal(
                                "§aFake-spectator: §e" + found.getName().getString()
                                + " §7(Shift = wyjscie, /fs-tp = wyjscie)"));
                            return 1;
                        })
                    )
            )
        );

        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (!isActive()) return;

            if (mc.player == null || mc.world == null || target.isRemoved()
                    || mc.world.getEntityById(target.getId()) != target) {
                stop(mc, true);
                return;
            }

            if (mc.options.sneakKey.isPressed()) {
                stop(mc, true);
                return;
            }

            while (mc.options.attackKey.wasPressed()) { }
            while (mc.options.useKey.wasPressed()) { }
            while (mc.options.pickItemKey.wasPressed()) { }
            mc.options.attackKey.setPressed(false);
            mc.options.useKey.setPressed(false);

            if (mc.getCameraEntity() != target) {
                mc.setCameraEntity(target);
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> target = null);
    }

    private static void stop(MinecraftClient mc, boolean message) {
        target = null;
        if (mc.player != null) {
            mc.setCameraEntity(mc.player);
            if (message) {
                mc.player.sendMessage(Text.literal("§7Wyszedles z fake-spectatora."), false);
            }
        }
    }
}

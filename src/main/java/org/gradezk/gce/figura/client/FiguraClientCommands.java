package org.gradezk.gce.figura.client;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Utils.ColorUtils;
import org.gradezk.gce.figura.parsers.FiguraAvatar;
import org.gradezk.gce.gcemod;

import java.nio.file.Files;
import java.nio.file.Path;

/** Client commands for loading, layering and clearing Figura models. */
@EventBusSubscriber(modid = gcemod.MODID, value = Dist.CLIENT)
public final class FiguraClientCommands {

    private FiguraClientCommands() {
    }

    @SubscribeEvent
    public static void onRegisterClientCommands(RegisterClientCommandsEvent event) {        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("gcefigura")
                .then(Commands.literal("load")
                        .then(Commands.argument("path", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    AbstractClientPlayer player = Minecraft.getInstance().player;
                                    if (player == null) {
                                        ctx.getSource().sendFailure(Component.literal("No local player"));
                                        return 0;
                                    }
                                    String path = StringArgumentType.getString(ctx, "path");
                                    FiguraAvatar avatar = FiguraAvatarRegistry.loadFor(player, path);
                                    if (avatar == null) {
                                        ctx.getSource().sendFailure(Component.literal(
                                                "Could not load Figura model from '" + path + "'"));
                                        return 0;
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "Loaded base model '" + avatar.getName() + "' ("
                                                    + avatar.getPhysics().getBones().size() + " bones, "
                                                    + avatar.getAnimations().size() + " animations)"), false);
                                    return 1;
                                })))
                .then(Commands.literal("add")
                        .then(Commands.argument("path", StringArgumentType.greedyString())
                                .executes(ctx -> {
                                    AbstractClientPlayer player = Minecraft.getInstance().player;
                                    if (player == null) {
                                        ctx.getSource().sendFailure(Component.literal("No local player"));
                                        return 0;
                                    }
                                    String path = StringArgumentType.getString(ctx, "path");
                                    int count = FiguraAvatarRegistry.addOverlayFor(player, path);
                                    if (count <= 0) {
                                        ctx.getSource().sendFailure(Component.literal(
                                                "Could not add overlay from '" + path + "'"));
                                        return 0;
                                    }
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "Overlay stack now has " + count + " model(s)"), false);
                                    return 1;
                                })))
                .then(Commands.literal("clearoverlays")
                        .executes(ctx -> {
                            AbstractClientPlayer player = Minecraft.getInstance().player;
                            if (player == null) {
                                ctx.getSource().sendFailure(Component.literal("No local player"));
                                return 0;
                            }
                            FiguraAvatarRegistry.getModel(player).clearOverlays();
                            ctx.getSource().sendSuccess(() -> Component.literal("Cleared overlay models"), false);
                            return 1;
                        }))
                .then(Commands.literal("clear")
                        .executes(ctx -> {
                            AbstractClientPlayer player = Minecraft.getInstance().player;
                            if (player != null) {
                                FiguraAvatarRegistry.clear(player);
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "Cleared base model and overlays (editor hair layers are still active)"), false);
                            return 1;
                        }))
                .then(Commands.literal("reload")
                        .executes(ctx -> {
                            FiguraAvatarRegistry.reloadAll();
                            ctx.getSource().sendSuccess(() -> Component.literal("Reloaded Figura models"), false);
                            return 1;
                        }))
                .then(Commands.literal("hair")
                        .executes(ctx -> {
                            AbstractClientPlayer player = Minecraft.getInstance().player;
                            if (player == null) {
                                ctx.getSource().sendFailure(Component.literal("No local player"));
                                return 0;
                            }
                            IEditor editor = player.getData(ClothesDataComponents.PLAYER_EDITOR.get());
                            Path folder = FiguraAvatarRegistry.getBaseDir().resolve("hair")
                                    .resolve(Integer.toString(editor.getHair()));
                            String message = "hair=" + editor.getHair()
                                    + " color=" + ColorUtils.hex(editor.getHairColor())
                                    + " model folder=" + folder;
                            ctx.getSource().sendSuccess(() -> Component.literal(message), false);
                            return 1;
                        }))
                .then(Commands.literal("hairmodel")
                        .then(Commands.argument("id", IntegerArgumentType.integer(1))
                                .then(Commands.argument("path", StringArgumentType.greedyString())
                                        .executes(ctx -> {
                                            int id = IntegerArgumentType.getInteger(ctx, "id");
                                            String path = StringArgumentType.getString(ctx, "path");
                                            if (!Files.exists(FiguraAvatarRegistry.resolve(path))) {
                                                ctx.getSource().sendFailure(Component.literal(
                                                        "Path does not exist: " + path));
                                                return 0;
                                            }
                                            FiguraAvatarRegistry.setHairModel(id, path);
                                            ctx.getSource().sendSuccess(() -> Component.literal(
                                                    "Hair id " + id + " will render " + path), false);
                                            return 1;
                                        }))))
                .then(Commands.literal("hairclear")
                        .then(Commands.argument("id", IntegerArgumentType.integer(1))
                                .executes(ctx -> {
                                    int id = IntegerArgumentType.getInteger(ctx, "id");
                                    FiguraAvatarRegistry.clearHairModel(id);
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "Cleared hair models for id " + id), false);
                                    return 1;
                                })))
                .then(Commands.literal("stress")
                        .then(Commands.literal("stop")
                                .executes(ctx -> {
                                    FiguraTailStressTest.stop();
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "Stopped the tail stress test"), false);
                                    return 1;
                                }))
                        .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 600))
                                .executes(ctx -> startStress(ctx,
                                        IntegerArgumentType.getInteger(ctx, "seconds"), 300))
                                .then(Commands.argument("count", IntegerArgumentType.integer(1, 1000))
                                        .executes(ctx -> startStress(ctx,
                                                IntegerArgumentType.getInteger(ctx, "seconds"),
                                                IntegerArgumentType.getInteger(ctx, "count"))))))
                .then(Commands.literal("defaults")
                        .executes(ctx -> {
                            String state = FiguraBuiltinModels.isEnabled() ? "on" : "off";
                            ctx.getSource().sendSuccess(() -> Component.literal(
                                    "Bundled default models: " + state
                                            + " (" + FiguraBuiltinModels.modelCount() + " model(s))"), false);
                            return 1;
                        })
                        .then(Commands.literal("on")
                                .executes(ctx -> {
                                    FiguraBuiltinModels.setEnabled(true);
                                    FiguraAvatarRegistry.invalidateDefaults();
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "Enabled bundled default models"), false);
                                    return 1;
                                }))
                        .then(Commands.literal("off")
                                .executes(ctx -> {
                                    FiguraBuiltinModels.setEnabled(false);
                                    FiguraAvatarRegistry.invalidateDefaults();
                                    ctx.getSource().sendSuccess(() -> Component.literal(
                                            "Disabled bundled default models"), false);
                                    return 1;
                                })))
                .then(boobCommand())
                .then(Commands.literal("debug")
                        .executes(ctx -> {
                            AbstractClientPlayer player = Minecraft.getInstance().player;
                            if (player == null) {
                                ctx.getSource().sendFailure(Component.literal("No local player"));
                                return 0;
                            }
                            String message = FiguraAvatarRegistry.getModel(player).debugInfo(player);
                            ctx.getSource().sendSuccess(() -> Component.literal(message), false);
                            return 1;
                        }))
                .then(Commands.literal("list")
                        .executes(ctx -> {
                            Path base = FiguraAvatarRegistry.getBaseDir();
                            if (!Files.isDirectory(base)) {
                                ctx.getSource().sendSuccess(() -> Component.literal(
                                        "No avatar folder yet: " + base), false);
                                return 1;
                            }
                            StringBuilder builder = new StringBuilder("Figura folders:");
                            try (var stream = Files.list(base)) {
                                stream.filter(Files::isDirectory).forEach(p ->
                                        builder.append(' ').append(p.getFileName()));
                            } catch (Exception ignored) {
                            }
                            String message = builder.toString();
                            ctx.getSource().sendSuccess(() -> Component.literal(message), false);
                            return 1;
                        })));
    }

    // ------------------------------------------------------------------
    //  /gcefigura boobs
    // ------------------------------------------------------------------

    private static LiteralArgumentBuilder<CommandSourceStack> boobCommand() {
        return Commands.literal("boobs")
                .executes(FiguraClientCommands::boobInfo)
                .then(Commands.literal("size")
                        .then(Commands.argument("level", DoubleArgumentType.doubleArg(0.0, 1.0))
                                .executes(ctx -> {
                                    AbstractClientPlayer player = localPlayer(ctx);
                                    if (player == null) {
                                        return 0;
                                    }
                                    BoobSizing.setSize(player.getUUID(),
                                            (float) DoubleArgumentType.getDouble(ctx, "level"));
                                    return boobResult(ctx);
                                })))
                .then(Commands.literal("rotation")
                        .then(Commands.argument("strength",
                                        DoubleArgumentType.doubleArg(BoobSizing.MIN_ROTATION,
                                                BoobSizing.MAX_ROTATION))
                                .executes(ctx -> {
                                    AbstractClientPlayer player = localPlayer(ctx);
                                    if (player == null) {
                                        return 0;
                                    }
                                    BoobSizing.setRotation(player.getUUID(),
                                            (float) DoubleArgumentType.getDouble(ctx, "strength"));
                                    return boobResult(ctx);
                                })))
                .then(Commands.literal("next").executes(ctx -> boobStep(ctx, 1)))
                .then(Commands.literal("prev").executes(ctx -> boobStep(ctx, -1)))
                .then(Commands.literal("clip")
                        .then(Commands.literal("on").executes(ctx -> setClip(ctx, true)))
                        .then(Commands.literal("off").executes(ctx -> setClip(ctx, false)))
                        .then(Commands.argument("maxZ", DoubleArgumentType.doubleArg(-16.0, 16.0))
                                .executes(ctx -> {
                                    AbstractClientPlayer player = localPlayer(ctx);
                                    if (player == null) {
                                        return 0;
                                    }
                                    BoobSizing.setClip(player.getUUID(), true,
                                            (float) DoubleArgumentType.getDouble(ctx, "maxZ"));
                                    return boobResult(ctx);
                                })))
                .then(Commands.literal("reset").executes(ctx -> {
                    AbstractClientPlayer player = localPlayer(ctx);
                    if (player == null) {
                        return 0;
                    }
                    BoobSizing.reset(player.getUUID());
                    return boobResult(ctx);
                }))
                .then(Commands.literal("save").executes(ctx -> {
                    BoobSizing.saveNow();
                    ctx.getSource().sendSuccess(() -> Component.literal(
                            "Saved chest sizing to config/gce/figura/boobs.json"), false);
                    return 1;
                }));
    }

    private static int boobStep(CommandContext<CommandSourceStack> ctx, int direction) {
        AbstractClientPlayer player = localPlayer(ctx);
        if (player == null) {
            return 0;
        }
        BoobSizing.step(player.getUUID(), direction);
        return boobResult(ctx);
    }

    private static int setClip(CommandContext<CommandSourceStack> ctx, boolean enabled) {
        AbstractClientPlayer player = localPlayer(ctx);
        if (player == null) {
            return 0;
        }
        BoobSizing.setClip(player.getUUID(), enabled, BoobSizing.get(player.getUUID()).clipMaxZ);
        return boobResult(ctx);
    }

    private static int boobInfo(CommandContext<CommandSourceStack> ctx) {
        AbstractClientPlayer player = localPlayer(ctx);
        if (player == null) {
            return 0;
        }
        String message = BoobSizing.describe(player.getUUID());
        ctx.getSource().sendSuccess(() -> Component.literal(message), false);
        return 1;
    }

    private static int boobResult(CommandContext<CommandSourceStack> ctx) {
        BoobSizing.saveNow();
        return boobInfo(ctx);
    }

    private static AbstractClientPlayer localPlayer(CommandContext<CommandSourceStack> ctx) {
        AbstractClientPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("No local player"));
        }
        return player;
    }

    private static int startStress(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx,
                                   int seconds, int count) {
        AbstractClientPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("No local player"));
            return 0;
        }
        int actual = FiguraTailStressTest.start(seconds, count,
                player.getX(), player.getY(), player.getZ());
        if (actual <= 0) {
            ctx.getSource().sendFailure(Component.literal("Could not load the stress-test tail model"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal(
                "Stress test: " + actual + " rotating tails for " + seconds + " s"), false);
        return 1;
    }
}

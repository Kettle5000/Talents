package com.seniors.talents.common.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.seniors.talents.common.capability.AptitudeCapability;
import com.seniors.talents.common.command.arguments.AptitudeArgument;
import com.seniors.talents.handler.HandlerCommonConfig;
import com.seniors.talents.network.packet.client.SyncAptitudeCapabilityCP;
import com.seniors.talents.registry.RegistryAptitudes;
import com.seniors.talents.registry.aptitude.Aptitude;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public class AptitudeLevelCommand {
    // level arguments only have a lower bound: aptitudeMaxLevel can change after registration (/updateaptitudelevel),
    // so set and add clamp to the current max when they run
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(
                (Commands.literal("aptitudes").requires(source -> source.hasPermission(2)))
                .then(Commands.argument("player", EntityArgument.player())
                        .then(
                                Commands.argument("aptitude", AptitudeArgument.getArgument())
                                .then(Commands.literal("get")
                                        .executes(source -> getAptitude(source, EntityArgument.getPlayer(source, "player"), source.getArgument("aptitude", String.class)))
                                )
                                .then(Commands.literal("set")
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1))
                                            .executes(source -> setAptitude(source, EntityArgument.getPlayer(source, "player"), source.getArgument("aptitude", String.class), IntegerArgumentType.getInteger(source, "level")))
                                        )
                                )
                                .then(Commands.literal(("add"))
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1))
                                                .executes(source -> addAptitude(source, EntityArgument.getPlayer(source, "player"), source.getArgument("aptitude", String.class), IntegerArgumentType.getInteger(source, "level"))))
                                )
                                .then(Commands.literal(("subtract"))
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1))
                                                .executes(source -> subtractAptitude(source, EntityArgument.getPlayer(source, "player"), source.getArgument("aptitude", String.class), IntegerArgumentType.getInteger(source, "level")))
                                        )
                                )
                        )
                )
        );
    }


    public static int getAptitude(CommandContext<CommandSourceStack> source, ServerPlayer player, String aptitudeKey) {
        Aptitude aptitude = RegistryAptitudes.getAptitude(aptitudeKey);

        if (player != null && aptitude != null) {
            AptitudeCapability capability = AptitudeCapability.get(player);
            if (capability == null) {
                source.getSource().sendFailure(Component.translatable("commands.message.capability.not_found"));
                return 0;
            }

            source.getSource().sendSuccess(() -> Component.translatable("commands.message.aptitude.get", player.getName().copy().withStyle(ChatFormatting.BOLD), Component.literal(String.valueOf(capability.getAptitudeLevel(aptitude))).withStyle(ChatFormatting.BOLD), Component.translatable(aptitude.getKey()).withStyle(ChatFormatting.BOLD)), false);

            return Command.SINGLE_SUCCESS;
        }


        return 0;
    }

    public static int setAptitude(CommandContext<CommandSourceStack> source, ServerPlayer player, String aptitudeKey, int setLevel) {
        Aptitude aptitude = RegistryAptitudes.getAptitude(aptitudeKey);

        if (player != null && aptitude != null) {
            AptitudeCapability capability = AptitudeCapability.get(player);
            if (capability == null) {
                source.getSource().sendFailure(Component.translatable("commands.message.capability.not_found"));
                return 0;
            }
            // the max level is read now, not when the command was registered, so /updateaptitudelevel applies at once
            capability.setAptitudeLevel(aptitude, Math.min(setLevel, HandlerCommonConfig.HANDLER.instance().aptitudeMaxLevel));
            SyncAptitudeCapabilityCP.send(player);

            source.getSource().sendSuccess(() -> Component.translatable("commands.message.aptitude.set", player.getName().copy().withStyle(ChatFormatting.BOLD), Component.literal(String.valueOf(capability.getAptitudeLevel(aptitude))).withStyle(ChatFormatting.BOLD), Component.translatable(aptitude.getKey()).withStyle(ChatFormatting.BOLD)), false);


            return Command.SINGLE_SUCCESS;
        }

        return 0;
    }

    public static int addAptitude(CommandContext<CommandSourceStack> source, ServerPlayer player, String aptitudeKey, int addLevel) {
        Aptitude aptitude = RegistryAptitudes.getAptitude(aptitudeKey);

        if (player != null && aptitude != null) {
            AptitudeCapability capability = AptitudeCapability.get(player);
            if (capability == null) {
                source.getSource().sendFailure(Component.translatable("commands.message.capability.not_found"));
                return 0;
            }
            int actualLevel = capability.getAptitudeLevel(aptitude);

            capability.setAptitudeLevel(aptitude,
                    (actualLevel + addLevel) > HandlerCommonConfig.HANDLER.instance().aptitudeMaxLevel
                    ? HandlerCommonConfig.HANDLER.instance().aptitudeMaxLevel : (actualLevel + addLevel));

            SyncAptitudeCapabilityCP.send(player);

            source.getSource().sendSuccess(() -> Component.translatable("commands.message.aptitude.set", player.getName().copy().withStyle(ChatFormatting.BOLD), Component.literal(String.valueOf(capability.getAptitudeLevel(aptitude))).withStyle(ChatFormatting.BOLD), Component.translatable(aptitude.getKey()).withStyle(ChatFormatting.BOLD)), false);


            return Command.SINGLE_SUCCESS;
        }

        return 0;
    }

    public static int subtractAptitude(CommandContext<CommandSourceStack> source, ServerPlayer player, String aptitudeKey, int subtractLevel) {
        Aptitude aptitude = RegistryAptitudes.getAptitude(aptitudeKey);

        if (player != null && aptitude != null) {
            AptitudeCapability capability = AptitudeCapability.get(player);
            if (capability == null) {
                source.getSource().sendFailure(Component.translatable("commands.message.capability.not_found"));
                return 0;
            }
            int actualLevel = capability.getAptitudeLevel(aptitude);

            capability.setAptitudeLevel(aptitude,
                    Math.max((actualLevel - subtractLevel), 1));

            SyncAptitudeCapabilityCP.send(player);

            source.getSource().sendSuccess(() -> Component.translatable("commands.message.aptitude.set", player.getName().copy().withStyle(ChatFormatting.BOLD), Component.literal(String.valueOf(capability.getAptitudeLevel(aptitude))).withStyle(ChatFormatting.BOLD), Component.translatable(aptitude.getKey()).withStyle(ChatFormatting.BOLD)), false);

            return Command.SINGLE_SUCCESS;
        }

        return 0;
    }
}



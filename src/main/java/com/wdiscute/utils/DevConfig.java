package com.wdiscute.utils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.List;

public class DevConfig
{
    public enum Mode
    {
        FANCY,
        FAST,
        OFF
    }

    public static final ModConfigSpec.Builder BUILDER_CLIENT = new ModConfigSpec.Builder();

    public static final ModConfigSpec.BooleanValue SHOW_TOOLTIPS = BUILDER_CLIENT
            .comment("Shows extra tooltips on items")
            .define("show_tooltips", true);

    public static final ModConfigSpec.IntValue ANIMATION_SPEED = BUILDER_CLIENT
            .comment("How fast the animations play")
            .defineInRange("animation_speed", 5, 1, 20);

    public static final ModConfigSpec.EnumValue<Mode> MODE = BUILDER_CLIENT
            .comment("Render mode")
            .defineEnum("mode", Mode.FANCY);

    public static final ModConfigSpec.IntValue BIG_NUMBER = BUILDER_CLIENT
            .comment("A number with a big range, edited in a text box")
            .defineInRange("big_number", 2500, 0, 1000000);

    public static final ModConfigSpec.IntValue NO_SLIDER = ConfigOptOut.slider(BUILDER_CLIENT
            .comment("A number with a small range, edited in a text box")
            .defineInRange("no_slider", 5, 0, 10));

    public static final ModConfigSpec.IntValue BIG_SLIDER = ConfigOptIn.slider(BUILDER_CLIENT
            .comment("A number with a big range, edited with a slider")
            .defineInRange("big_slider", 2500, 0, 10000));

    public static final ModConfigSpec.IntValue STEP_SLIDER = ConfigOptIn.unit(ConfigOptIn.step(BUILDER_CLIENT
            .comment("Snaps to multiples of 5")
            .defineInRange("step_slider", 50, 0, 100), 5), "%");

    public static final ModConfigSpec.IntValue REQUIRES_TOOLTIPS = ConfigOptIn.requires(BUILDER_CLIENT
            .comment("Greyed out while show tooltips is off")
            .defineInRange("requires_tooltips", 5, 0, 10), SHOW_TOOLTIPS);

    public static final ModConfigSpec.IntValue NO_DEFAULT_TOOLTIP = ConfigOptOut.defaultTooltip(BUILDER_CLIENT
            .comment("Doesn't show the default value here")
            .defineInRange("no_default_tooltip", 5, 0, 10));

    public static final ModConfigSpec.BooleanValue HIDDEN = ConfigOptOut.screen(BUILDER_CLIENT
            .comment("Only shows in the config file")
            .define("hidden", true));

    public static final ModConfigSpec.ConfigValue<String> NAME = BUILDER_CLIENT
            .comment("Any text")
            .define("name", "wd");

    public static final ModConfigSpec.DoubleValue HUD_X_OFFSET = BUILDER_CLIENT
            .comment("Hud placement")
            .push("hud")
            .comment("Moves the hud sideways")
            .defineInRange("x_offset", 0d, -100, 100);

    public static final ModConfigSpec.DoubleValue HUD_Y_OFFSET = BUILDER_CLIENT
            .comment("Moves the hud up and down")
            .defineInRange("y_offset", 0d, -100, 100);

    public static final ModConfigSpec.DoubleValue HUD_SCALE = BUILDER_CLIENT
            .comment("Size of the hud")
            .translation("wdutils.configuration.hud_scale")
            .defineInRange("scale", 1.5, 0.1, 6);

    public static final ConfigColor HUD_COLOR = ConfigColor.define(BUILDER_CLIENT
            .comment("Hud colors")
            .push("colors")
            .comment("Color of the hud"), "color", 0xFF6C8CFF, false);

    public static final ConfigColor HUD_BACKGROUND = ConfigColor.define(BUILDER_CLIENT
            .comment("See-through background color"), "background", 0x80000000, true);

    public static final ModConfigSpec.BooleanValue HUD_RAINBOW = BUILDER_CLIENT
            .comment("Cycles the hud color")
            .define("rainbow", false);

    public static final ModConfigSpec.BooleanValue OPTION_1 = BUILDER_CLIENT
            .pop(2)
            .comment("A long section to test scrolling")
            .push("long_section")
            .define("option_1", true);

    public static final ModConfigSpec.BooleanValue OPTION_2 = BUILDER_CLIENT.define("option_2", false);
    public static final ModConfigSpec.BooleanValue OPTION_3 = BUILDER_CLIENT.define("option_3", true);
    public static final ModConfigSpec.BooleanValue OPTION_4 = BUILDER_CLIENT.define("option_4", false);
    public static final ModConfigSpec.BooleanValue OPTION_5 = BUILDER_CLIENT.define("option_5", true);
    public static final ModConfigSpec.BooleanValue OPTION_6 = BUILDER_CLIENT.define("option_6", false);
    public static final ModConfigSpec.BooleanValue OPTION_7 = BUILDER_CLIENT.define("option_7", true);
    public static final ModConfigSpec.BooleanValue OPTION_8 = BUILDER_CLIENT.define("option_8", false);
    public static final ModConfigSpec.IntValue OPTION_9 = BUILDER_CLIENT.defineInRange("option_9", 3, 0, 10);
    public static final ModConfigSpec.IntValue OPTION_10 = BUILDER_CLIENT.defineInRange("option_10", 7, 0, 10);

    public static final ModConfigSpec SPEC_CLIENT = BUILDER_CLIENT.pop().build();

    public static final ConfigButton CENTER_HUD = new ConfigButton(SPEC_CLIENT, "hud", "Center hud")
    {
        @Override
        public void click(ConfigScreen screen)
        {
            screen.setPending(HUD_X_OFFSET, 0d);
            screen.setPending(HUD_Y_OFFSET, 0d);
        }
    };


    public static final ModConfigSpec.Builder BUILDER_COMMON = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue TICK_DELAY = BUILDER_COMMON
            .comment("Ticks between updates")
            .worldRestart()
            .defineInRange("tick_delay", 20, 1, 200);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> FAVOURITE_ITEMS = BUILDER_COMMON
            .comment("Item ids")
            .defineList("favourite_items", List.of("minecraft:diamond", "minecraft:emerald"), () -> "", o -> o instanceof String);

    public static final ModConfigSpec.ConfigValue<List<? extends Integer>> LUCKY_NUMBERS = BUILDER_COMMON
            .comment("Any numbers")
            .defineList("lucky_numbers", List.of(7, 13), () -> 0, o -> o instanceof Integer);

    public static final ConfigItem FAVOURITE_ITEM = ConfigItem.define(BUILDER_COMMON
            .comment("Item shown on the hud"), "favourite_item", "minecraft:diamond");

    public static final ConfigEntry<EntityType<?>> FAVOURITE_MOB = ConfigEntry.define(BUILDER_COMMON
            .comment("Any entity"), "favourite_mob", "minecraft:creeper", BuiltInRegistries.ENTITY_TYPE);

    public static final ConfigEntryList<Block> FAVOURITE_BLOCKS = ConfigEntryList.define(BUILDER_COMMON
            .comment("Any blocks"), "favourite_blocks", List.of("minecraft:stone", "minecraft:dirt"), BuiltInRegistries.BLOCK);

    public static final ModConfigSpec.DoubleValue SPAWN_CHANCE = BUILDER_COMMON
            .comment("World generation")
            .push("world")
            .comment("Chance for things to spawn")
            .defineInRange("spawn_chance", 0.25, 0, 1);

    public static final ModConfigSpec.LongValue MAX_COUNT = BUILDER_COMMON
            .comment("A long with a huge range")
            .defineInRange("max_count", 64L, 0L, Long.MAX_VALUE);

    public static final ModConfigSpec SPEC_COMMON = BUILDER_COMMON.pop().build();


    public static final ModConfigSpec.Builder BUILDER_SERVER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue DIFFICULTY_MULTIPLIER = BUILDER_SERVER
            .comment("Multiplies every difficulty value")
            .defineInRange("difficulty_multiplier", 1d, 0d, 100d);

    public static final ModConfigSpec.BooleanValue ALLOW_CHEATS = BUILDER_SERVER
            .comment("Allows cheaty things")
            .define("allow_cheats", false);

    public static final ModConfigSpec.IntValue START_MONEY = BUILDER_SERVER
            .comment("Economy")
            .push("economy")
            .comment("Money new players start with")
            .defineInRange("start_money", 100, 0, 10000);

    public static final ModConfigSpec.DoubleValue TAX_RATE = BUILDER_SERVER
            .comment("Cut taken from every sale")
            .defineInRange("tax_rate", 0.1, 0, 1);

    public static final ModConfigSpec SPEC_SERVER = BUILDER_SERVER.pop().build();
}

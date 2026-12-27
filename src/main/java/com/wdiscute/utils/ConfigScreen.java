package com.wdiscute.utils;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.mojang.blaze3d.platform.InputConstants;
import com.wdiscute.utils.network.ServerConfigChangePayload;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.awt.Color;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ConfigScreen extends Screen
{
    public static final int TEXT = 0xFFE6E8EE;
    public static final int TEXT_DIM = 0xFF8A8F9C;
    public static final int LINE = 0xFF2B2E36;
    public static final int FIELD = 0xFF24262D;
    public static final int FIELD_HOVER = 0xFF30333B;
    public static final int PANEL = 0xC00A0B0E;
    public static final int ERROR = 0xFFFF6B6B;
    public static final int[] PRESETS = {0xFFFFFFFF, 0xFF8A8F9C, 0xFFFF5555, 0xFFFFAA00, 0xFFFFFF55, 0xFF55FF55, 0xFF6C8CFF, 0xFFFF55FF};

    public final Screen parent;
    public final String modId;
    public final int accent;
    public final List<ModConfigSpec> specs = new ArrayList<>();
    public final List<ModConfig> remoteConfigs = new ArrayList<>();
    public final List<Group> groups = new ArrayList<>();
    public final List<Row> rows = new ArrayList<>();
    public final List<FlatButton> buttons = new ArrayList<>();
    public FlatButton saveButton;
    public FlatButton revertButton;
    public FlatButton closeButton;
    public long savedTime;

    public EditBox search;
    public EditBox focused;
    public Row dragging;
    public Group jumped;
    public ColorRow picker;
    public boolean draggingScrollbar;

    public double scroll;
    public double scrollTarget;
    public double maxScroll;
    public int thumbH;
    public double sideScroll;
    public double sideScrollTarget;
    public double sideMaxScroll;
    public int contentHeight;
    public long lastFrame;
    public float dt;
    public float sideOpen;

    //remembered while the game is open
    public static boolean sidebarHidden;

    public int panelX;
    public int panelY;
    public int panelW;
    public int panelH;
    public int sideW;
    public int contentX;
    public int contentY;
    public int contentW;
    public int contentH;

    public ConfigScreen(Screen parent, String modId, int accent)
    {
        super(Component.literal(ModList.get().getModContainerById(modId).map(o -> o.getModInfo().getDisplayName()).orElse(modId)));
        this.parent = parent;
        this.modId = modId;
        this.accent = accent;
    }

    public static void register(ModLoadingContext context, int accent)
    {
        String modId = context.getActiveNamespace();
        context.registerExtensionPoint(IConfigScreenFactory.class, () -> (container, parent) -> new ConfigScreen(parent, modId, accent));
    }

    @Override
    public void init()
    {
        //panel
        panelW = Math.min(width - 20, 620);
        panelH = Math.min(height - 20, 420);
        panelX = (width - panelW) / 2;
        panelY = (height - panelH) / 2;

        //content
        contentY = panelY + 32;
        contentH = panelH - 32 - 30;
        sideOpen = sidebarHidden ? 0 : 1;
        updateSidebar();

        //search box, kept across resizes
        if (search == null)
        {
            search = new EditBox(font, 0, 0, 0, 10, Component.empty());
            search.setBordered(false);
            search.setMaxLength(100);
            search.setHint(Component.translatable("wdutils.config.search").withStyle(o -> o.withColor(TEXT_DIM)));
            search.setTextColor(TEXT);
            search.setResponder(o ->
            {
                scrollTarget = 0;
                jumped = null;
            });
        }
        search.setX(panelX + panelW - 154);
        search.setY(panelY + 11);
        search.setWidth(140);

        //options, built once
        if (groups.isEmpty())
            build();

        //footer buttons
        buttons.clear();
        saveButton = new FlatButton(Component.translatable("wdutils.config.save"), true, panelX + panelW - 82, panelY + panelH - 24, 72, this::save);
        revertButton = new FlatButton(Component.empty(), false, panelX + panelW - 160, panelY + panelH - 24, 72, this::revert);
        closeButton = new FlatButton(Component.translatable("wdutils.config.close"), false, panelX + panelW - 82, panelY + panelH - 24, 72, () -> minecraft.gui.setScreen(parent));
        buttons.add(saveButton);
        buttons.add(revertButton);
        buttons.add(closeButton);

        lastFrame = System.currentTimeMillis();
    }

    public void build()
    {
        for (ModConfig.Type type : ModConfig.Type.values())
        {
            for (ModConfig config : ModConfigs.getConfigSet(type))
            {
                if (!config.getModId().equals(modId)) continue;
                if (config.getLoadedConfig() == null) continue;
                if (type == ModConfig.Type.SYNCED && minecraft.player == null) continue;
                if (!(config.getSpec() instanceof ModConfigSpec spec)) continue;

                //server configs on a dedicated server, only ops can change them
                boolean remote = type == ModConfig.Type.SYNCED && !minecraft.hasSingleplayerServer();
                boolean locked = remote && !minecraft.player.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
                if (remote)
                    remoteConfigs.add(config);

                //config type group
                specs.add(spec);
                Group group = new Group(Component.translatable("wdutils.config." + type.name().toLowerCase(Locale.ROOT)), null, 0, null);
                group.locked = locked;
                groups.add(group);
                addButtons(spec, "", group);
                addValues(spec, config, locked, spec.getValues(), new ArrayList<>(), group);
            }
        }

        //remove empty groups, nested ones first
        for (int i = groups.size() - 1; i >= 0; i--)
        {
            Group group = groups.get(i);
            if (group.rows.isEmpty() && group.buttons.isEmpty() && group.display == null && groups.stream().noneMatch(o -> o.parent == group))
                groups.remove(i);
        }
    }

    public void addValues(ModConfigSpec spec, ModConfig config, boolean locked, UnmodifiableConfig values, List<String> path, Group group)
    {
        //values
        for (Object o : values.valueMap().values())
        {
            if (o instanceof ModConfigSpec.ConfigValue<?> cv)
            {
                if (ConfigOptOut.HIDDEN.contains(cv)) continue;

                Row row = row(spec, cv);
                row.config = config;
                row.locked = locked;
                if (locked)
                    row.tooltip.add(Component.translatable("wdutils.config.op_only").withStyle(ChatFormatting.RED));
                group.rows.add(row);
                rows.add(row);
                if (ConfigOptIn.COLLAPSED.contains(cv))
                    group.collapsed = true;
            }
        }

        //sections
        for (Map.Entry<String, Object> entry : values.valueMap().entrySet())
        {
            if (entry.getValue() instanceof UnmodifiableConfig uc)
            {
                List<String> sectionPath = new ArrayList<>(path);
                sectionPath.add(entry.getKey());

                String key = key(spec.getLevelTranslationKey(sectionPath), entry.getKey());
                Component description = null;
                List<String> comment = comment(key, spec.getLevelComment(sectionPath));
                if (!comment.isEmpty())
                    description = Component.literal(comment.get(0));

                Group section = new Group(label(key, entry.getKey()), description, sectionPath.size(), group);
                groups.add(section);
                addButtons(spec, String.join(".", sectionPath), section);

                //display of the section
                for (ConfigDisplay display : ConfigDisplay.ALL)
                    if (display.spec == spec && display.section.equals(String.join(".", sectionPath)))
                        section.display = display;

                addValues(spec, config, locked, uc, sectionPath, section);
            }
        }
    }

    public void addButtons(ModConfigSpec spec, String section, Group group)
    {
        for (ConfigButton button : ConfigButton.ALL)
            if (button.spec == spec && button.section.equals(section))
                group.buttons.add(new ButtonRow(button));
    }

    public Row row(ModConfigSpec spec, ModConfigSpec.ConfigValue<?> cv)
    {
        ModConfigSpec.ValueSpec vs = spec.getSpec().get(cv.getPath());
        Object current = cv.get();

        if (ConfigColor.ALL.containsKey(cv))
            return new ColorRow(cv, vs, ConfigColor.ALL.get(cv).alpha);
        if (ConfigItem.ALL.containsKey(cv))
            return new EntryRow(cv, vs, BuiltInRegistries.ITEM);
        if (current instanceof List<?>)
            return new ListRow(cv, vs, ConfigEntry.REGISTRIES.get(cv));
        if (ConfigEntry.REGISTRIES.containsKey(cv))
            return new EntryRow(cv, vs, ConfigEntry.REGISTRIES.get(cv));
        if (current instanceof Boolean)
            return new ToggleRow(cv, vs);
        if (current instanceof Enum<?>)
            return new EnumRow(cv, vs);
        if (current instanceof Number && vs.getRange() != null && !ConfigOptOut.NO_SLIDER.contains(cv))
        {
            double min = ((Number) vs.getRange().getMin()).doubleValue();
            double max = ((Number) vs.getRange().getMax()).doubleValue();
            if (max - min <= 1000 || ConfigOptIn.SLIDER.contains(cv))
                return new SliderRow(cv, vs, min, max);
        }
        return new TextRow(cv, vs);
    }

    //value being edited, or the saved one if it isn't on the screen
    @SuppressWarnings("unchecked")
    public <T> T getPending(ModConfigSpec.ConfigValue<T> cv)
    {
        for (Row row : rows)
            if (row.value.equals(cv)) return (T) row.pending;
        return cv.get();
    }

    //changes the value on the screen, saved with everything else
    public <T> void setPending(ModConfigSpec.ConfigValue<T> cv, T o)
    {
        for (Row row : rows)
            if (row.value.equals(cv))
                row.set(o);
    }

    //the mod's lang key, or modid.configuration.name
    public String key(String key, String name)
    {
        if (key != null) return key;
        return modId + ".configuration." + name;
    }

    //lines of the comment, translated with key.tooltip
    public static List<String> comment(String key, String comment)
    {
        List<String> original = new ArrayList<>();
        if (comment != null)
            original.addAll(Arrays.asList(comment.split("\n")));
        if (!Utils.i18nExists(key + ".tooltip")) return original;

        //keep the range and allowed values added by forge
        List<String> lines = new ArrayList<>(Arrays.asList(Component.translatable(key + ".tooltip").getString().split("\n")));
        for (String line : original)
            if (line.startsWith(" Range: ") || line.startsWith("Allowed Values: "))
                lines.add(line);
        return lines;
    }

    //lang key if it exists, the text itself if not
    public static Component keyOrText(String text)
    {
        if (Utils.i18nExists(text))
            return Component.translatable(text);
        return Component.literal(text);
    }

    //shortest id that starts with the text
    public static String suggest(Registry<?> registry, String text)
    {
        String suggestion = null;
        String typed = text.trim().toLowerCase(Locale.ROOT);
        if (typed.isEmpty()) return null;

        for (Identifier rl : registry.keySet())
        {
            String id = rl.toString();
            if (!typed.contains(":"))
                id = rl.getPath();
            if (id.startsWith(typed) && !id.equals(typed) && (suggestion == null || id.length() < suggestion.length()))
                suggestion = id;
        }
        return suggestion;
    }

    //registered id, null if it doesn't exist
    public static String parseEntry(Registry<?> registry, String text)
    {
        Identifier rl = Identifier.tryParse(text.trim());
        if (rl == null) return null;
        if (!registry.containsKey(rl)) return null;
        return rl.toString();
    }

    //items and blocks have an icon, only inside a world
    public static boolean hasIcon(Registry<?> registry)
    {
        if (!Items.STONE.builtInRegistryHolder().areComponentsBound()) return false;
        return registry == BuiltInRegistries.ITEM || registry == BuiltInRegistries.BLOCK;
    }

    public static Component label(String key, String name)
    {
        if (key != null && Utils.i18nExists(key))
            return Component.translatable(key);
        return Component.literal(pretty(name));
    }

    //some_name -> Some name
    public static String pretty(String name)
    {
        String s = name.replace('_', ' ').toLowerCase(Locale.ROOT);
        if (s.isEmpty()) return s;
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    //rect with the corners cut
    public static void rect(GuiGraphicsExtractor guiGraphics, int x, int y, int w, int h, int color)
    {
        ScreenUtils.fill(guiGraphics, x + 1, y, w - 2, h, color);
        ScreenUtils.fill(guiGraphics, x, y + 1, 1, h - 2, color);
        ScreenUtils.fill(guiGraphics, x + w - 1, y + 1, 1, h - 2, color);
    }

    public static boolean inside(double mouseX, double mouseY, int x, int y, int w, int h)
    {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    //tinted icon from textures/gui/config, centered on cx, cy
    public static void icon(GuiGraphicsExtractor guiGraphics, String name, int w, int h, int cx, int cy, int color)
    {
        ScreenUtils.setColor(color);
        new ScreenUtils.Image(Utils.rl(Utils.MOD_ID, "textures/gui/config/" + name + ".png"), w, h).render(guiGraphics, cx - w / 2, cy - h / 2);
    }

    public static void playClick()
    {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK));
    }

    public void focus(EditBox box)
    {
        if (focused != null)
            focused.setFocused(false);
        focused = box;
        if (box != null)
            box.setFocused(true);

        //put back the saved text on boxes left invalid
        for (Row row : rows)
            row.unfocused();
    }

    //while searching the sidebar only lists matching groups
    public boolean inSidebar(Group group)
    {
        return group.visible || search.getValue().isBlank();
    }

    //sidebar width follows the toggle, hidden on small screens
    public void updateSidebar()
    {
        sideW = 0;
        if (canHideSidebar())
            sideW = Math.round(130 * sideOpen);
        contentX = panelX + sideW;
        contentW = panelW - sideW;
    }

    public boolean canHideSidebar()
    {
        return panelW >= 440;
    }

    public void layout()
    {
        String query = search.getValue().toLowerCase(Locale.ROOT).trim();
        int y = 4;

        for (Group group : groups)
        {
            for (Row row : group.rows)
                row.visible = false;
            for (ButtonRow button : group.buttons)
                button.visible = false;
            group.displayVisible = false;

            //shown groups
            group.visible = !group.hidden();
            if (!query.isEmpty())
                group.visible = group.matches(query);
            if (!group.visible) continue;

            //gap above sections
            if (group.depth > 0)
                y += 4;

            group.top = y;
            y += group.height();

            //collapsed groups only show their header
            if (query.isEmpty() && group.collapsed) continue;

            //display under the header
            if (group.display != null)
            {
                group.displayVisible = true;
                group.displayTop = y;
                y += group.display.height + 4;
            }

            for (Row row : group.rows)
            {
                if (!query.isEmpty() && !row.matches(query)) continue;
                row.visible = true;
                row.top = y;
                row.h = row.height();
                y += row.h + 2;
            }

            //buttons under the options
            for (ButtonRow button : group.buttons)
            {
                if (!query.isEmpty() && !button.matches(query)) continue;
                button.visible = true;
                button.top = y;
                y += 24;
            }
            y += 4;
        }

        contentHeight = y;
        maxScroll = Math.max(0, y - contentH);
        scrollTarget = Math.clamp(scrollTarget, 0, maxScroll);
        scroll = Math.clamp(scroll, 0, maxScroll);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor guiGraphics)
    {
        int mouseX = guiGraphics.mouseX();
        int mouseY = guiGraphics.mouseY();
        long now = System.currentTimeMillis();
        dt = Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;

        //sidebar slide
        sideOpen = Mth.lerp(Math.min(1, dt * 14), sideOpen, sidebarHidden ? 0 : 1);
        if (Math.abs(sideOpen - (sidebarHidden ? 0 : 1)) < 0.01f)
            sideOpen = sidebarHidden ? 0 : 1;
        updateSidebar();

        layout();

        //smooth scroll
        scroll = Mth.lerp(Math.min(1, dt * 14), scroll, scrollTarget);
        if (Math.abs(scroll - scrollTarget) < 0.2)
            scroll = scrollTarget;
        sideScroll = Mth.lerp(Math.min(1, dt * 14), sideScroll, sideScrollTarget);

        //background
        ScreenUtils.fill(guiGraphics, 0, 0, width, height, 0xA0000000);

        //panel
        rect(guiGraphics, panelX - 1, panelY - 1, panelW + 2, panelH + 2, 0x60000000);
        rect(guiGraphics, panelX, panelY, panelW, panelH, PANEL);

        //sidebar toggle
        int titleX = panelX + 12;
        if (canHideSidebar())
        {
            boolean hovered = inside(mouseX, mouseY, panelX + 8, panelY + 8, 16, 16);
            if (hovered)
            {
                rect(guiGraphics, panelX + 8, panelY + 8, 16, 16, FIELD_HOVER);
                ScreenUtils.Tooltip.set(Component.translatable(sidebarHidden ? "wdutils.config.show_sidebar" : "wdutils.config.hide_sidebar"));
            }
            icon(guiGraphics, sidebarHidden ? "right" : "left", 3, 5, panelX + 16, panelY + 16, hovered ? TEXT : TEXT_DIM);
            titleX = panelX + 30;
        }

        //header
        ScreenUtils.text(guiGraphics, font, title, titleX, panelY + 8, TEXT, false);
        ScreenUtils.text(guiGraphics, font, Component.translatable("wdutils.config.title"), titleX, panelY + 18, TEXT_DIM, false);
        ScreenUtils.fill(guiGraphics, panelX, panelY + 31, panelW, 1, LINE);

        //search box
        rect(guiGraphics, panelX + panelW - 160, panelY + 7, 150, 17, search == focused ? FIELD_HOVER : FIELD);
        if (search == focused)
            ScreenUtils.fill(guiGraphics, panelX + panelW - 159, panelY + 23, 148, 1, accent);
        search.extractRenderState(guiGraphics);

        //sidebar
        if (sideW > 0)
            renderSidebar(guiGraphics, mouseX, mouseY);

        //content
        renderContent(guiGraphics, mouseX, mouseY);

        //color picker
        if (picker != null)
        {
            guiGraphics.nextStratum();
            picker.renderPicker(guiGraphics, mouseX, mouseY);
        }

        //footer
        ScreenUtils.fill(guiGraphics, panelX, panelY + panelH - 30, panelW, 1, LINE);
        int changes = (int) rows.stream().filter(Row::changed).count();
        String unsavedKey = "wdutils.config.unsaved.plural";
        if (changes == 1)
            unsavedKey = "wdutils.config.unsaved";
        if (changes > 0)
            ScreenUtils.text(guiGraphics, font, Component.translatable(unsavedKey, changes), panelX + 12, panelY + panelH - 19, TEXT_DIM, false);
        else if (System.currentTimeMillis() - savedTime < 2000)
            ScreenUtils.text(guiGraphics, font, Component.translatable("wdutils.config.saved"), panelX + 12, panelY + panelH - 19, accent, false);

        //save and revert with changes, only close without
        saveButton.visible = changes > 0;
        revertButton.visible = changes > 0;
        closeButton.visible = changes == 0;

        //revert label sized to its text
        String revertKey = "wdutils.config.revert.plural";
        if (changes == 1)
            revertKey = "wdutils.config.revert";
        revertButton.text = Component.translatable(revertKey, changes);
        revertButton.w = font.width(revertButton.text) + 16;
        revertButton.x = saveButton.x - 6 - revertButton.w;
        for (FlatButton button : buttons)
            button.render(guiGraphics, mouseX, mouseY);

        //tooltip
        ScreenUtils.Tooltip.render(guiGraphics, font, mouseX, mouseY);
    }

    public void renderSidebar(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
    {
        ScreenUtils.fill(guiGraphics, panelX + sideW - 1, contentY, 1, contentH, LINE);

        //active group is the last one scrolled past
        Group active = null;
        for (Group group : groups)
            if (group.visible && group.top <= scroll + 2)
                active = group;

        //at the bottom the last group is active
        if (maxScroll > 0 && scroll >= maxScroll - 1)
            for (Group group : groups)
                if (group.visible)
                    active = group;

        //a group picked in the sidebar stays active until scrolling
        if (jumped != null && jumped.visible)
            active = jumped;

        guiGraphics.enableScissor(panelX, contentY, panelX + sideW - 1, contentY + contentH);

        int y = contentY + 6 - (int) sideScroll;
        for (Group group : groups)
        {
            if (!inSidebar(group)) continue;

            group.sideY = y;
            boolean hovered = inside(mouseX, mouseY, panelX + 6, y, sideW - 13, 16) && inside(mouseX, mouseY, panelX, contentY, sideW, contentH);
            int x = panelX + 12 + Math.max(0, group.depth - 1) * 8;

            //active and hover background
            if (group == active)
                rect(guiGraphics, panelX + 6, y, sideW - 13, 16, FIELD);
            else if (hovered)
                rect(guiGraphics, panelX + 6, y, sideW - 13, 16, 0x0CFFFFFF);

            //active marker
            if (group == active)
                ScreenUtils.fill(guiGraphics, panelX + 6, y + 4, 2, 8, accent);

            //name
            int color = TEXT_DIM;
            if (group == active || hovered)
                color = TEXT;
            Component name = group.name;
            if (group.depth == 0)
            {
                name = group.name.copy().withStyle(ChatFormatting.BOLD);
                color = accent;
            }
            ScreenUtils.text(guiGraphics, font, name, x, y + 4, color, false, Math.max(1, panelX + sideW - 10 - x));

            y += 18;
        }

        guiGraphics.disableScissor();

        sideMaxScroll = Math.max(0, y + (int) sideScroll - contentY - contentH);
        sideScrollTarget = Math.clamp(sideScrollTarget, 0, sideMaxScroll);
    }

    public void renderContent(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
    {
        boolean mouseInContent = inside(mouseX, mouseY, contentX, contentY, contentW, contentH);
        if (picker != null && picker.overPicker(mouseX, mouseY))
            mouseInContent = false;
        int x = contentX + 10;
        int w = contentW - 22;

        guiGraphics.enableScissor(contentX, contentY, contentX + contentW, contentY + contentH);

        //empty
        if (contentHeight <= 4)
        {
            String key = "wdutils.config.no_results";
            if (groups.isEmpty())
                key = "wdutils.config.empty";
            ScreenUtils.centeredText(guiGraphics, font, Component.translatable(key), contentX + contentW / 2, contentY + contentH / 2 - 4, TEXT_DIM, false);
        }

        for (Group group : groups)
        {
            if (!group.visible) continue;

            //group header
            int indent = group.indent();
            group.x = x + indent;
            group.y = contentY + group.top - (int) scroll;
            group.w = w - indent;
            if (group.y + group.height() >= contentY && group.y <= contentY + contentH)
                group.render(guiGraphics, mouseInContent && group.overHeader(mouseX, mouseY));

            //display
            if (group.displayVisible)
            {
                int displayY = contentY + group.displayTop - (int) scroll;
                if (displayY + group.display.height >= contentY && displayY <= contentY + contentH)
                {
                    rect(guiGraphics, group.x, displayY, group.w, group.display.height, 0x60000000);
                    group.display.render(guiGraphics, this, group.x, displayY, group.w);
                }
            }

            for (Row row : group.rows)
            {
                if (!row.visible) continue;

                row.x = x + indent;
                row.y = contentY + row.top - (int) scroll;
                row.w = w - indent;
                row.ww = Math.min(160, row.w / 2);
                row.wx = row.x + row.w - 22 - row.ww;

                boolean hovered = mouseInContent && inside(mouseX, mouseY, row.x, row.y, row.w, row.h);
                row.hover = Mth.lerp(Math.min(1, dt * 16), row.hover, hovered ? 1 : 0);

                if (row.y + row.h >= contentY && row.y <= contentY + contentH)
                    row.render(guiGraphics, mouseX, mouseY, hovered);
            }

            for (ButtonRow button : group.buttons)
            {
                if (!button.visible) continue;

                button.x = x + indent;
                button.y = contentY + button.top - (int) scroll;
                button.w = w - indent;
                if (button.y + 22 >= contentY && button.y <= contentY + contentH)
                    button.render(guiGraphics, mouseInContent && button.over(mouseX, mouseY));
            }
        }

        guiGraphics.disableScissor();

        //top and bottom fades
        guiGraphics.nextStratum();
        ScreenUtils.fillGradient(guiGraphics, contentX, contentY, contentW, 6, PANEL, PANEL, 0x000A0B0E, 0x000A0B0E);
        ScreenUtils.fillGradient(guiGraphics, contentX, contentY + contentH - 6, contentW, 6, 0x000A0B0E, 0x000A0B0E, PANEL, PANEL);

        //scrollbar
        if (maxScroll > 0)
        {
            thumbH = Math.max(20, contentH * contentH / contentHeight);
            int thumbY = contentY + (int) ((contentH - thumbH) * (scroll / maxScroll));
            boolean hovered = draggingScrollbar || onScrollbar(mouseX, mouseY);
            ScreenUtils.fill(guiGraphics, contentX + contentW - 5, thumbY, hovered ? 3 : 2, thumbH, hovered ? TEXT_DIM : LINE);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick)
    {
        double mouseX = event.x();
        double mouseY = event.y();

        //right click clears search
        if (event.button() == InputConstants.MOUSE_BUTTON_RIGHT && inside(mouseX, mouseY, panelX + panelW - 160, panelY + 7, 150, 17))
        {
            focus(search);
            search.setValue("");
            return true;
        }

        //search box
        if (search.isMouseOver(mouseX, mouseY))
        {
            focus(search);
            search.mouseClicked(event, doubleClick);
            return true;
        }

        focus(null);

        //right click only clears text boxes
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT)
        {
            if (event.button() != InputConstants.MOUSE_BUTTON_RIGHT) return true;
            if (!inside(mouseX, mouseY, contentX, contentY, contentW, contentH)) return true;
            if (picker != null && picker.overPicker(mouseX, mouseY)) return true;

            for (Row row : rows)
                if (row.visible && !row.locked && !row.disabled() && inside(mouseX, mouseY, row.x, row.y, row.w, row.h))
                    row.rightClick(mouseX, mouseY);
            return true;
        }

        //color picker, clicking outside closes it
        if (picker != null)
        {
            if (!picker.clickPicker(mouseX, mouseY))
                picker = null;
            return true;
        }

        //sidebar toggle
        if (canHideSidebar() && inside(mouseX, mouseY, panelX + 8, panelY + 8, 16, 16))
        {
            sidebarHidden = !sidebarHidden;
            playClick();
            return true;
        }

        //footer buttons
        for (FlatButton b : buttons)
            if (b.click(mouseX, mouseY)) return true;

        //scrollbar
        if (maxScroll > 0 && onScrollbar(mouseX, mouseY))
        {
            draggingScrollbar = true;
            jumped = null;
            scrollToMouse(mouseY);
            return true;
        }

        //sidebar jumps to the group
        if (sideW > 0 && inside(mouseX, mouseY, panelX, contentY, sideW, contentH))
        {
            for (Group group : groups)
            {
                if (!inSidebar(group)) continue;
                if (!inside(mouseX, mouseY, panelX + 6, group.sideY, sideW - 13, 16)) continue;

                group.expand();
                layout();
                scrollTarget = Math.clamp(group.top - 4, 0, maxScroll);
                jumped = group;
                playClick();
                return true;
            }
        }

        //content
        if (inside(mouseX, mouseY, contentX, contentY, contentW, contentH))
        {
            for (Group group : groups)
            {
                if (!group.visible) continue;

                //collapse toggle
                if (search.getValue().isBlank() && group.overHeader(mouseX, mouseY))
                {
                    group.collapsed = !group.collapsed;
                    playClick();
                    return true;
                }

                for (Row row : group.rows)
                {
                    if (!row.visible) continue;
                    if (!inside(mouseX, mouseY, row.x, row.y, row.w, row.h)) continue;

                    //lists open even when locked
                    if (row instanceof ListRow lr && lr.clickHeader(mouseX, mouseY)) return true;

                    //locked rows can't be edited
                    if (row.locked) return true;
                    if (row.disabled()) return true;

                    //reset button
                    if (inside(mouseX, mouseY, row.x + row.w - 18, row.y + 3, 16, 16))
                    {
                        if (!row.isDefault())
                        {
                            row.set(row.value.getDefault());
                            playClick();
                        }
                        return true;
                    }

                    return row.click(mouseX, mouseY, event);
                }

                for (ButtonRow br : group.buttons)
                {
                    if (!br.visible) continue;
                    if (!br.over(mouseX, mouseY)) continue;

                    playClick();
                    br.button.click(this);
                    return true;
                }
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    public boolean onScrollbar(double mouseX, double mouseY)
    {
        return inside(mouseX, mouseY, contentX + contentW - 8, contentY, 8, contentH);
    }

    public void scrollToMouse(double mouseY)
    {
        double t = (mouseY - contentY - thumbH / 2.0) / (contentH - thumbH);
        scrollTarget = Math.clamp(t * maxScroll, 0, maxScroll);
        scroll = scrollTarget;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY)
    {
        double mouseX = event.x();
        double mouseY = event.y();

        if (draggingScrollbar)
        {
            scrollToMouse(mouseY);
            return true;
        }

        if (picker != null && picker.dragPicker(mouseX, mouseY))
            return true;

        if (dragging != null)
        {
            dragging.drag(mouseX);
            return true;
        }

        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event)
    {
        draggingScrollbar = false;
        dragging = null;
        if (picker != null)
            picker.releasePicker();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY)
    {
        //sidebar
        if (sideW > 0 && inside(mouseX, mouseY, panelX, contentY, sideW, contentH))
        {
            sideScrollTarget = Math.clamp(sideScrollTarget - scrollY * 30, 0, sideMaxScroll);
            return true;
        }

        //content
        scrollTarget = Math.clamp(scrollTarget - scrollY * 40, 0, maxScroll);
        picker = null;
        jumped = null;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event)
    {
        //esc closes the color picker
        if (picker != null && event.isEscape())
        {
            picker = null;
            return true;
        }

        //row shortcuts
        for (Row row : rows)
            if (row.keyPressed(event)) return true;

        //esc and enter leave the focused box
        if (focused != null && (event.isEscape() || event.isConfirmation()))
        {
            focus(null);
            return true;
        }

        if (focused != null && focused.keyPressed(event))
            return true;

        //ctrl + f focuses search
        if (event.key() == InputConstants.KEY_F && event.hasControlDown())
        {
            focus(search);
            return true;
        }

        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(CharacterEvent event)
    {
        if (focused != null && focused.charTyped(event))
            return true;
        return super.charTyped(event);
    }

    @Override
    public void onClose()
    {
        save();
        minecraft.gui.setScreen(parent);
    }

    //puts every edited value back to the saved one
    public void revert()
    {
        for (Row row : rows)
            if (row.changed())
                row.set(row.value.getRaw());
    }

    //apply and save edited values
    public void save()
    {
        //server configs on a dedicated server are sent to it
        for (ModConfig config : remoteConfigs)
        {
            List<ServerConfigChangePayload.Change> changes = new ArrayList<>();
            for (Row row : rows)
                if (row.config == config && row.changed())
                    changes.add(new ServerConfigChangePayload.Change(row.value.getPath(), ServerConfigChangePayload.write(row.pending)));
            if (!changes.isEmpty())
                ClientPacketDistributor.sendToServer(new ServerConfigChangePayload(config.getFileName(), changes));
        }

        for (Row row : rows)
            if (row.changed())
                row.value.set(row.pending);
        for (ModConfigSpec spec : specs)
            spec.save();
        savedTime = System.currentTimeMillis();
    }

    public class Group
    {
        public final Component name;
        public final Component description;
        public final int depth;
        public final Group parent;
        public final List<Row> rows = new ArrayList<>();
        public final List<ButtonRow> buttons = new ArrayList<>();
        public ConfigDisplay display;
        public boolean collapsed;
        public boolean locked;
        public boolean visible;
        public boolean displayVisible;
        public int top;
        public int displayTop;
        public int sideY;

        //header position, set while rendering
        public int x;
        public int y;
        public int w;

        public Group(Component name, Component description, int depth, Group parent)
        {
            this.name = name;
            this.description = description;
            this.depth = depth;
            this.parent = parent;
        }

        public boolean hidden()
        {
            return parent != null && (parent.collapsed || parent.hidden());
        }

        public void expand()
        {
            collapsed = false;
            if (parent != null)
                parent.expand();
        }

        public boolean matches(String query)
        {
            return rows.stream().anyMatch(o -> o.matches(query)) || buttons.stream().anyMatch(o -> o.matches(query));
        }

        public int indent()
        {
            return Math.max(0, depth - 1) * 10;
        }

        public int height()
        {
            int h = 22;
            if (depth == 0)
                h = 28;
            if (description != null && !collapsed)
                h += 10;
            return h;
        }

        public boolean overHeader(double mouseX, double mouseY)
        {
            return inside(mouseX, mouseY, x, y, w, height() - 4);
        }

        public void render(GuiGraphicsExtractor guiGraphics, boolean hovered)
        {
            //config type header
            if (depth == 0)
            {
                MutableComponent text = name.copy().withStyle(ChatFormatting.BOLD);
                if (locked)
                    text.append(" ").append(Component.translatable("wdutils.config.read_only"));
                ScreenUtils.text(guiGraphics, font, text, x + 2, y + 10, accent, false);
                ScreenUtils.fill(guiGraphics, x + 8 + font.width(text), y + 14, w - 8 - font.width(text), 1, LINE);
                return;
            }

            int bh = height() - 4;

            //band
            rect(guiGraphics, x, y, w, bh, hovered ? 0x16FFFFFF : 0x0CFFFFFF);
            ScreenUtils.fill(guiGraphics, x, y + 3, 2, bh - 6, TEXT_DIM);

            //section name
            ScreenUtils.text(guiGraphics, font, name.copy().withStyle(ChatFormatting.BOLD), x + 8, y + 5, TEXT, false, w - 30);

            //collapse arrow
            int arrowColor = hovered ? TEXT : TEXT_DIM;
            if (collapsed)
                icon(guiGraphics, "collapsed", 4, 4, x + w - 10, y + 9, arrowColor);
            else
                icon(guiGraphics, "expanded", 6, 3, x + w - 10, y + 9, arrowColor);

            //description
            if (description != null && !collapsed)
                ScreenUtils.text(guiGraphics, font, description, x + 8, y + 16, TEXT_DIM, false, w - 16);
        }
    }

    public class ButtonRow
    {
        public final ConfigButton button;
        public final Component text;
        public boolean visible;
        public int top;

        //screen position, set while rendering
        public int x;
        public int y;
        public int w;

        public ButtonRow(ConfigButton button)
        {
            this.button = button;
            text = keyOrText(button.text);
        }

        public boolean matches(String query)
        {
            return text.getString().toLowerCase(Locale.ROOT).contains(query);
        }

        public boolean over(double mouseX, double mouseY)
        {
            return inside(mouseX, mouseY, x, y + 2, w, 18);
        }

        public void render(GuiGraphicsExtractor guiGraphics, boolean hovered)
        {
            rect(guiGraphics, x, y + 2, w, 18, hovered ? FIELD_HOVER : FIELD);
            ScreenUtils.centeredText(guiGraphics, font, text, x + w / 2, y + 7, hovered ? accent : TEXT, false);
        }
    }

    public abstract class Row
    {
        public final ModConfigSpec.ConfigValue<Object> value;
        public final ModConfigSpec.ValueSpec vs;
        public final String key;
        public final Component name;
        public final Component label;
        public final String searchText;
        public final List<Component> tooltip = new ArrayList<>();
        public Component unit;
        public Object pending;
        public ModConfig config;
        public boolean locked;
        public boolean visible;
        public float hover;
        public int top;

        //screen position, set while rendering
        public int x;
        public int y;
        public int w;
        public int h = 22;
        public int wx;
        public int ww;

        @SuppressWarnings("unchecked")
        public Row(ModConfigSpec.ConfigValue<?> cv, ModConfigSpec.ValueSpec vs)
        {
            value = (ModConfigSpec.ConfigValue<Object>) cv;
            this.vs = vs;
            pending = value.getRaw();

            String path = cv.getPath().get(cv.getPath().size() - 1);
            key = key(vs.getTranslationKey(), path);
            name = label(key, path);
            if (ConfigOptIn.UNIT.containsKey(cv))
                unit = keyOrText(ConfigOptIn.UNIT.get(cv));

            Component restartLabel = name.copy().append(Component.literal(" *").withStyle(o -> o.withColor(0xFFE0A040)));
            label = vs.restartType() == ModConfigSpec.RestartType.NONE ? name : restartLabel;
            searchText = (name.getString() + " " + String.join(".", cv.getPath())).toLowerCase(Locale.ROOT);

            //tooltip
            tooltip.add(name);
            for (String line : comment(key, vs.getComment()))
                tooltip.add(Component.literal(line).withStyle(ChatFormatting.GRAY));
            if (!ConfigOptOut.NO_DEFAULT_TOOLTIP.contains(cv))
                tooltip.add(Component.translatable("wdutils.config.default", valueText(value.getDefault())).withStyle(ChatFormatting.DARK_GRAY));
            if (vs.restartType() == ModConfigSpec.RestartType.WORLD)
                tooltip.add(Component.translatable("wdutils.config.restart").withStyle(ChatFormatting.GOLD));
            if (vs.restartType() == ModConfigSpec.RestartType.GAME)
                tooltip.add(Component.translatable("wdutils.config.game_restart").withStyle(ChatFormatting.GOLD));
        }

        public boolean changed()
        {
            return !pending.equals(value.getRaw());
        }

        public int height()
        {
            return 22;
        }

        //enums translate with key.constant
        public Component valueText(Object o)
        {
            if (o instanceof Enum<?> e)
                return label(key + "." + e.name().toLowerCase(Locale.ROOT), e.name());
            return Component.literal(String.valueOf(o));
        }

        public int unitW()
        {
            if (unit == null) return 0;
            return font.width(unit) + 4;
        }

        //option this one needs, null if it isn't on the screen
        public Row required()
        {
            for (Row row : rows)
                if (row.value.equals(ConfigOptIn.REQUIRES.get(value))) return row;
            return null;
        }

        public boolean disabled()
        {
            if (!ConfigOptIn.REQUIRES.containsKey(value)) return false;
            if (!getPending(ConfigOptIn.REQUIRES.get(value))) return true;

            Row required = required();
            return required != null && required.disabled();
        }

        public Object parseSingle(String text, Object type)
        {
            try
            {
                if (type instanceof Integer) return Integer.parseInt(text.trim());
                if (type instanceof Long) return Long.parseLong(text.trim());
                if (type instanceof Double) return Double.parseDouble(text.trim());
            }
            catch (NumberFormatException e)
            {
                return null;
            }
            return text;
        }

        public boolean isDefault()
        {
            return pending.equals(value.getDefault());
        }

        public boolean matches(String query)
        {
            return searchText.contains(query);
        }

        public void set(Object o)
        {
            pending = o;
        }

        public void unfocused()
        {
        }

        public boolean click(double mouseX, double mouseY, MouseButtonEvent event)
        {
            return false;
        }

        public void rightClick(double mouseX, double mouseY)
        {
        }

        public void drag(double mouseX)
        {
        }

        public boolean keyPressed(KeyEvent event)
        {
            return false;
        }

        public abstract void renderWidget(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY);

        public void render(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY, boolean hovered)
        {
            //locked rows follow the synced value
            if (locked && changed())
                set(value.getRaw());
            boolean disabled = disabled();
            boolean off = locked || disabled;

            //hover background
            rect(guiGraphics, x, y, w, h, ARGB.srgbLerp(hover, 0x00FFFFFF, 0x0CFFFFFF));

            //changed marker
            if (changed())
                ScreenUtils.fill(guiGraphics, x, y + 5, 2, h - 10, accent);

            //label
            ScreenUtils.text(guiGraphics, font, label, x + 8, y + 7, off ? TEXT_DIM : TEXT, false, wx - x - 16);

            //value widget
            renderWidget(guiGraphics, mouseX, mouseY);

            //greyed out when locked or disabled
            if (off)
                rect(guiGraphics, wx, y + 3, ww, 16, 0xB00A0B0E);
            if (off && h > 22)
                rect(guiGraphics, x + 8, y + 22, w - 30, h - 24, 0xB00A0B0E);

            //reset button
            boolean resetHovered = hovered && !off && !isDefault() && inside(mouseX, mouseY, x + w - 18, y + 3, 16, 16);
            int resetColor = TEXT_DIM;
            if (isDefault() || off)
                resetColor = LINE;
            else if (resetHovered)
                resetColor = accent;
            if (resetHovered)
                rect(guiGraphics, x + w - 18, y + 3, 16, 16, FIELD_HOVER);
            icon(guiGraphics, "reset", 6, 6, x + w - 10, y + 11, resetColor);

            //tooltips
            if (hovered && mouseY < y + 22 && (mouseX < wx || off))
            {
                List<Component> lines = new ArrayList<>(tooltip);
                if (disabled && required() != null)
                    lines.add(Component.translatable("wdutils.config.requires", required().name).withStyle(ChatFormatting.RED));
                ScreenUtils.Tooltip.set(lines);
            }
            if (resetHovered)
                ScreenUtils.Tooltip.set(Component.translatable("wdutils.config.reset"));
        }

        //text box with a flat background
        public void field(GuiGraphicsExtractor guiGraphics, EditBox box, boolean invalid, int fx, int fy, int fw, int mouseX, int mouseY)
        {
            int color = FIELD;
            if (box == focused || inside(mouseX, mouseY, fx, fy, fw, 16))
                color = FIELD_HOVER;
            rect(guiGraphics, fx, fy, fw, 16, color);

            //underline
            if (invalid)
                ScreenUtils.fill(guiGraphics, fx + 1, fy + 15, fw - 2, 1, ERROR);
            else if (box == focused)
                ScreenUtils.fill(guiGraphics, fx + 1, fy + 15, fw - 2, 1, accent);

            box.setX(fx + 5);
            box.setY(fy + 4);
            box.setWidth(fw - 10 - unitW());

            //unit
            if (unit != null)
                ScreenUtils.text(guiGraphics, font, unit, fx + fw - 5 - font.width(unit), fy + 4, TEXT_DIM, false);

            //unfocused boxes show the start of the text
            if (box != focused)
            {
                box.setCursorPosition(0);
                box.setHighlightPos(0);
            }

            //text color, default values in dark gray
            int textColor = TEXT;
            if (invalid)
                textColor = ERROR;
            else if (box != focused && isDefault())
                textColor = 0xFF6A6F7A;
            box.setTextColor(textColor);

            box.extractRenderState(guiGraphics);
        }
    }

    public class ToggleRow extends Row
    {
        public float knob;

        public ToggleRow(ModConfigSpec.ConfigValue<?> cv, ModConfigSpec.ValueSpec vs)
        {
            super(cv, vs);
            if (Boolean.TRUE.equals(pending))
                knob = 1;
        }

        @Override
        public void renderWidget(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
        {
            boolean on = Boolean.TRUE.equals(pending);
            knob = Mth.lerp(Math.min(1, dt * 16), knob, on ? 1 : 0);
            int sx = wx + ww - 26;

            //track
            rect(guiGraphics, sx, y + 5, 26, 12, ARGB.srgbLerp(knob, 0xFF3A3D46, accent));

            //knob
            rect(guiGraphics, sx + 2 + Math.round(knob * 14), y + 7, 8, 8, 0xFFFFFFFF);

            //state
            Component state = on ? CommonComponents.OPTION_ON : CommonComponents.OPTION_OFF;
            ScreenUtils.text(guiGraphics, font, state, sx - 6 - font.width(state), y + 7, TEXT_DIM, false);
        }

        @Override
        public boolean click(double mouseX, double mouseY, MouseButtonEvent event)
        {
            set(!Boolean.TRUE.equals(pending));
            playClick();
            return true;
        }
    }

    public class EnumRow extends Row
    {
        public final List<Enum<?>> allowed;

        public EnumRow(ModConfigSpec.ConfigValue<?> cv, ModConfigSpec.ValueSpec vs)
        {
            super(cv, vs);
            Enum<?>[] constants = ((Enum<?>) pending).getDeclaringClass().getEnumConstants();
            allowed = Arrays.stream(constants).filter(vs::test).toList();
        }

        @Override
        public void renderWidget(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
        {
            boolean hovered = inside(mouseX, mouseY, wx, y + 3, ww, 16);
            boolean left = mouseX < wx + ww / 2;

            //pill
            rect(guiGraphics, wx, y + 3, ww, 16, hovered ? FIELD_HOVER : FIELD);

            //arrows
            icon(guiGraphics, "left", 3, 5, wx + 8, y + 11, hovered && left ? accent : TEXT_DIM);
            icon(guiGraphics, "right", 3, 5, wx + ww - 8, y + 11, hovered && !left ? accent : TEXT_DIM);

            //value
            ScreenUtils.centeredText(guiGraphics, font, valueText(pending), wx + ww / 2, y + 7, TEXT, false);
        }

        @Override
        public boolean click(double mouseX, double mouseY, MouseButtonEvent event)
        {
            if (!inside(mouseX, mouseY, wx, y + 3, ww, 16)) return false;

            int i = allowed.indexOf(pending) + 1;
            if (mouseX < wx + ww / 2)
                i = allowed.indexOf(pending) - 1;
            set(allowed.get(Math.floorMod(i, allowed.size())));
            playClick();
            return true;
        }
    }

    public class TextRow extends Row
    {
        public final EditBox box;
        public boolean invalid;

        public TextRow(ModConfigSpec.ConfigValue<?> cv, ModConfigSpec.ValueSpec vs)
        {
            super(cv, vs);
            box = new EditBox(font, 0, 0, 0, 10, label);
            box.setBordered(false);
            box.setMaxLength(2000);
            box.setValue(String.valueOf(pending));
            box.setResponder(this::typed);
        }

        public void typed(String text)
        {
            Object parsed = parse(text);
            invalid = parsed == null || !vs.test(parsed);
            if (!invalid)
                pending = parsed;
        }

        public Object parse(String text)
        {
            return parseSingle(text, value.getDefault());
        }

        public boolean overBox(double mouseX, double mouseY)
        {
            return inside(mouseX, mouseY, box.getX() - 5, y + 3, box.getWidth() + 10 + unitW(), 16);
        }

        @Override
        public void set(Object o)
        {
            box.setValue(String.valueOf(o));
        }

        @Override
        public void unfocused()
        {
            if (invalid && box != focused)
                box.setValue(String.valueOf(pending));
        }

        @Override
        public void renderWidget(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
        {
            field(guiGraphics, box, invalid, wx, y + 3, ww, mouseX, mouseY);
        }

        @Override
        public boolean click(double mouseX, double mouseY, MouseButtonEvent event)
        {
            if (!overBox(mouseX, mouseY)) return false;

            focus(box);
            box.mouseClicked(event, false);
            return true;
        }

        //clears the box
        @Override
        public void rightClick(double mouseX, double mouseY)
        {
            if (!overBox(mouseX, mouseY)) return;

            focus(box);
            box.setValue("");
        }
    }

    public class SliderRow extends TextRow
    {
        public final double min;
        public final double max;
        public final double step;
        public float shown;
        public int trackX;
        public int trackW;

        public SliderRow(ModConfigSpec.ConfigValue<?> cv, ModConfigSpec.ValueSpec vs, double min, double max)
        {
            super(cv, vs);
            this.min = min;
            this.max = max;

            //finer steps for small double ranges
            double s = 1;
            if (pending instanceof Double && max - min <= 10)
                s = 0.01;
            else if (pending instanceof Double && max - min <= 100)
                s = 0.1;
            step = ConfigOptIn.STEP.getOrDefault(cv, s);

            shown = progress();
        }

        public float progress()
        {
            if (max <= min) return 0;
            return (float) Math.clamp((((Number) pending).doubleValue() - min) / (max - min), 0, 1);
        }

        @Override
        public void renderWidget(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
        {
            trackX = wx + 4;
            trackW = ww - 60 - unitW();
            shown = Mth.lerp(Math.min(1, dt * 20), shown, progress());
            boolean hovered = this == dragging || inside(mouseX, mouseY, trackX - 4, y + 3, trackW + 8, 16);

            //track
            rect(guiGraphics, trackX, y + 10, trackW, 3, LINE);
            ScreenUtils.fill(guiGraphics, trackX, y + 10, Math.round(trackW * shown), 3, accent);

            //knob
            rect(guiGraphics, trackX + Math.round(trackW * shown) - 3, y + 6, 6, 11, hovered ? 0xFFFFFFFF : 0xFFD0D3DA);

            //number box
            field(guiGraphics, box, invalid, wx + ww - 48 - unitW(), y + 3, 48 + unitW(), mouseX, mouseY);
        }

        @Override
        public boolean click(double mouseX, double mouseY, MouseButtonEvent event)
        {
            if (inside(mouseX, mouseY, trackX - 4, y + 3, trackW + 8, 16))
            {
                dragging = this;
                drag(mouseX);
                return true;
            }
            return super.click(mouseX, mouseY, event);
        }

        @Override
        public void drag(double mouseX)
        {
            double t = Math.clamp((mouseX - trackX) / trackW, 0, 1);
            double v = Math.clamp(Math.round((min + t * (max - min)) / step) * step, min, max);

            int decimals = Math.max(2, BigDecimal.valueOf(step).scale());

            //ints and longs drop the decimals
            if (pending instanceof Double)
                box.setValue(BigDecimal.valueOf(v).setScale(decimals, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString());
            else
                box.setValue(String.valueOf(Math.round(v)));
        }
    }

    public class ColorRow extends TextRow
    {
        public final boolean alpha;
        public float hue;
        public float saturation;
        public float brightness;
        public int opacity;
        public boolean draggingSquare;
        public boolean draggingHue;
        public boolean draggingAlpha;

        //picker position, set while rendering
        public int px;
        public int py;

        public ColorRow(ModConfigSpec.ConfigValue<?> cv, ModConfigSpec.ValueSpec vs, boolean alpha)
        {
            super(cv, vs);
            this.alpha = alpha;
            fromColor(ConfigColor.parse((String) pending));
        }

        public void fromColor(int argb)
        {
            float[] hsb = Color.RGBtoHSB((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, null);
            hue = hsb[0];
            saturation = hsb[1];
            brightness = hsb[2];
            opacity = (argb >>> 24) & 0xFF;
        }

        public int color()
        {
            return (opacity << 24) | (Mth.hsvToRgb(hue, saturation, brightness) & 0xFFFFFF);
        }

        //writes the picked color into the text box
        public void apply()
        {
            box.setValue(ConfigColor.toHex(color(), alpha));
        }

        @Override
        public void typed(String text)
        {
            super.typed(text);

            //typing a hex moves the picker
            if (!invalid && box == focused)
                fromColor(ConfigColor.parse((String) pending));
        }

        @Override
        public void set(Object o)
        {
            super.set(o);
            fromColor(ConfigColor.parse((String) pending));
        }

        @Override
        public void renderWidget(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
        {
            //swatch
            boolean hovered = picker == this || inside(mouseX, mouseY, wx, y + 3, 16, 16);
            swatch(guiGraphics, wx, y + 3, 16, ConfigColor.parse((String) pending));
            ScreenUtils.outline(guiGraphics, wx, y + 3, 16, 16, hovered ? TEXT : LINE);

            //hex box
            field(guiGraphics, box, invalid, wx + 20, y + 3, ww - 20, mouseX, mouseY);
        }

        @Override
        public boolean click(double mouseX, double mouseY, MouseButtonEvent event)
        {
            if (inside(mouseX, mouseY, wx, y + 3, 16, 16))
            {
                picker = this;
                playClick();
                return true;
            }
            return super.click(mouseX, mouseY, event);
        }

        public void swatch(GuiGraphicsExtractor guiGraphics, int x, int y, int size, int argb)
        {
            //checkerboard behind see-through colors
            if (alpha)
                checker(guiGraphics, x, y, size, size);
            ScreenUtils.fill(guiGraphics, x, y, size, size, argb);
        }

        public void checker(GuiGraphicsExtractor guiGraphics, int x, int y, int w, int h)
        {
            for (int cx = 0; cx < w; cx += 4)
                for (int cy = 0; cy < h; cy += 4)
                    ScreenUtils.fill(guiGraphics, x + cx, y + cy, Math.min(4, w - cx), Math.min(4, h - cy), (cx + cy) % 8 == 0 ? 0xFFC0C0C0 : 0xFF808080);
        }

        public int pickerW()
        {
            if (alpha)
                return 6 + 96 + 6 + 10 + 6 + 10 + 6;
            return 6 + 96 + 6 + 10 + 6;
        }

        public boolean overPicker(double mouseX, double mouseY)
        {
            return inside(mouseX, mouseY, px, py, pickerW(), 126);
        }

        public void renderPicker(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
        {
            //below the swatch, above it when there is no room
            px = Math.clamp(wx, contentX + 4, contentX + contentW - pickerW() - 4);
            py = y + 22;
            if (py + 126 > contentY + contentH)
                py = y - 126;

            int sx = px + 6;
            int sy = py + 6;
            int hx = sx + 102;
            int ax = hx + 16;

            //background
            rect(guiGraphics, px - 1, py - 1, pickerW() + 2, 128, 0x80000000);
            rect(guiGraphics, px, py, pickerW(), 126, 0xF60D0E11);
            ScreenUtils.outline(guiGraphics, px, py, pickerW(), 126, LINE);

            //saturation and brightness square, one column per pixel
            for (int i = 0; i < 96; i++)
            {
                int top = 0xFF000000 | Mth.hsvToRgb(hue, i / 95f, 1);
                ScreenUtils.fillGradient(guiGraphics, sx + i, sy, 1, 96, top, top, 0xFF000000, 0xFF000000);
            }
            int markX = sx + Math.round(saturation * 95);
            int markY = sy + Math.round((1 - brightness) * 95);
            ScreenUtils.outline(guiGraphics, markX - 2, markY - 2, 5, 5, 0xFFFFFFFF);

            //hue bar
            for (int i = 0; i < 96; i++)
                ScreenUtils.fill(guiGraphics, hx, sy + i, 10, 1, 0xFF000000 | Mth.hsvToRgb(i / 96f, 1, 1));
            ScreenUtils.outline(guiGraphics, hx - 1, sy + Math.round(hue * 95) - 1, 12, 3, 0xFFFFFFFF);

            //alpha bar
            if (alpha)
            {
                int opaque = color() | 0xFF000000;
                checker(guiGraphics, ax, sy, 10, 96);
                ScreenUtils.fillGradient(guiGraphics, ax, sy, 10, 96, opaque, opaque, opaque & 0xFFFFFF, opaque & 0xFFFFFF);
                ScreenUtils.outline(guiGraphics, ax - 1, sy + Math.round((1 - opacity / 255f) * 95) - 1, 12, 3, 0xFFFFFFFF);
            }

            //presets
            for (int i = 0; i < PRESETS.length; i++)
            {
                int bx = sx + i * 14;
                ScreenUtils.fill(guiGraphics, bx, sy + 102, 12, 12, PRESETS[i]);
                if (inside(mouseX, mouseY, bx, sy + 102, 12, 12))
                    ScreenUtils.outline(guiGraphics, bx - 1, sy + 101, 14, 14, 0xFFFFFFFF);
            }
        }

        public boolean clickPicker(double mouseX, double mouseY)
        {
            if (!overPicker(mouseX, mouseY)) return false;

            int sx = px + 6;
            int sy = py + 6;

            //square, hue and alpha start dragging
            draggingSquare = inside(mouseX, mouseY, sx, sy, 96, 96);
            draggingHue = inside(mouseX, mouseY, sx + 102, sy, 10, 96);
            draggingAlpha = alpha && inside(mouseX, mouseY, sx + 118, sy, 10, 96);
            dragPicker(mouseX, mouseY);

            //presets keep the current opacity
            for (int i = 0; i < PRESETS.length; i++)
            {
                if (inside(mouseX, mouseY, sx + i * 14, sy + 102, 12, 12))
                {
                    int keep = opacity;
                    fromColor(PRESETS[i]);
                    opacity = keep;
                    apply();
                    playClick();
                }
            }
            return true;
        }

        public boolean dragPicker(double mouseX, double mouseY)
        {
            int sx = px + 6;
            int sy = py + 6;
            float t = (float) Math.clamp((mouseY - sy) / 95, 0, 1);

            if (draggingSquare)
            {
                saturation = (float) Math.clamp((mouseX - sx) / 95, 0, 1);
                brightness = 1 - t;
            }
            else if (draggingHue)
                hue = t;
            else if (draggingAlpha)
                opacity = Math.round((1 - t) * 255);
            else
                return false;

            apply();
            return true;
        }

        public void releasePicker()
        {
            draggingSquare = false;
            draggingHue = false;
            draggingAlpha = false;
        }
    }

    public class EntryRow extends TextRow
    {
        public final Registry<?> registry;
        public ItemStack stack = ItemStack.EMPTY;
        public String suggestion;

        public EntryRow(ModConfigSpec.ConfigValue<?> cv, ModConfigSpec.ValueSpec vs, Registry<?> registry)
        {
            super(cv, vs);
            this.registry = registry;
            typed(box.getValue());
        }

        @Override
        public Object parse(String text)
        {
            return parseEntry(registry, text);
        }

        @Override
        public void typed(String text)
        {
            super.typed(text);
            if (hasIcon(registry))
                stack = new MaybeStack(Identifier.parse((String) pending)).toStack();

            suggestion = suggest(registry, text);
            box.setSuggestion(suggestion == null || box != focused ? null : suggestion.substring(text.trim().length()));
        }

        @Override
        public void unfocused()
        {
            super.unfocused();
            if (box != focused)
                box.setSuggestion(null);
        }

        //tab fills in the suggestion
        @Override
        public boolean keyPressed(KeyEvent event)
        {
            if (box != focused) return false;
            if (!event.isCycleFocus()) return false;
            if (suggestion == null) return false;

            box.setValue(suggestion);
            box.moveCursorToEnd(false);
            return true;
        }

        @Override
        public void renderWidget(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
        {
            if (!hasIcon(registry))
            {
                super.renderWidget(guiGraphics, mouseX, mouseY);
                return;
            }

            //icon
            rect(guiGraphics, wx, y + 3, 16, 16, FIELD);
            ScreenUtils.item(guiGraphics, stack, wx, y + 3);

            //id box
            field(guiGraphics, box, invalid, wx + 20, y + 3, ww - 20, mouseX, mouseY);
        }
    }

    public class ListRow extends Row
    {
        public final Registry<?> registry;
        public final List<ListEntry> entries = new ArrayList<>();
        public boolean expanded;
        public int addY;

        public ListRow(ModConfigSpec.ConfigValue<?> cv, ModConfigSpec.ValueSpec vs, Registry<?> registry)
        {
            super(cv, vs);
            this.registry = registry;
            set(pending);
        }

        @Override
        public int height()
        {
            if (!expanded) return 22;
            return 22 + entries.size() * 18 + 20;
        }

        @Override
        public void set(Object o)
        {
            pending = o;
            entries.clear();
            for (Object element : (List<?>) o)
                entries.add(new ListEntry(this, element));
        }

        public List<Object> values()
        {
            List<Object> list = new ArrayList<>();
            for (ListEntry entry : entries)
                if (entry.value != null)
                    list.add(entry.value);
            return list;
        }

        public Object parse(String text)
        {
            if (text.isBlank()) return null;
            if (registry != null) return parseEntry(registry, text);

            //same type as the other elements
            Object type = "";
            if (!((List<?>) pending).isEmpty())
                type = ((List<?>) pending).get(0);
            if (!((List<?>) value.getDefault()).isEmpty())
                type = ((List<?>) value.getDefault()).get(0);
            return parseSingle(text.trim(), type);
        }

        public void typed(ListEntry entry, String text)
        {
            Object old = entry.value;
            Object parsed = parse(text);
            entry.value = parsed;
            entry.invalid = parsed == null || !vs.test(values());

            //invalid text keeps the last valid value
            if (entry.invalid)
                entry.value = old;
            else
                pending = values();

            if (registry != null)
            {
                entry.suggestion = suggest(registry, text);
                entry.box.setSuggestion(entry.suggestion == null || entry.box != focused ? null : entry.suggestion.substring(text.trim().length()));
            }
        }

        public void remove(ListEntry entry)
        {
            Object old = entry.value;
            entry.value = null;

            //lists that can't be shorter keep the entry
            if (!vs.test(values()))
            {
                entry.value = old;
                return;
            }

            entries.remove(entry);
            pending = values();
            playClick();
        }

        @Override
        public void unfocused()
        {
            //remove new entries left empty
            entries.removeIf(o -> o.value == null && o.box != focused);

            for (ListEntry entry : entries)
            {
                if (entry.box == focused) continue;
                if (entry.invalid)
                    entry.box.setValue(String.valueOf(entry.value));
                entry.box.setSuggestion(null);
            }
        }

        //tab fills in the suggestion
        @Override
        public boolean keyPressed(KeyEvent event)
        {
            if (!event.isCycleFocus()) return false;

            for (ListEntry entry : entries)
            {
                if (entry.box != focused) continue;
                if (entry.suggestion == null) continue;

                entry.box.setValue(entry.suggestion);
                entry.box.moveCursorToEnd(false);
                return true;
            }
            return false;
        }

        @Override
        public void renderWidget(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
        {
            boolean hovered = inside(mouseX, mouseY, wx, y + 3, ww, 16);

            //entry count
            String countKey = "wdutils.config.entries.plural";
            if (entries.size() == 1)
                countKey = "wdutils.config.entries";
            rect(guiGraphics, wx, y + 3, ww, 16, hovered ? FIELD_HOVER : FIELD);
            ScreenUtils.text(guiGraphics, font, Component.translatable(countKey, entries.size()), wx + 5, y + 7, TEXT, false);

            //arrow
            if (expanded)
                icon(guiGraphics, "expanded", 6, 3, wx + ww - 10, y + 11, hovered ? TEXT : TEXT_DIM);
            else
                icon(guiGraphics, "collapsed", 4, 4, wx + ww - 10, y + 11, hovered ? TEXT : TEXT_DIM);

            if (!expanded) return;

            int entryX = x + 16;
            int removeX = wx + ww - 16;
            int entryY = y + 22;
            for (ListEntry entry : entries)
            {
                entry.y = entryY;
                entryY += 18;
                if (entry.y + 16 < contentY) continue;
                if (entry.y > contentY + contentH) continue;

                //icon
                int boxX = entryX;
                if (hasIcon(registry))
                {
                    rect(guiGraphics, entryX, entry.y, 16, 16, FIELD);
                    if (entry.value != null)
                        ScreenUtils.item(guiGraphics, new MaybeStack(Identifier.parse((String) entry.value)).toStack(), entryX, entry.y);
                    boxX = entryX + 20;
                }

                //text box
                field(guiGraphics, entry.box, entry.invalid, boxX, entry.y, removeX - 4 - boxX, mouseX, mouseY);

                //remove button
                boolean removeHovered = inside(mouseX, mouseY, removeX, entry.y, 16, 16);
                rect(guiGraphics, removeX, entry.y, 16, 16, removeHovered ? FIELD_HOVER : FIELD);
                ScreenUtils.centeredText(guiGraphics, font, "x", removeX + 8, entry.y + 4, removeHovered ? ERROR : TEXT_DIM, false);
            }

            //add button
            addY = entryY;
            boolean addHovered = inside(mouseX, mouseY, entryX, addY, wx + ww - entryX, 16);
            rect(guiGraphics, entryX, addY, wx + ww - entryX, 16, addHovered ? FIELD_HOVER : FIELD);
            ScreenUtils.centeredText(guiGraphics, font, Component.translatable("wdutils.config.add_entry"), (entryX + wx + ww) / 2, addY + 4, addHovered ? accent : TEXT_DIM, false);
        }

        public boolean clickHeader(double mouseX, double mouseY)
        {
            if (!inside(mouseX, mouseY, wx, y + 3, ww, 16)) return false;

            expanded = !expanded;
            playClick();
            return true;
        }

        @Override
        public boolean click(double mouseX, double mouseY, MouseButtonEvent event)
        {
            if (!expanded) return false;

            for (ListEntry entry : entries)
            {
                if (inside(mouseX, mouseY, wx + ww - 16, entry.y, 16, 16))
                {
                    remove(entry);
                    return true;
                }
                if (entry.overBox(mouseX, mouseY))
                {
                    focus(entry.box);
                    entry.box.mouseClicked(event, false);
                    return true;
                }
            }

            //add button
            if (inside(mouseX, mouseY, x + 16, addY, wx + ww - x - 16, 16))
            {
                ListEntry entry = new ListEntry(this, null);
                entries.add(entry);
                focus(entry.box);
                playClick();
                return true;
            }
            return false;
        }

        //clears the entry
        @Override
        public void rightClick(double mouseX, double mouseY)
        {
            if (!expanded) return;

            for (ListEntry entry : entries)
            {
                if (entry.overBox(mouseX, mouseY))
                {
                    focus(entry.box);
                    entry.box.setValue("");
                    return;
                }
            }
        }
    }

    public class ListEntry
    {
        public final ListRow row;
        public final EditBox box;
        public Object value;
        public boolean invalid;
        public String suggestion;
        public int y;

        public ListEntry(ListRow row, Object value)
        {
            this.row = row;
            this.value = value;
            box = new EditBox(font, 0, 0, 0, 10, row.label);
            box.setBordered(false);
            box.setMaxLength(2000);
            if (value != null)
                box.setValue(String.valueOf(value));
            box.setResponder(o -> row.typed(this, o));
        }

        public boolean overBox(double mouseX, double mouseY)
        {
            return inside(mouseX, mouseY, box.getX() - 5, y, box.getWidth() + 10 + row.unitW(), 16);
        }
    }

    public class FlatButton
    {
        public Component text;
        public final boolean primary;
        public int x;
        public final int y;
        public int w;
        public final Runnable action;
        public boolean visible = true;

        public FlatButton(Component text, boolean primary, int x, int y, int w, Runnable action)
        {
            this.text = text;
            this.primary = primary;
            this.x = x;
            this.y = y;
            this.w = w;
            this.action = action;
        }

        public void render(GuiGraphicsExtractor guiGraphics, int mouseX, int mouseY)
        {
            if (!visible) return;
            boolean hovered = inside(mouseX, mouseY, x, y, w, 18);

            //background
            int color = hovered ? FIELD_HOVER : FIELD;
            if (primary)
                color = hovered ? ARGB.srgbLerp(0.2f, accent, 0xFFFFFFFF) : accent;
            rect(guiGraphics, x, y, w, 18, color);

            //text
            ScreenUtils.centeredText(guiGraphics, font, text, x + w / 2, y + 5, primary ? 0xFFFFFFFF : TEXT, false);
        }

        public boolean click(double mouseX, double mouseY)
        {
            if (!visible) return false;
            if (!inside(mouseX, mouseY, x, y, w, 18)) return false;

            playClick();
            action.run();
            return true;
        }
    }
}

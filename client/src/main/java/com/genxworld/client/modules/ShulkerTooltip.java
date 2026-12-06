package com.genxworld.client.modules;

import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Shows a picture of what is inside a shulker box when you hover over it. */
public final class ShulkerTooltip extends Module {
    final Setting.Choice when = add(new Setting.Choice("Show preview", 0, "Always", "While holding Shift").help("Show the box's contents all the time, or only while you hold Shift."));
    final Setting.Bool compact = add(new Setting.Bool("Compact", false).help("Groups the same items together and sorts them by amount, instead of showing the exact slots."));
    final Setting.Bool colour = add(new Setting.Bool("Box colour background", true).help("Tints the preview with the colour of the shulker box."));
    final Setting.Bool hideText = add(new Setting.Bool("Hide item list text", true).help("Hides the normal text list of items, since the picture already shows them."));

    public ShulkerTooltip() {
        super("shulker_tooltip", "Shulker Tooltip", Category.UTILITY, "SHK", "See what is inside a shulker box just by hovering over it, shown as a grid of items.", true);
    }

    static boolean active() {
        ShulkerTooltip m = Modules.get(ShulkerTooltip.class);
        if (m == null || !m.isEnabled()) return false;
        return m.when.index() == 0 || Minecraft.getInstance().hasShiftDown();
    }

    public static boolean hideItemList() {
        ShulkerTooltip m = Modules.get(ShulkerTooltip.class);
        return active() && m.hideText.on();
    }

    /** Replaces the tooltip picture of a shulker box (ItemStack hook). */
    public static Optional<TooltipComponent> image(ItemStack st) {
        if (!active() || !(st.getItem() instanceof BlockItem bi) || !(bi.getBlock() instanceof ShulkerBoxBlock box)) return null;
        ItemContainerContents c = st.get(DataComponents.CONTAINER);
        List<ItemStack> items = new ArrayList<>();
        if (c != null) c.itemCopies().forEach(items::add);
        while (items.size() < 27) items.add(ItemStack.EMPTY);
        ShulkerTooltip m = Modules.get(ShulkerTooltip.class);
        if (m.compact.on()) {
            Map<String, ItemStack> merged = new LinkedHashMap<>();
            for (ItemStack it : items) {
                if (it.isEmpty()) continue;
                String key = it.getItem() + "|" + it.getComponentsPatch();
                ItemStack prev = merged.get(key);
                if (prev == null) merged.put(key, it.copy()); else prev.setCount(prev.getCount() + it.getCount());
            }
            items = new ArrayList<>(merged.values());
            items.sort((a, b) -> b.getCount() - a.getCount());
        }
        DyeColor dc = box.getColor();
        int tint = m.colour.on() && dc != null ? dc.getTextureDiffuseColor() : 0x8B5A8B;
        return Optional.of(new Preview(items, tint, m.compact.on()));
    }

    /** Data carried from the item to the tooltip renderer. */
    public record Preview(List<ItemStack> items, int tint, boolean compact) implements TooltipComponent {}

    /** Draws the grid. */
    public static final class Client implements ClientTooltipComponent {
        private final Preview p;
        public Client(Preview p) { this.p = p; }
        private int cols() { return 9; }
        private int rows() { return p.compact() ? Math.max(1, (p.items().size() + 8) / 9) : 3; }
        @Override public int getHeight(Font font) { return p.items().isEmpty() ? 12 : rows() * 18 + 6; }
        @Override public int getWidth(Font font) { return cols() * 18 + 4; }
        @Override public void extractImage(Font font, int x, int y, int w, int h, GuiGraphicsExtractor g) {
            if (p.items().isEmpty()) { g.text(font, "Empty", x + 2, y + 2, 0xFFAAAAAA, true); return; }
            int tint = p.tint() & 0xFFFFFF;
            int bg = 0xC0000000 | darker(tint);
            g.fill(x, y + 1, x + cols() * 18 + 2, y + 1 + rows() * 18 + 2, bg);
            for (int i = 0; i < rows() * cols(); i++) {
                int sx = x + 1 + (i % 9) * 18, sy = y + 2 + (i / 9) * 18;
                g.fill(sx, sy, sx + 18, sy + 1, 0x40000000);
                g.fill(sx + 1, sy + 1, sx + 17, sy + 17, 0x30FFFFFF & 0x30000000 | lighter(tint) & 0xFFFFFF);
                if (i < p.items().size()) {
                    ItemStack st = p.items().get(i);
                    if (!st.isEmpty()) {
                        g.item(st, sx + 1, sy + 1);
                        g.itemDecorations(font, st, sx + 1, sy + 1);
                    }
                }
            }
        }
        private static int darker(int rgb) { return ((rgb >> 16 & 255) * 2 / 5) << 16 | ((rgb >> 8 & 255) * 2 / 5) << 8 | (rgb & 255) * 2 / 5; }
        private static int lighter(int rgb) { return Math.min(255, (rgb >> 16 & 255) + 40) << 16 | Math.min(255, (rgb >> 8 & 255) + 40) << 8 | Math.min(255, (rgb & 255) + 40); }
    }
}

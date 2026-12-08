package dev.fweigel.happyghastutils.client.ui;

import com.mojang.blaze3d.platform.InputConstants;
import dev.fweigel.happyghastutils.client.GhastAutopilot;
import dev.fweigel.happyghastutils.client.compat.MapWaypointService;
import dev.fweigel.happyghastutils.client.compat.WaypointDestination;
import dev.fweigel.mobutils.core.client.ui.ModScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.player.Player;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Autopilot screen: a status line, X/Y/Z fields with a "Here" button, a list of map waypoints
 * (click to pick, double-click to fly) and Navigate/Stop + Back at the bottom.
 */
public class NavigationScreen extends ModScreen {

    private static final int TITLE_Y = 8;
    private static final int STATUS_Y = 22;
    private static final int LABEL_Y = 38;
    private static final int FIELDS_Y = 48;
    private static final int FIELD_H = 20;
    private static final int GAP = 4;
    private static final int HERE_W = 46;
    private static final int HEADER_Y = 76;
    private static final int LIST_Y = 88;
    private static final int FOOTER = 34;
    private static final int ROW_H = 20;
    private static final int MAX_ROW_WIDTH = 300;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFA8A8A8;
    private static final int DARK = 0xFF6E6E6E;
    private static final int YELLOW = 0xFFFFFF55;
    private static final int RED = 0xFFFF6B6B;

    private EditBox xField;
    private EditBox yField;
    private EditBox zField;
    private Button goButton;
    private WaypointList list;

    private List<WaypointDestination> waypoints = List.of();
    private @Nullable WaypointDestination selected;
    private String currentDim = "";
    private int rowWidth;
    private int left;
    // Set while we fill the fields ourselves, so it doesn't count as the player editing them.
    private boolean fillingFields;

    public NavigationScreen() {
        super(Component.translatable("happyghastutils.nav.title"));
    }

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        rowWidth = Math.min(this.width - 24, MAX_ROW_WIDTH);
        left = (this.width - rowWidth) / 2;
        currentDim = mc.level != null ? mc.level.dimension().identifier().toString() : "";

        // Keep typed values when the window is resized; otherwise start at the current target or position.
        String[] start = xField != null
                ? new String[]{xField.getValue(), yField.getValue(), zField.getValue()}
                : startValues(mc);

        int fieldW = (rowWidth - HERE_W - GAP * 3) / 3;
        xField = coordField(left, fieldW, "X", start[0]);
        yField = coordField(left + fieldW + GAP, fieldW, "Y", start[1]);
        zField = coordField(left + (fieldW + GAP) * 2, fieldW, "Z", start[2]);

        Button here = Button.builder(Component.translatable("happyghastutils.nav.button.here"), b -> fillFromPlayer())
                .bounds(left + rowWidth - HERE_W, FIELDS_Y, HERE_W, FIELD_H).build();
        here.setTooltip(Tooltip.create(Component.translatable("happyghastutils.nav.button.here.tooltip")));
        addRenderableWidget(here);

        waypoints = MapWaypointService.getDestinations(mc);
        list = new WaypointList(mc, this.width, Math.max(ROW_H, this.height - LIST_Y - FOOTER), LIST_Y, rowWidth);
        if (waypoints.isEmpty()) {
            list.add(new MessageRow(Component.translatable("happyghastutils.nav.waypoint.none")));
            if (MapWaypointService.describeProviders(mc).isEmpty()) {
                list.add(new MessageRow(Component.translatable("happyghastutils.nav.waypoint.no_mod")));
            }
        } else {
            for (WaypointDestination dest : waypoints) list.add(new WaypointRow(dest));
        }
        addRenderableWidget(list);

        int cx = this.width / 2;
        int footerY = this.height - FOOTER + 7;
        goButton = addRenderableWidget(Button.builder(Component.empty(), b -> onGo())
                .bounds(cx - HALF_BUTTON_WIDTH - 4, footerY, HALF_BUTTON_WIDTH, BUTTON_HEIGHT).build());
        addRenderableWidget(Button.builder(Component.translatable("happyghastutils.nav.button.back"),
                        b -> mc.setScreenAndShow(new HappyGhastScreen()))
                .bounds(cx + 4, footerY, HALF_BUTTON_WIDTH, BUTTON_HEIGHT).build());

        updateState();
    }

    private EditBox coordField(int x, int w, String axis, String value) {
        EditBox box = new EditBox(this.font, x, FIELDS_Y, w, FIELD_H, Component.literal(axis));
        box.setMaxLength(9);
        box.setHint(Component.literal(axis).withStyle(ChatFormatting.DARK_GRAY));
        box.setValue(value);
        box.setResponder(s -> onFieldsEdited());
        addRenderableWidget(box);
        return box;
    }

    private static String[] startValues(Minecraft mc) {
        if (GhastAutopilot.isActive()) {
            return new String[]{
                    String.valueOf(Mth.floor(GhastAutopilot.getTargetX())),
                    String.valueOf(Mth.floor(GhastAutopilot.getTargetY())),
                    String.valueOf(Mth.floor(GhastAutopilot.getTargetZ()))};
        }
        Player p = mc.player;
        if (p == null) return new String[]{"0", "0", "0"};
        return new String[]{
                String.valueOf(p.getBlockX()), String.valueOf(p.getBlockY()), String.valueOf(p.getBlockZ())};
    }

    private void fillFromPlayer() {
        Player p = Minecraft.getInstance().player;
        if (p != null) setFields(p.getBlockX(), p.getBlockY(), p.getBlockZ());
        selected = null;
    }

    private void select(WaypointDestination dest) {
        setFields(dest.x(), dest.y(), dest.z());
        selected = dest;
    }

    private void setFields(int x, int y, int z) {
        fillingFields = true;
        xField.setValue(String.valueOf(x));
        yField.setValue(String.valueOf(y));
        zField.setValue(String.valueOf(z));
        fillingFields = false;
        updateState();
    }

    private void onFieldsEdited() {
        if (!fillingFields) selected = null;
    }

    private void onGo() {
        if (GhastAutopilot.isActive()) {
            GhastAutopilot.cancel();
            updateState();
            return;
        }
        Integer x = parse(xField), y = parse(yField), z = parse(zField);
        Entity ghast = ridingGhast();
        if (x == null || y == null || z == null || ghast == null) return;
        GhastAutopilot.start(x, y, z, ghast);
        onClose();
    }

    private void flyTo(WaypointDestination dest) {
        select(dest);
        if (!GhastAutopilot.isActive() && ridingGhast() != null) onGo();
    }

    private static @Nullable Entity ridingGhast() {
        Player p = Minecraft.getInstance().player;
        return p != null && p.getVehicle() instanceof HappyGhast ghast ? ghast : null;
    }

    private static @Nullable Integer parse(EditBox box) {
        try {
            return Integer.parseInt(box.getValue());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private boolean isOtherDimension(WaypointDestination dest) {
        return !dest.dimension().isEmpty() && !currentDim.isEmpty() && !dest.dimension().equals(currentDim);
    }

    @Override
    public void tick() {
        super.tick();
        updateState();
    }

    private void updateState() {
        if (goButton == null) return;
        if (GhastAutopilot.isActive()) {
            goButton.setMessage(Component.translatable("happyghastutils.nav.button.stop"));
            goButton.active = true;
            goButton.setTooltip(null);
            return;
        }
        goButton.setMessage(Component.translatable("happyghastutils.nav.button.navigate"));
        boolean riding = ridingGhast() != null;
        boolean valid = parse(xField) != null && parse(yField) != null && parse(zField) != null;
        goButton.active = riding && valid;
        String why = !riding ? "happyghastutils.nav.button.navigate.not_riding"
                : !valid ? "happyghastutils.nav.button.navigate.invalid" : null;
        goButton.setTooltip(why != null ? Tooltip.create(Component.translatable(why)) : null);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int cx = this.width / 2;
        g.centeredText(this.font, this.title, cx, TITLE_Y, WHITE);
        g.centeredText(this.font, statusText(), cx, STATUS_Y, statusColor());

        g.text(this.font, "X", xField.getX(), LABEL_Y, GRAY, false);
        g.text(this.font, "Y", yField.getX(), LABEL_Y, GRAY, false);
        g.text(this.font, "Z", zField.getX(), LABEL_Y, GRAY, false);

        // "Waypoints  3" with a thin line, like the section headers in SoundUtils.
        Component header = Component.translatable("happyghastutils.nav.waypoints").withStyle(ChatFormatting.BOLD);
        g.text(this.font, header, left, HEADER_Y, WHITE, false);
        int tx = left + this.font.width(header) + 4;
        String count = String.valueOf(waypoints.size());
        g.text(this.font, count, tx, HEADER_Y, DARK, false);
        int lineX = tx + this.font.width(count) + 6;
        g.fill(lineX, HEADER_Y + 4, left + rowWidth, HEADER_Y + 5, 0x40FFFFFF);
    }

    private Component statusText() {
        Entity ghast = ridingGhast();
        if (GhastAutopilot.isActive()) {
            String remaining = ghast != null ? String.valueOf(Math.round(GhastAutopilot.getRemainingDistance(ghast))) : "?";
            return Component.translatable("happyghastutils.nav.status.flying",
                    Mth.floor(GhastAutopilot.getTargetX()), Mth.floor(GhastAutopilot.getTargetY()),
                    Mth.floor(GhastAutopilot.getTargetZ()), remaining);
        }
        if (ghast == null) return Component.translatable("happyghastutils.nav.status.not_riding");
        if (selected != null) return Component.translatable("happyghastutils.nav.status.selected", selected.name());
        return Component.translatable("happyghastutils.nav.status.idle");
    }

    private int statusColor() {
        if (GhastAutopilot.isActive()) return YELLOW;
        return ridingGhast() == null ? RED : GRAY;
    }

    private String ellipsize(String s, int maxWidth) {
        if (maxWidth <= 0) return "";
        if (this.font.width(s) <= maxWidth) return s;
        String dots = "...";
        return this.font.plainSubstrByWidth(s, Math.max(0, maxWidth - this.font.width(dots))) + dots;
    }

    private static String distanceTo(WaypointDestination dest) {
        Player p = Minecraft.getInstance().player;
        if (p == null) return "";
        double dx = dest.x() + 0.5 - p.getX(), dy = dest.y() - p.getY(), dz = dest.z() + 0.5 - p.getZ();
        long blocks = Math.round(Math.sqrt(dx * dx + dy * dy + dz * dz));
        return Component.translatable("happyghastutils.nav.waypoint.distance", blocks).getString();
    }

    static final class WaypointList extends ContainerObjectSelectionList<Row> {
        private final int rowWidth;

        WaypointList(Minecraft mc, int width, int height, int y, int rowWidth) {
            super(mc, width, height, y, ROW_H);
            this.rowWidth = rowWidth;
            this.centerListVertically = false;
        }

        void add(Row row) {
            addEntry(row, ROW_H);
        }

        @Override
        public int getRowWidth() {
            return rowWidth;
        }
    }

    abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
        @Override public List<? extends GuiEventListener> children() { return List.of(); }
        @Override public List<? extends NarratableEntry> narratables() { return List.of(); }
    }

    final class MessageRow extends Row {
        private final Component text;

        MessageRow(Component text) {
            this.text = text;
        }

        @Override
        public void extractContent(GuiGraphicsExtractor g, boolean hovered) {
            g.centeredText(font, text, getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, GRAY);
        }
    }

    /** Name on the left, then coordinates and distance on the right. Other dimensions are grayed out. */
    final class WaypointRow extends Row {
        private final WaypointDestination dest;
        private final boolean otherDim;

        WaypointRow(WaypointDestination dest) {
            this.dest = dest;
            this.otherDim = isOtherDimension(dest);
        }

        @Override
        public void extractContent(GuiGraphicsExtractor g, boolean hovered) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean isSelected = dest.equals(selected);
            if (isSelected) {
                g.fill(x - 2, y, x + w + 2, y + h, 0x30FFFFFF);
                g.fill(x - 2, y, x - 1, y + h, YELLOW);
            } else if (hovered) {
                g.fill(x - 2, y, x + w + 2, y + h, 0x18FFFFFF);
            }

            int textY = y + (h - 8) / 2;
            String right = otherDim ? Component.translatable("happyghastutils.nav.waypoint.other_dim").getString()
                    : distanceTo(dest);
            int rightW = font.width(right);
            g.text(font, right, x + w - 4 - rightW, textY, DARK, false);

            String coords = dest.x() + ", " + dest.y() + ", " + dest.z();
            int coordsW = font.width(coords);
            int coordsX = x + w - 4 - rightW - 10 - coordsW;
            int nameMax = coordsX - 8 - (x + 4);
            boolean showCoords = nameMax > 60;
            if (!showCoords) nameMax = x + w - 4 - rightW - 8 - (x + 4);
            if (showCoords) g.text(font, coords, coordsX, textY, otherDim ? DARK : GRAY, false);

            int nameColor = otherDim ? DARK : isSelected ? YELLOW : WHITE;
            g.text(font, ellipsize(dest.name(), nameMax), x + 4, textY, nameColor, false);

            if (hovered) g.setTooltipForNextFrame(font, tooltipLines(), Optional.empty(), g.mouseX(), g.mouseY());
        }

        private List<Component> tooltipLines() {
            List<Component> lines = new ArrayList<>();
            lines.add(Component.literal(dest.name()).withStyle(ChatFormatting.WHITE));
            lines.add(Component.literal(dest.x() + ", " + dest.y() + ", " + dest.z()).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("happyghastutils.nav.waypoint.from", dest.source()).withStyle(ChatFormatting.DARK_GRAY));
            lines.add(Component.translatable(otherDim ? "happyghastutils.nav.waypoint.other_dim.tooltip"
                    : "happyghastutils.nav.waypoint.click").withStyle(ChatFormatting.YELLOW));
            return lines;
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
            if (doubleClick && !otherDim) flyTo(dest);
            else select(dest);
            return true;
        }
    }
}

package autobuy;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

public class ConfigScreen extends Screen {
    private static final int PER_COL = 5;   // rows per column (2 columns = 10 slots)
    private static final int TOP = 52;
    private static final int STEP = 24;
    private static final int COL_W = 186;
    private static final int COL_GAP = 12;

    private final Screen parent;
    private final TextFieldWidget[] nameFields = new TextFieldWidget[AutoBuyClient.SLOTS];
    private final TextFieldWidget[] priceFields = new TextFieldWidget[AutoBuyClient.SLOTS];
    private TextFieldWidget minDelayField, maxDelayField;

    public ConfigScreen(Screen parent) {
        super(Text.literal("Auto Buy"));
        this.parent = parent;
    }

    private Text toggleLabel() {
        return Text.literal("Auto Buy: " + (AutoBuyClient.enabled ? "ON" : "OFF"));
    }

    private Text rowLabel(boolean on) {
        return on ? Text.literal("ON").formatted(Formatting.GREEN)
                  : Text.literal("OFF").formatted(Formatting.RED);
    }

    private int colX(int col) {
        int total = COL_W * 2 + COL_GAP;
        return width / 2 - total / 2 + col * (COL_W + COL_GAP);
    }

    @Override
    protected void init() {
        int cx = width / 2;

        for (int i = 0; i < AutoBuyClient.SLOTS; i++) {
            final int idx = i;
            int x = colX(i / PER_COL);
            int y = TOP + (i % PER_COL) * STEP;

            addDrawableChild(ButtonWidget.builder(rowLabel(AutoBuyClient.on[i]), b -> {
                AutoBuyClient.on[idx] = !AutoBuyClient.on[idx];
                b.setMessage(rowLabel(AutoBuyClient.on[idx]));
            }).dimensions(x, y, 34, 20).build());

            TextFieldWidget nf = new TextFieldWidget(textRenderer, x + 37, y, 88, 20, Text.empty());
            nf.setMaxLength(64);
            nf.setText(AutoBuyClient.filters[i] == null ? "" : AutoBuyClient.filters[i]);
            nameFields[i] = nf;
            addDrawableChild(nf);

            TextFieldWidget pf = new TextFieldWidget(textRenderer, x + 128, y, 58, 20, Text.empty());
            pf.setMaxLength(20);
            pf.setText(String.valueOf((long) AutoBuyClient.maxPrices[i]));
            priceFields[i] = pf;
            addDrawableChild(pf);
        }

        int dy = TOP + PER_COL * STEP + 4;
        minDelayField = new TextFieldWidget(textRenderer, cx - 5, dy, 60, 20, Text.empty());
        minDelayField.setMaxLength(6);
        minDelayField.setText(String.valueOf(AutoBuyClient.delayMin));
        addDrawableChild(minDelayField);
        maxDelayField = new TextFieldWidget(textRenderer, cx + 60, dy, 65, 20, Text.empty());
        maxDelayField.setMaxLength(6);
        maxDelayField.setText(String.valueOf(AutoBuyClient.delayMax));
        addDrawableChild(maxDelayField);

        int by = dy + 26;

        addDrawableChild(ButtonWidget.builder(toggleLabel(), b -> {
            AutoBuyClient.enabled = !AutoBuyClient.enabled;
            b.setMessage(toggleLabel());
        }).dimensions(cx - 100, by, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Save & Close"), b -> {
            apply();
            close();
        }).dimensions(cx - 100, by + 24, 200, 20).build());
    }

    private void apply() {
        for (int i = 0; i < AutoBuyClient.SLOTS; i++) {
            AutoBuyClient.filters[i] = nameFields[i].getText().trim();
            try {
                AutoBuyClient.maxPrices[i] = Double.parseDouble(
                        priceFields[i].getText().replace(",", "").replace("$", "").trim());
            } catch (NumberFormatException ignored) {}
        }
        try { AutoBuyClient.delayMin = Math.max(0, Integer.parseInt(minDelayField.getText().trim())); }
        catch (NumberFormatException ignored) {}
        try { AutoBuyClient.delayMax = Math.max(0, Integer.parseInt(maxDelayField.getText().trim())); }
        catch (NumberFormatException ignored) {}
        AutoBuyClient.save();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        int cx = width / 2;
        ctx.drawCenteredTextWithShadow(textRenderer, "Auto Buy Settings", cx, 14, 0xFFFFFF);
        ctx.drawCenteredTextWithShadow(textRenderer, "Blank name = unused row", cx, 26, 0x888888);
        for (int c = 0; c < 2; c++) {
            int x = colX(c);
            ctx.drawTextWithShadow(textRenderer, "Item name contains", x + 37, 40, 0xAAAAAA);
            ctx.drawTextWithShadow(textRenderer, "Max $", x + 128, 40, 0xAAAAAA);
        }
        int dy = TOP + PER_COL * STEP + 4;
        ctx.drawTextWithShadow(textRenderer, "Delay ms: min / max", cx - 125, dy + 6, 0xAAAAAA);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}

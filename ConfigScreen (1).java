package autobuy;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class ConfigScreen extends Screen {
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

    @Override
    protected void init() {
        int cx = width / 2;
        int top = 52;
        int step = 24;

        for (int i = 0; i < AutoBuyClient.SLOTS; i++) {
            int y = top + i * step;

            TextFieldWidget nf = new TextFieldWidget(textRenderer, cx - 125, y, 155, 20, Text.empty());
            nf.setMaxLength(64);
            nf.setText(AutoBuyClient.filters[i] == null ? "" : AutoBuyClient.filters[i]);
            nameFields[i] = nf;
            addDrawableChild(nf);

            TextFieldWidget pf = new TextFieldWidget(textRenderer, cx + 35, y, 90, 20, Text.empty());
            pf.setMaxLength(20);
            pf.setText(String.valueOf((long) AutoBuyClient.maxPrices[i]));
            priceFields[i] = pf;
            addDrawableChild(pf);
        }

        int dy = top + AutoBuyClient.SLOTS * step + 4;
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
        ctx.drawTextWithShadow(textRenderer, "Item name contains (blank = unused)", cx - 125, 38, 0xAAAAAA);
        ctx.drawTextWithShadow(textRenderer, "Max $", cx + 35, 38, 0xAAAAAA);
        int dy = 52 + AutoBuyClient.SLOTS * 24 + 4;
        ctx.drawTextWithShadow(textRenderer, "Delay ms: min / max", cx - 125, dy + 6, 0xAAAAAA);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}

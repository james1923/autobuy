package autobuy;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public class ConfigScreen extends Screen {
    private final Screen parent;
    private TextFieldWidget priceField, filterField;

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

        priceField = new TextFieldWidget(textRenderer, cx - 100, 60, 200, 20, Text.empty());
        priceField.setMaxLength(20);
        priceField.setText(String.valueOf((long) AutoBuyClient.maxPrice));
        addDrawableChild(priceField);

        filterField = new TextFieldWidget(textRenderer, cx - 100, 105, 200, 20, Text.empty());
        filterField.setMaxLength(64);
        filterField.setText(AutoBuyClient.filter);
        addDrawableChild(filterField);

        addDrawableChild(ButtonWidget.builder(toggleLabel(), b -> {
            AutoBuyClient.enabled = !AutoBuyClient.enabled;
            b.setMessage(toggleLabel());
        }).dimensions(cx - 100, 140, 200, 20).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Save & Close"), b -> {
            apply();
            close();
        }).dimensions(cx - 100, 170, 200, 20).build());
    }

    private void apply() {
        try {
            AutoBuyClient.maxPrice = Double.parseDouble(priceField.getText().replace(",", "").trim());
        } catch (NumberFormatException ignored) {}
        AutoBuyClient.filter = filterField.getText();
        AutoBuyClient.save();
    }

    @Override
    public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawCenteredTextWithShadow(textRenderer, "Auto Buy Settings", width / 2, 25, 0xFFFFFF);
        ctx.drawTextWithShadow(textRenderer, "Max price ($)", width / 2 - 100, 49, 0xAAAAAA);
        ctx.drawTextWithShadow(textRenderer, "Name filter (blank = any)", width / 2 - 100, 94, 0xAAAAAA);
    }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}

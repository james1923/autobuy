package autobuy;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.io.*;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AutoBuyClient implements ClientModInitializer {
    public static final int SLOTS = 10;

    public static boolean enabled = false;
    // Each slot = one item to hunt for. A blank name means the slot is unused.
    public static String[] filters = new String[SLOTS];
    public static double[] maxPrices = new double[SLOTS];
    // Per-row on/off switch
    public static boolean[] on = new boolean[SLOTS];
    // Random delay range (ms) before sending the buy command and before clicking Confirm
    public static int delayMin = 300;
    public static int delayMax = 800;

    static {
        Arrays.fill(filters, "");
        Arrays.fill(maxPrices, 1_000_000);
        Arrays.fill(on, true);
    }

    private static final Pattern LISTED = Pattern.compile(
                        "listed\\s+(?:(\\d+)x\\s+)?(.+?)\\s+for\\s+\\$([\\d,\\.]+)\\s*([kKmMbB])?",
            Pattern.CASE_INSENSITIVE);

    private static KeyBinding openKey;
    private static int pending = 0;   // ticks left to wait for confirm screen
    private static int waited = 0;    // ticks a screen has been open while pending
    private static long lastBuyMs = 0;
    private static String scheduledCmd = null; // buy command waiting out its delay
    private static long scheduledAt = 0;
    private static long confirmAt = 0;         // when we're allowed to click Confirm

    private static long randDelay() {
        int lo = Math.max(0, Math.min(delayMin, delayMax));
        int hi = Math.max(0, Math.max(delayMin, delayMax));
        return lo + (long) (Math.random() * (hi - lo + 1));
    }

    @Override
    public void onInitializeClient() {
        load();

        openKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Open Auto Buy settings", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_K, "Auto Buy"));

        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            if (!overlay) onMessage(msg);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.wasPressed()) {
                client.setScreen(new ConfigScreen(client.currentScreen));
            }
            long now = System.currentTimeMillis();
            if (scheduledCmd != null && now >= scheduledAt && client.player != null) {
                client.player.networkHandler.sendChatCommand(scheduledCmd);
                scheduledCmd = null;
                pending = 100 + delayMax / 50; // wait for the confirm screen
                confirmAt = 0;
            }
            if (pending > 0) {
                pending--;
                if (client.currentScreen != null && !(client.currentScreen instanceof ConfigScreen)) {
                    if (confirmAt == 0) confirmAt = now + randDelay();
                    if (now >= confirmAt && tryConfirm(client)) {
                        pending = 0;
                    }
                }
                if (pending == 0) confirmAt = 0;
            }
        });
    }

    private static void onMessage(Text msg) {
        if (!enabled) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        if (scheduledCmd != null || pending > 0) return; // already mid-purchase
        if (System.currentTimeMillis() - lastBuyMs < 1500) return; // cooldown

        Matcher m = LISTED.matcher(msg.getString());
        if (!m.find()) return;

        String name = m.group(2).toLowerCase();
        double price;
        try {
            price = Double.parseDouble(m.group(3).replace(",", ""));
        } catch (NumberFormatException e) {
            return;
        }
        String suffix = m.group(4);
        if (suffix != null) {
            switch (suffix.toLowerCase()) {
                case "k" -> price *= 1_000;
                case "m" -> price *= 1_000_000;
                case "b" -> price *= 1_000_000_000;
            }
        }

        // Check every slot: name must match AND price must be at/under that slot's max
        boolean match = false;
        for (int i = 0; i < SLOTS; i++) {
            if (!on[i]) continue;
            String f = filters[i] == null ? "" : filters[i].toLowerCase().trim();
            if (f.isEmpty()) continue;
                        boolean all = true;
            for (String w : f.split("\\s+")) {
                if (!name.contains(w)) { all = false; break; }
            }
            if (all && price <= maxPrices[i]) {
                match = true;
                break;
            }
        }
        if (!match) return;

        ClickEvent ce = findClick(msg);
        if (ce == null || ce.getAction() != ClickEvent.Action.RUN_COMMAND) return;

        String cmd = ce.getValue();
        if (cmd.startsWith("/")) cmd = cmd.substring(1);

        lastBuyMs = System.currentTimeMillis();
        scheduledCmd = cmd;
        scheduledAt = lastBuyMs + randDelay();
    }

    private static ClickEvent findClick(Text t) {
        ClickEvent c = t.getStyle().getClickEvent();
        if (c != null) return c;
        for (Text s : t.getSiblings()) {
            c = findClick(s);
            if (c != null) return c;
        }
        return null;
    }

    private static boolean tryConfirm(MinecraftClient mc) {
        Screen s = mc.currentScreen;
        if (s == null || mc.interactionManager == null || mc.player == null) return false;

        // Chest-style GUI: find the slot whose item is named "Confirm"
        if (s instanceof HandledScreen<?> hs) {
            for (Slot sl : hs.getScreenHandler().slots) {
                ItemStack st = sl.getStack();
                if (!st.isEmpty() && st.getName().getString().toLowerCase().contains("confirm")) {
                    mc.interactionManager.clickSlot(hs.getScreenHandler().syncId, sl.id, 0,
                            SlotActionType.PICKUP, mc.player);
                    return true;
                }
            }
        }

        // Regular screen with real buttons
        for (ClickableWidget w : Screens.getButtons(s)) {
            if (w instanceof ButtonWidget b && b.getMessage().getString().toLowerCase().contains("confirm")) {
                b.onPress();
                return true;
            }
        }
        return false;
    }

    // ---- config ----
    private static Path cfgPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("autobuy.properties");
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("enabled", String.valueOf(enabled));
        p.setProperty("delayMin", String.valueOf(delayMin));
        p.setProperty("delayMax", String.valueOf(delayMax));
        for (int i = 0; i < SLOTS; i++) {
            p.setProperty("filter" + i, filters[i] == null ? "" : filters[i]);
            p.setProperty("price" + i, String.valueOf((long) maxPrices[i]));
            p.setProperty("on" + i, String.valueOf(on[i]));
        }
        try (OutputStream o = new FileOutputStream(cfgPath().toFile())) {
            p.store(o, "Auto Buy");
        } catch (IOException ignored) {}
    }

    private static void load() {
        File f = cfgPath().toFile();
        if (!f.exists()) return;
        Properties p = new Properties();
        try (InputStream i = new FileInputStream(f)) {
            p.load(i);
            enabled = Boolean.parseBoolean(p.getProperty("enabled", "false"));
            try { delayMin = Integer.parseInt(p.getProperty("delayMin", "300")); } catch (NumberFormatException ignored) {}
            try { delayMax = Integer.parseInt(p.getProperty("delayMax", "800")); } catch (NumberFormatException ignored) {}

            // migrate the old single-item config into slot 1
            if (p.getProperty("filter0") == null && p.getProperty("filter") != null) {
                filters[0] = p.getProperty("filter", "");
                try { maxPrices[0] = Double.parseDouble(p.getProperty("maxPrice", "1000000")); }
                catch (NumberFormatException ignored) {}
            }

            for (int s = 0; s < SLOTS; s++) {
                String fl = p.getProperty("filter" + s);
                if (fl != null) filters[s] = fl;
                String ob = p.getProperty("on" + s);
                if (ob != null) on[s] = Boolean.parseBoolean(ob);
                String pr = p.getProperty("price" + s);
                if (pr != null) {
                    try { maxPrices[s] = Double.parseDouble(pr); }
                    catch (NumberFormatException ignored) {}
                }
            }
        } catch (Exception ignored) {}
    }
}

package com.genxworld.client.modules;

import com.genxworld.client.GenXClient;
import com.genxworld.client.module.Category;
import com.genxworld.client.module.Module;
import com.genxworld.client.module.Modules;
import com.genxworld.client.module.Setting;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Shows a player's PvP tier (like HT1 or LT3) next to their name tag and in the tab list.
 * Looks the player up on every enabled tier list and shows the best rank found anywhere.
 * Lookups run in the background and are cached, so the game never waits for them.
 */
public final class TierTagger extends Module {
    record Source(String name, String url) {}

    static final Source[] SOURCES = {
        new Source("MCTiers", "https://mctiers.com/api/profile/{uuid}"),
        new Source("PvPTiers", "https://pvptiers.com/api/profile/{uuid}"),
        new Source("SubTiers", "https://subtiers.net/api/profile/{uuid}"),
        new Source("MCPvP", "https://www.mcpvp.com/tiers/data/{uuid}"),
    };

    final Setting.Bool mctiers = add(new Setting.Bool("Use MCTiers", true).help("Look players up on mctiers.com."));
    final Setting.Bool pvptiers = add(new Setting.Bool("Use PvPTiers", true).help("Look players up on pvptiers.com."));
    final Setting.Bool subtiers = add(new Setting.Bool("Use SubTiers", true).help("Look players up on subtiers.net."));
    final Setting.Bool mcpvp = add(new Setting.Bool("Use MCPvP tiers", true).help("Look players up on mcpvp.com."));
    final Setting.Text custom = add(new Setting.Text("Extra tier list address", "", 160)
        .help("Optional: the web address of another tier list (for example PvPHQ), with {uuid} or {name} where the player goes."));
    final Setting.Bool nameTags = add(new Setting.Bool("Show on name tags", true).help("Adds the tier after names above players' heads."));
    final Setting.Bool tabList = add(new Setting.Bool("Show in tab list", true).help("Adds the tier after names in the player list."));
    final Setting.Bool showMode = add(new Setting.Bool("Show game mode", false).help("Adds which mode the tier is from, like Sword HT2."));
    final Setting.Bool showSource = add(new Setting.Bool("Show tier list name", false).help("Adds which website the tier came from."));
    final Setting.Bool retired = add(new Setting.Bool("Count retired ranks", true).help("Also uses ranks from players who stopped testing."));

    private final Map<String, Result> cache = new ConcurrentHashMap<>();
    private final ExecutorService pool = Executors.newFixedThreadPool(3, r -> { Thread t = new Thread(r, "GenX TierTagger"); t.setDaemon(true); return t; });
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(6)).followRedirects(HttpClient.Redirect.NORMAL).build();

    /** Best rank found: lower score = better (HT1 = 0, LT1 = 1, HT2 = 2 ...). */
    record Result(long time, int score, String mode, String source, boolean done) {}

    public TierTagger() {
        super("tier_tagger", "Tier Tagger", Category.PVP, "HT1", "Shows each player's best PvP tier (like HT1) from MCTiers, PvPTiers, SubTiers, MCPvP and more, on name tags and in the tab list.", false);
    }

    @Override public void onDisable() { cache.clear(); }

    static String tierText(int score) { return (score % 2 == 0 ? "HT" : "LT") + (score / 2 + 1); }

    static int tierColor(int score) {
        return switch (score / 2) { case 0 -> 0xFFFFD24A; case 1 -> 0xFFE0E6EE; case 2 -> 0xFFE09A5B; case 3 -> 0xFF7BD64F; default -> 0xFF8AB4F8; };
    }

    /** Appends the tier to a player's name (name tag or tab list), or returns the name unchanged. */
    public static Component decorate(Component name, UUID uuid, String playerName, boolean tab) {
        TierTagger t = Modules.get(TierTagger.class);
        if (t == null || !t.isEnabled() || uuid == null) return name;
        if (tab ? !t.tabList.on() : !t.nameTags.on()) return name;
        Result r = t.lookup(uuid, playerName);
        if (r == null || r.score < 0) return name;
        String label = tierText(r.score);
        if (t.showMode.on() && r.mode != null) label = pretty(r.mode) + " " + label;
        if (t.showSource.on() && r.source != null) label += " (" + r.source + ")";
        MutableComponent out = name.copy();
        out.append(Component.literal(" | ").withColor(0x777777));
        out.append(Component.literal(label).withColor(tierColor(r.score) & 0xFFFFFF));
        return out;
    }

    private static String pretty(String mode) {
        if (mode.isEmpty()) return mode;
        String m = mode.replace('_', ' ');
        return Character.toUpperCase(m.charAt(0)) + m.substring(1);
    }

    private Result lookup(UUID uuid, String playerName) {
        String key = uuid + "|" + playerName;
        Result r = cache.get(key);
        long now = System.currentTimeMillis();
        if (r != null && (!r.done || now - r.time < (r.score >= 0 ? 30 * 60_000 : 10 * 60_000))) return r.done ? r : null;
        cache.put(key, new Result(now, -1, null, null, false));
        pool.submit(() -> cache.put(key, fetch(uuid, playerName)));
        return null;
    }

    private Result fetch(UUID uuid, String playerName) {
        UUID real = uuid;
        // offline-mode servers give players a fake UUID; find the real one by name
        if (uuid.version() != 4 && playerName != null && !playerName.isEmpty()) {
            UUID byName = mojangUuid(playerName);
            if (byName != null) real = byName;
        }
        String id = real.toString().replace("-", "");
        int best = -1; String bestMode = null, bestSrc = null;
        boolean[] on = {mctiers.on(), pvptiers.on(), subtiers.on(), mcpvp.on()};
        for (int i = 0; i < SOURCES.length; i++) {
            if (!on[i]) continue;
            Rank res = query(SOURCES[i].url.replace("{uuid}", id).replace("{name}", playerName == null ? "" : playerName));
            if (res != null && res.score() >= 0 && (best < 0 || res.score() < best)) { best = res.score(); bestMode = res.mode(); bestSrc = SOURCES[i].name; }
        }
        String extra = custom.get().trim();
        if (!extra.isEmpty() && extra.startsWith("http")) {
            Rank res = query(extra.replace("{uuid}", id).replace("{name}", playerName == null ? "" : playerName));
            if (res != null && res.score() >= 0 && (best < 0 || res.score() < best)) { best = res.score(); bestMode = res.mode(); bestSrc = "Custom"; }
        }
        return new Result(System.currentTimeMillis(), best, bestMode, bestSrc, true);
    }

    record Rank(int score, String mode) {}

    private Rank query(String url) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8))
                .header("User-Agent", "GenXClient/TierTagger").GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return null;
            JsonElement root = JsonParser.parseString(resp.body());
            if (!root.isJsonObject()) return null;
            return best(root.getAsJsonObject());
        } catch (Exception e) {
            return null;
        }
    }

    /** Reads both common formats: rankings.{mode}.{tier,pos} and kitRanks.{mode}: "HT1". */
    private Rank best(JsonObject o) {
        int best = -1; String mode = null;
        if (o.has("rankings") && o.get("rankings").isJsonObject()) {
            for (var e : o.getAsJsonObject("rankings").entrySet()) {
                if (!e.getValue().isJsonObject()) continue;
                JsonObject r = e.getValue().getAsJsonObject();
                if (!retired.on() && r.has("retired") && r.get("retired").getAsBoolean()) continue;
                if (!r.has("tier")) continue;
                int tier = r.get("tier").getAsInt();
                int pos = r.has("pos") ? r.get("pos").getAsInt() : 1;
                if (tier < 1 || tier > 5) continue;
                int score = (tier - 1) * 2 + (pos == 0 ? 0 : 1);
                if (best < 0 || score < best) { best = score; mode = e.getKey(); }
            }
        }
        if (o.has("kitRanks") && o.get("kitRanks").isJsonObject()) {
            for (var e : o.getAsJsonObject("kitRanks").entrySet()) {
                if (!e.getValue().isJsonPrimitive()) continue;
                String s = e.getValue().getAsString().trim().toUpperCase(Locale.ROOT);
                if (!s.matches("[HL]T[1-5]")) continue;
                int score = (s.charAt(2) - '1') * 2 + (s.charAt(0) == 'H' ? 0 : 1);
                if (best < 0 || score < best) { best = score; mode = e.getKey(); }
            }
        }
        return new Rank(best, mode);
    }

    private UUID mojangUuid(String name) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create("https://api.mojang.com/users/profiles/minecraft/" + name))
                .timeout(Duration.ofSeconds(6)).GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return null;
            String id = JsonParser.parseString(resp.body()).getAsJsonObject().get("id").getAsString();
            return UUID.fromString(id.replaceFirst("(\\w{8})(\\w{4})(\\w{4})(\\w{4})(\\w{12})", "$1-$2-$3-$4-$5"));
        } catch (Exception e) {
            GenXClient.LOG.debug("Mojang lookup failed for {}", name);
            return null;
        }
    }
}

package com.genxworld.client.util;

import com.genxworld.client.GenXClient;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Locale;

/** Keeps mc.genxworld.in at the top of every server list; it cannot be removed. */
public final class PinnedServer {
    private static Field listField;

    private PinnedServer() {}

    public static boolean isPinned(ServerData d) {
        return d != null && d.ip != null && d.ip.trim().toLowerCase(Locale.ROOT).replaceAll(":25565$", "").equals(GenXClient.SERVER_IP);
    }

    @SuppressWarnings("unchecked")
    static List<ServerData> entries(ServerList list) {
        try {
            if (listField == null) {
                for (Field f : ServerList.class.getDeclaredFields()) {
                    if (List.class.isAssignableFrom(f.getType())) { f.setAccessible(true); listField = f; break; }  // first list = visible servers
                }
            }
            return listField == null ? null : (List<ServerData>) listField.get(list);
        } catch (Exception e) {
            GenXClient.LOG.warn("Could not access server list", e);
            return null;
        }
    }

    /** Ensure exactly one pinned entry, at index 0. Returns true if the list changed. */
    public static boolean ensure(ServerList list) {
        List<ServerData> l = entries(list);
        if (l == null) return false;
        ServerData pinned = null;
        boolean changed = false;
        for (int i = l.size() - 1; i >= 0; i--) {
            if (isPinned(l.get(i))) {
                ServerData d = l.remove(i);
                if (pinned != null) changed = true;   // duplicate dropped
                pinned = d;
            }
        }
        if (pinned == null) { pinned = new ServerData(GenXClient.SERVER_NAME, GenXClient.SERVER_IP, ServerData.Type.OTHER); changed = true; }
        if (!GenXClient.SERVER_NAME.equals(pinned.name)) { pinned.name = GenXClient.SERVER_NAME; changed = true; }
        if (l.isEmpty() || l.get(0) != pinned) changed |= true;
        l.add(0, pinned);
        return changed;
    }

    public static boolean pinnedAtTop(ServerList list) {
        return list.size() > 0 && isPinned(list.get(0));
    }

    /** Move entry {@code from} to position {@code to} (pinned slot 0 is never moved). */
    public static void move(ServerList list, int from, int to) {
        List<ServerData> l = entries(list);
        if (l == null || from == to || from <= 0 || from >= l.size()) return;
        to = Math.max(1, Math.min(to, l.size() - 1));
        ServerData d = l.remove(from);
        l.add(to, d);
        list.save();
    }
}

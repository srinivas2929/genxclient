package com.genxworld.client.util;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Writes chat lines to the log on a background thread (same format as vanilla). */
public final class ChatLog {
    private static final Logger LOGGER = LoggerFactory.getLogger("net.minecraft.client.gui.components.ChatComponent");
    private static final ExecutorService EXEC = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "GenX chat log");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private ChatLog() {}

    public static void log(GuiMessage message) {
        EXEC.execute(() -> {
            try {
                String s = message.content().getString().replace("\r", "\\r").replace("\n", "\\n");
                String tag = message.tag() == null ? null : message.tag().logTag();
                if (tag != null) LOGGER.info("[{}] [CHAT] {}", tag, s);
                else LOGGER.info("[CHAT] {}", s);
            } catch (Throwable ignored) {}
        });
    }
}

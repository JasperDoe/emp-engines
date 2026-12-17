package dev.empengines.tieredgear.client;

import net.minecraft.client.Minecraft;

/** Client-only calls from common code. Only ever run on the client. */
public final class ClientHooks {
    public static void openJournal() {
        Minecraft.getInstance().setScreen(new JournalScreen());
    }

    private ClientHooks() {}
}

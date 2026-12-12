package net.nexium.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;

/**
 * A player for game tests that has really joined the server: it is in the player list and in the test's level, in
 * creative mode, with a network connection that goes nowhere, so it can open menus and be sent packets.
 *
 * <p>This is what GameTestHelper.makeMockServerPlayerInLevel() does. Minecraft has marked that method for removal,
 * and the one GameTestHelper keeps, makeMockServerPlayer, makes a player that never joins the server.
 */
final class TestPlayers {
    static ServerPlayer inLevel(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        CommonListenerCookie cookie =
                CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public GameType gameMode() {
                return GameType.CREATIVE;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        // An in-memory channel: it makes the connection live without a real network behind it
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        return player;
    }

    private TestPlayers() {}
}

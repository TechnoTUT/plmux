package plmux;

import org.deepsymmetry.beatlink.DeviceAnnouncementAdapter;
import org.deepsymmetry.beatlink.DeviceAnnouncementListener;
import org.deepsymmetry.beatlink.dbserver.ConnectionManager;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class DbServerPortRetryTest {
    @Test
    void retriesOnlyUnusablePorts() {
        assertTrue(DbServerPortRetry.needsRetry(true, 65535));
        assertTrue(DbServerPortRetry.needsRetry(false, 65535));
        assertTrue(DbServerPortRetry.needsRetry(true, -1));
        assertFalse(DbServerPortRetry.needsRetry(false, -1));
        assertFalse(DbServerPortRetry.needsRetry(true, 52648));
    }

    @Test
    void backsOffAndGivesUp() {
        DbServerPortRetry<String> retry = new DbServerPortRetry<>();
        assertEquals(Set.of(), retry.due(List.of("a"), 0));
        assertEquals(Set.of(), retry.due(List.of("a"), 4_999));
        assertEquals(Set.of("a"), retry.due(List.of("a"), 5_000));
        assertEquals(Set.of(), retry.due(List.of("a"), 14_999));
        assertEquals(Set.of("a"), retry.due(List.of("a"), 15_000));
        int attempts = 2;
        for (long now = 20_000; now < 7_200_000; now += 5_000) attempts += retry.due(List.of("a"), now).size();
        assertEquals(DbServerPortRetry.MAX_ATTEMPTS, attempts);
    }

    @Test
    void startsOverAfterTheDeviceIsNoLongerPending() {
        DbServerPortRetry<String> retry = new DbServerPortRetry<>();
        for (long now = 0; now < 7_200_000; now += 5_000) retry.due(List.of("a"), now);
        retry.due(List.of(), 7_200_000);
        assertEquals(Set.of(), retry.due(List.of("a"), 7_205_000));
        assertEquals(Set.of("a"), retry.due(List.of("a"), 7_210_000));
    }

    /** beat-link を更新して ConnectionManager のリスナーを見分けられなくなったら、ここで気付く。 */
    @Test
    void recognizesTheConnectionManagerListener() throws Exception {
        Field field = ConnectionManager.class.getDeclaredField("announcementListener");
        field.setAccessible(true);
        assertTrue(BeatLinkService.isConnectionManagerListener(
                (DeviceAnnouncementListener) field.get(ConnectionManager.getInstance())));
        assertFalse(BeatLinkService.isConnectionManagerListener(new DeviceAnnouncementAdapter() { }));
    }
}

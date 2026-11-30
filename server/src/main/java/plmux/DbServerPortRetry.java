package plmux;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * dbserver のポートをまだ答えていない機器に、いつ問い合わせ直すかを決める。
 *
 * <p>beat-link の ConnectionManager は、機器を見つけたときにしかポートを問い合わせない。rekordbox が「まだ使えない」
 * という意味の 65535 を返しても成功として覚え、接続を拒否され続けたときも数回で諦める。
 * ファイル共有が無効な rekordbox はずっと答えないので、間隔を延ばしながら {@link #MAX_ATTEMPTS} 回で諦める。
 * 機器がいなくなるか、有効なポートが分かれば、数え直す。
 *
 * @param <K> 機器の識別子 (IP アドレス)
 */
final class DbServerPortRetry<K> {
    static final int NOT_READY_PORT = 65535;
    static final int MAX_ATTEMPTS = 10;
    private static final long FIRST_DELAY_MS = 5_000;
    private static final long MAX_DELAY_MS = 60_000;

    private static final class Entry {
        int attempts;
        long nextAt;
    }

    private final Map<K, Entry> entries = new HashMap<>();

    /** beat-link が報告するポート (-1 は不明) について、問い合わせ直す価値があるか。 */
    static boolean needsRetry(boolean rekordbox, int port) {
        // ミキサーなど dbserver を持たない機器も -1 のままなので、不明なときに問い合わせ直すのは rekordbox だけ
        return port == NOT_READY_PORT || (rekordbox && port < 0);
    }

    /**
     * 今、問い合わせ直す機器を返す。返した機器は 1 回試したものとして数える。
     *
     * @param pending まだ有効なポートが分かっていない機器の全て
     */
    Set<K> due(Collection<K> pending, long now) {
        entries.keySet().retainAll(Set.copyOf(pending));
        Set<K> due = new HashSet<>();
        for (K key : pending) {
            Entry e = entries.get(key);
            if (e == null) {  // beat-link 自身の問い合わせが終わるのを待つ
                e = new Entry();
                e.nextAt = now + FIRST_DELAY_MS;
                entries.put(key, e);
            } else if (e.attempts < MAX_ATTEMPTS && now >= e.nextAt) {
                e.attempts++;
                e.nextAt = now + Math.min(MAX_DELAY_MS, FIRST_DELAY_MS << e.attempts);
                due.add(key);
            }
        }
        return due;
    }
}

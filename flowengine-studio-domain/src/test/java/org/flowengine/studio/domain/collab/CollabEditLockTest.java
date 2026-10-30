package org.flowengine.studio.domain.collab;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 页面级编辑独占单测。
 *
 * 20261006-chenweihua
 *
 * 重点保护两件事，都是「错了会静默卡死用户」那一类：
 *   1. releaseAll 必须回出真正释放的页 id。接口层靠它广播解除帧；一旦回空，
 *      被占用过的会话收不到任何解除信号，而它们自己又写不了这一页，只能永久卡在只读。
 *   2. canWrite 清掉陈旧锁时必须把该页放进 releasedPages，理由同上。
 * 另外覆盖易主后不得误删他人锁 —— 误删会让两个人同时以为自己是持有者。
 */
@Tag("local")
class CollabEditLockTest {

    private static final String PROJECT = "p1";
    private static final String PAGE_A = "page-a";
    private static final String PAGE_B = "page-b";

    private CollabEditLock lock;

    /** 无人在线的判定源：默认所有会话都已离线，用于制造陈旧锁场景 */
    private Predicate<String> alive;

    @BeforeEach
    void setUp() {
        lock = new CollabEditLock();
        alive = sessionId -> false;
    }

    @Test
    void nobodyOwnsPageThenWritable() {
        CollabEditLock.Verdict verdict = lock.canWrite(PROJECT, PAGE_A, "s1", alive);
        assertTrue(verdict.writable());
        assertTrue(verdict.releasedPages().isEmpty());
    }

    @Test
    void ownerCanWriteAgain() {
        lock.acquire(PROJECT, PAGE_A, "s1");
        CollabEditLock.Verdict verdict = lock.canWrite(PROJECT, PAGE_A, "s1", alive);
        assertTrue(verdict.writable());
        assertTrue(verdict.releasedPages().isEmpty());
    }

    @Test
    void liveOwnerBlocksOtherSession() {
        lock.acquire(PROJECT, PAGE_A, "s1");
        CollabEditLock.Verdict verdict = lock.canWrite(PROJECT, PAGE_A, "s2", sessionId -> sessionId.equals("s1"));
        assertFalse(verdict.writable());
        // 未清任何锁就不该有解除通知，否则会把仍在编辑的页面误报成已释放
        assertTrue(verdict.releasedPages().isEmpty());
    }

    @Test
    void staleOwnerIsClearedAndReported() {
        lock.acquire(PROJECT, PAGE_A, "dead");
        CollabEditLock.Verdict verdict = lock.canWrite(PROJECT, PAGE_A, "s2", alive);
        assertTrue(verdict.writable());
        assertEquals(List.of(PAGE_A), verdict.releasedPages());
        assertNull(lock.ownerOf(PROJECT, PAGE_A));
    }

    @Test
    void releaseAllReturnsFreedPages() {
        lock.acquire(PROJECT, PAGE_A, "s1");
        lock.acquire(PROJECT, PAGE_B, "s1");
        assertEquals(Set.of(PAGE_A, PAGE_B), Set.copyOf(lock.releaseAll(PROJECT, "s1")));
        assertNull(lock.ownerOf(PROJECT, PAGE_A));
        assertNull(lock.ownerOf(PROJECT, PAGE_B));
    }

    @Test
    void releaseAllIgnoresOtherSessionsAndProjects() {
        lock.acquire(PROJECT, PAGE_A, "s1");
        lock.acquire("p2", PAGE_A, "s1");
        assertTrue(lock.releaseAll(PROJECT, "other").isEmpty());
        // 同名页在另一个项目里仍是 s1 持有，不能被跨项目清掉
        assertEquals("s1", lock.ownerOf("p2", PAGE_A));
        assertEquals("s1", lock.ownerOf(PROJECT, PAGE_A));
    }

    @Test
    void releaseAllAfterOwnerChangedDoesNotStealLock() {
        // s1 断开时 s2 已抢到这一页：s1 的清理不能把 s2 的锁删掉
        lock.acquire(PROJECT, PAGE_A, "s1");
        lock.acquire(PROJECT, PAGE_A, "s2");
        // putIfAbsent 不会覆盖，这里直接模拟易主：先释放再由 s2 占
        lock.releaseAll(PROJECT, "s1");
        lock.acquire(PROJECT, PAGE_A, "s2");

        assertTrue(lock.releaseAll(PROJECT, "s1").isEmpty());
        assertEquals("s2", lock.ownerOf(PROJECT, PAGE_A));
    }

    @Test
    void releaseProjectClearsEverythingInThatProject() {
        lock.acquire(PROJECT, PAGE_A, "s1");
        lock.acquire("p2", PAGE_A, "s2");
        lock.releaseProject(PROJECT);
        assertNull(lock.ownerOf(PROJECT, PAGE_A));
        assertEquals("s2", lock.ownerOf("p2", PAGE_A));
    }

    @Test
    void emptyPageIdNeverClaimsOrBlocks() {
        // flush / page 级操作没有页号，不参与独占判定
        assertTrue(lock.acquire(PROJECT, "", "s1"));
        assertNull(lock.ownerOf(PROJECT, ""));
        assertTrue(lock.canWrite(PROJECT, "", "s2", alive).writable());
        assertTrue(lock.releaseAll(PROJECT, "s1").isEmpty());
    }

    @Test
    void pageIdsSharingPrefixAreNotConfused() {
        // 两级 Map 而非拼接键：若退化成字符串前缀匹配，"page" 会被 "page-2" 的前缀命中
        lock.acquire(PROJECT, "page", "s1");
        lock.acquire(PROJECT, "page-2", "s2");
        assertEquals("s1", lock.ownerOf(PROJECT, "page"));
        assertEquals("s2", lock.ownerOf(PROJECT, "page-2"));
        assertEquals(List.of("page"), lock.releaseAll(PROJECT, "s1"));
    }

    @Test
    void forceAcquireEvictsLiveOwnerAndReportsIt() {
        lock.acquire(PROJECT, PAGE_A, "s1");
        // 抢占的意义正在于「前任还在线、canWrite 必拒我」，这里直接换主
        assertEquals("s1", lock.forceAcquire(PROJECT, PAGE_A, "s2"));
        assertEquals("s2", lock.ownerOf(PROJECT, PAGE_A));
        // 换主后 s1 再写就被拦住，s2 可写
        assertFalse(lock.canWrite(PROJECT, PAGE_A, "s1", sessionId -> sessionId.equals("s2")).writable());
        assertTrue(lock.canWrite(PROJECT, PAGE_A, "s2", sessionId -> sessionId.equals("s2")).writable());
    }

    @Test
    void forceAcquireReportsNothingWhenNobodyOrSelfHeld() {
        // 无人占用：抢到了，但没有要通知的人
        assertNull(lock.forceAcquire(PROJECT, PAGE_A, "s1"));
        // 本来就是自己：重复抢占不该把自己也「顶掉」一遍，否则前端会收到一条自相矛盾的只读帧
        assertNull(lock.forceAcquire(PROJECT, PAGE_A, "s1"));
        assertEquals("s1", lock.ownerOf(PROJECT, PAGE_A));
    }

    @Test
    void forceAcquireChainsEvictionsUnderRace() {
        // 并发抢占：后写入的 previous 恰是前一个抢占者，通知链闭合，不会出现「被顶了却没人告诉自己」
        lock.acquire(PROJECT, PAGE_A, "s1");
        assertEquals("s1", lock.forceAcquire(PROJECT, PAGE_A, "s2"));
        assertEquals("s2", lock.forceAcquire(PROJECT, PAGE_A, "s3"));
        assertEquals("s3", lock.ownerOf(PROJECT, PAGE_A));
    }

    @Test
    void forceAcquireIgnoresEmptyAndNullPageId() {
        assertNull(lock.forceAcquire(PROJECT, "", "s1"));
        assertNull(lock.forceAcquire(PROJECT, null, "s1"));
        assertTrue(lock.releaseAll(PROJECT, "s1").isEmpty());
    }

    @Test
    void evictedSessionDisconnectDoesNotReleaseNewOwner() {
        // s1 被顶掉后断开：它的清理不能把 s2 的锁删掉（remove 的键值双匹配）
        lock.acquire(PROJECT, PAGE_A, "s1");
        lock.forceAcquire(PROJECT, PAGE_A, "s2");
        assertTrue(lock.releaseAll(PROJECT, "s1").isEmpty());
        assertEquals("s2", lock.ownerOf(PROJECT, PAGE_A));
    }
}
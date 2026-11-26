package org.flowengine.pm.domain.service;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LexoRank 单测（20261127-chenweihua）：中值有序 / 边界 / 连续插入
 */
@Tag("dev")
class LexoRankTest {

    @Test
    void betweenNulls() {
        String r = LexoRank.between(null, null);
        assertNotNull(r);
        assertFalse(r.isEmpty());
    }

    @Test
    void betweenKeepsOrder() {
        String a = "aaa";
        String b = "aab";
        String mid = LexoRank.between(a, b);
        assertTrue(mid.compareTo(a) > 0, mid + " > " + a);
        assertTrue(mid.compareTo(b) < 0, mid + " < " + b);
    }

    @Test
    void adjacentExtension() {
        String mid = LexoRank.between("n", "o");
        assertTrue(mid.compareTo("n") > 0);
        assertTrue(mid.compareTo("o") < 0);
    }

    @Test
    void prefixBoundary() {
        String mid = LexoRank.between("n", "nb");
        assertTrue(mid.compareTo("n") > 0);
        assertTrue(mid.compareTo("nb") < 0);
    }

    @Test
    void trulyAdjacentRejected() {
        // "na" 是 "n" 在 a-z 字符集下的直接后继，无数学中值，必须显式拒绝而非返回越界值
        assertThrows(IllegalArgumentException.class, () -> LexoRank.between("n", "na"));
    }

    @Test
    void headAndTail() {
        String head = LexoRank.between(null, "nnn");
        assertTrue(head.compareTo("nnn") < 0);
        String tail = LexoRank.between("nnn", null);
        assertTrue(tail.compareTo("nnn") > 0);
    }

    @Test
    void invalidOrderRejected() {
        assertThrows(IllegalArgumentException.class, () -> LexoRank.between("b", "a"));
        assertThrows(IllegalArgumentException.class, () -> LexoRank.between("a", "a"));
    }

    @Test
    void continuousInsertOrdered() {
        String lo = "a";
        String hi = "z";
        for (int i = 0; i < 50; i++) {
            String mid = LexoRank.between(lo, hi);
            assertTrue(mid.compareTo(lo) > 0);
            assertTrue(mid.compareTo(hi) < 0);
            lo = mid;
        }
    }

    @Test
    void initialDistinct() {
        assertNotEquals(LexoRank.initial(0), LexoRank.initial(1));
    }
}
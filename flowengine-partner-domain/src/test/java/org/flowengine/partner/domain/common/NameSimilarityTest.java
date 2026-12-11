package org.flowengine.partner.domain.common;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 名称相似度测试（契约收敛口径：归一化编辑距离 = 1 − levenshtein/maxLen）。
 *
 * <p>算法原为伙伴主档应用服务私有静态方法（查重 duplicateCheck 阈值 0.8 命中），
 * 搬进 domain 后本测试锁住算法与边界行为与搬迁前逐字一致。
 */
@Tag("dev")
class NameSimilarityTest {

    private static final double DELTA = 1e-9;

    @Test
    void 两串均空视为全同() {
        assertEquals(1.0, NameSimilarity.similarity("", ""), DELTA);
    }

    @Test
    void 完全相同相似度为1() {
        assertEquals(1.0, NameSimilarity.similarity("华为技术有限公司", "华为技术有限公司"), DELTA);
    }

    @Test
    void 一侧为空相似度为0() {
        assertEquals(0.0, NameSimilarity.similarity("", "abc"), DELTA);
        assertEquals(0.0, NameSimilarity.similarity("abc", ""), DELTA);
    }

    @Test
    void 经典编辑距离kitten与sitting为3() {
        assertEquals(3, NameSimilarity.levenshtein("kitten", "sitting"));
        assertEquals(1.0 - 3.0 / 7, NameSimilarity.similarity("kitten", "sitting"), DELTA);
    }

    @Test
    void 单字符替换按较长串归一() {
        assertEquals(1, NameSimilarity.levenshtein("abcd", "abce"));
        assertEquals(0.75, NameSimilarity.similarity("abcd", "abce"), DELTA);
    }

    @Test
    void 空串与非空串的编辑距离等于非空串长度() {
        assertEquals(3, NameSimilarity.levenshtein("", "abc"));
        assertEquals(3, NameSimilarity.levenshtein("abc", ""));
        assertEquals(0, NameSimilarity.levenshtein("", ""));
    }

    @Test
    void 中文名称增删字符的相似度口径() {
        // 「阿里巴巴」→「阿里巴巴集团」：距离 2，maxLen 6，相似度 2/3 ≈ 0.667，低于查重阈值 0.8
        assertEquals(2, NameSimilarity.levenshtein("阿里巴巴", "阿里巴巴集团"));
        assertEquals(1.0 - 2.0 / 6, NameSimilarity.similarity("阿里巴巴", "阿里巴巴集团"), DELTA);
    }

    @Test
    void 相似度对入参顺序对称() {
        assertEquals(NameSimilarity.similarity("华为", "华为技术"),
                NameSimilarity.similarity("华为技术", "华为"), DELTA);
    }
}
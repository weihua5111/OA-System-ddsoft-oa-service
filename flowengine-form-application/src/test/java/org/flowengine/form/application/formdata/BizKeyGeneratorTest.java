package org.flowengine.form.application.formdata;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261013-chenweihua: 业务主键生成器测试
 *
 * <p>开发时间：2026-10-13，作者：chenweihua</p>
 *
 * <p><b>这些用例为什么全是纯函数断言、不碰数据库</b>：
 * bizKey 一旦生成错，错误会一路带到物理表的唯一约束上，表现为
 * 「保存失败：duplicate key」，排查时根本想不到是生成器的问题。
 * 而生成器的逻辑只有几个分支，纯函数测试能把这个成本压到零。</p>
 */
@Tag("dev")
class BizKeyGeneratorTest {

    @Test
    @DisplayName("用例1：forProcess(\"i1\",\"s1\") => \"i1:s1\"")
    void case1_normal() {
        assertEquals("i1:s1", BizKeyGenerator.forProcess("i1", "s1"));
    }

    @Test
    @DisplayName("用例2：forProcess(\"i1\", null) => stepId 空取默认 main")
    void case2_stepIdNull() {
        assertEquals("i1:main", BizKeyGenerator.forProcess("i1", null));
    }

    @Test
    @DisplayName("用例3：forProcess(\"i1\", \"  \") => 空白等同 null")
    void case3_stepIdBlank() {
        // 🔴 空白字符若被当成真实步骤 ID，键会变成 "i1:  "，
        // 同一实例的同一份数据就散成多行。这类 bug 只在 DB 里表现为"重复数据"，极难定位。
        assertEquals("i1:main", BizKeyGenerator.forProcess("i1", "  "));
    }

    @Test
    @DisplayName("用例4：forProcess(null,null) => \":main\"，不抛异常")
    void case4_bothNullNoException() {
        // 无流程上下文时不抛异常：让调用方看到"这里缺 instId"，而不是被 NPE 打断整个保存
        assertEquals(":main", BizKeyGenerator.forProcess(null, null));
    }

    @Test
    @DisplayName("用例5：standalone() 两次调用结果不同（UUID 生效）")
    void case5_standaloneUnique() {
        String k1 = BizKeyGenerator.standalone();
        String k2 = BizKeyGenerator.standalone();
        assertNotEquals(k1, k2, "standalone 键必须全局唯一，否则独立数据会互相覆盖");
        assertTrue(k1.startsWith(BizKeyGenerator.STANDALONE_PREFIX));
        // UUID 去横线后固定 32 位十六进制
        assertEquals(BizKeyGenerator.STANDALONE_PREFIX.length() + 32, k1.length(),
            "standalone 键应为 standalone: + 32 位无横线 UUID");
    }

    @Test
    @DisplayName("用例6：generate(null,null) 走 standalone 分支")
    void case6_generateFallsToStandalone() {
        assertTrue(BizKeyGenerator.generate(null, null).startsWith(BizKeyGenerator.STANDALONE_PREFIX));
        // 空白 instId 同样应判定为"无流程上下文"——DB 里读出来的空串很常见
        assertTrue(BizKeyGenerator.generate("   ", "s1").startsWith(BizKeyGenerator.STANDALONE_PREFIX));
    }

    @Test
    @DisplayName("generate 有 instId 时走流程键，且与 forProcess 一致")
    void case7_generateDelegatesToProcess() {
        // 收口判断：generate 必须是 forProcess 的委派，不能是复制的另一份实现
        assertEquals(BizKeyGenerator.forProcess("i1", "s1"), BizKeyGenerator.generate("i1", "s1"));
        assertEquals("i9:s9", BizKeyGenerator.generate("i9", "s9"));
    }

    @Test
    @DisplayName("instId/stepId 前后空格应被裁掉，避免同一份数据散成多行")
    void case8_trimsWhitespace() {
        assertEquals("i1:s1", BizKeyGenerator.forProcess("  i1  ", "  s1  "));
    }

    @Test
    @DisplayName("流程键跨版本稳定：同一 instId/stepId 两次生成结果相同")
    void case9_processKeyStableAcrossVersions() {
        // 🔴 这是 bizKey 替代 (inst_id,step_id) 的前提：v1 写入的键必须能在 v2 原样复现，
        // 否则跨版本统计与血缘查询全对不上。
        String v1 = BizKeyGenerator.forProcess("inst-abc", "step-1");
        String v2 = BizKeyGenerator.forProcess("inst-abc", "step-1");
        assertEquals(v1, v2);
    }
}

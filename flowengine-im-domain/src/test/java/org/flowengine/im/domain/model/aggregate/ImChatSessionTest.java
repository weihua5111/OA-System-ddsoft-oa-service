package org.flowengine.im.domain.model.aggregate;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 会话 ID 派生规则的领域测试。
 *
 * <p>buildSessionId / compareUserId 原先是 ImMessageApplicationServiceImpl 的私有方法，
 * 搬进会话聚合根后任何入口派生会话 ID 都过同一套口径。本测试锁住搬迁后的行为与搬迁前逐字一致：
 * 群聊不做空值拦截、私聊 null/空串返回 null、数字 ID 按 BigInteger 数值序、
 * 字符串 ID 按字典序、类型归一化大小写敏感——这些边界都直接影响 im_session 落库的 session_id。
 */
@Tag("dev")
@Tag("local")
class ImChatSessionTest {

    // ---------- buildSessionId：群聊分支 ----------

    @Test
    void 群聊类型直接返回群ID() {
        assertEquals("g100", ImChatSession.buildSessionId("1", "g100", "group"));
    }

    @Test
    void groupchat别名按群聊派生() {
        assertEquals("g100", ImChatSession.buildSessionId("1", "g100", "groupchat"));
    }

    @Test
    void 群聊分支不做空值拦截原样返回() {
        // 群聊判断在空值拦截之前：toUserId 为 null/空串时原样返回，与搬迁前一致
        assertNull(ImChatSession.buildSessionId("1", null, "group"));
        assertEquals("", ImChatSession.buildSessionId("1", "", "group"));
    }

    // ---------- buildSessionId：私聊分支 ----------

    @Test
    void 私聊数字ID按数值序拼接而非字典序() {
        // 字典序会把 "10" 排在 "9" 前，数值序必须是 "9_10"
        assertEquals("9_10", ImChatSession.buildSessionId("10", "9", "friend"));
    }

    @Test
    void 私聊双方入参顺序无关会话ID相同() {
        assertEquals(ImChatSession.buildSessionId("9", "10", "friend"),
                ImChatSession.buildSessionId("10", "9", "friend"));
        assertEquals(ImChatSession.buildSessionId("abc", "def", "friend"),
                ImChatSession.buildSessionId("def", "abc", "friend"));
    }

    @Test
    void 双方ID相同时拼接自身() {
        assertEquals("7_7", ImChatSession.buildSessionId("7", "7", "friend"));
    }

    @Test
    void 字符串ID按字典序拼接() {
        assertEquals("a1b2c3_d4e5f6",
                ImChatSession.buildSessionId("d4e5f6", "a1b2c3", "friend"));
    }

    @Test
    void 数字与字符串混合退化为字典序() {
        // 只有一方是纯数字时不做数值比较，'1' < 'a'
        assertEquals("10_abc", ImChatSession.buildSessionId("abc", "10", "friend"));
    }

    @Test
    void 超出Long范围的数字ID按BigInteger比较() {
        assertEquals("99999999999999999999_100000000000000000000",
                ImChatSession.buildSessionId("100000000000000000000", "99999999999999999999", "friend"));
    }

    @Test
    void 前导零数字ID数值相等保持入参顺序() {
        // BigInteger 视 "007" 与 "7" 相等，compare<=0 走原顺序，不做归一化
        assertEquals("007_7", ImChatSession.buildSessionId("007", "7", "friend"));
        assertEquals("7_007", ImChatSession.buildSessionId("7", "007", "friend"));
    }

    @Test
    void 私聊任一方null或空串返回null() {
        assertNull(ImChatSession.buildSessionId(null, "2", "friend"));
        assertNull(ImChatSession.buildSessionId("1", null, "friend"));
        assertNull(ImChatSession.buildSessionId("", "2", "friend"));
        assertNull(ImChatSession.buildSessionId("1", "", "friend"));
        assertNull(ImChatSession.buildSessionId(null, null, "friend"));
    }

    @Test
    void 类型null或未知按私聊派生() {
        assertEquals("1_2", ImChatSession.buildSessionId("1", "2", null));
        assertEquals("1_2", ImChatSession.buildSessionId("1", "2", ""));
        assertEquals("1_2", ImChatSession.buildSessionId("1", "2", "unknown"));
    }

    @Test
    void 类型大小写敏感且空白不裁剪大写GROUP按私聊() {
        // 归一化是精确 equals：大写/混合大小写/带空白都回落私聊，锁住防止被改成不敏感
        assertEquals("1_2", ImChatSession.buildSessionId("1", "2", "GROUP"));
        assertEquals("1_2", ImChatSession.buildSessionId("1", "2", "Group"));
        assertEquals("1_2", ImChatSession.buildSessionId("1", "2", " group"));
        assertEquals("1_2", ImChatSession.buildSessionId("1", "2", "group "));
    }

    // ---------- compareUserId ----------

    @Test
    void 数字ID按数值比较() {
        assertTrue(ImChatSession.compareUserId("9", "10") < 0);
        assertTrue(ImChatSession.compareUserId("10", "9") > 0);
        assertEquals(0, ImChatSession.compareUserId("10", "10"));
    }

    @Test
    void 字符串ID按字典序比较() {
        assertTrue(ImChatSession.compareUserId("abc", "abd") < 0);
        assertTrue(ImChatSession.compareUserId("abd", "abc") > 0);
    }

    @Test
    void 混合ID退化为字符串比较() {
        assertTrue(ImChatSession.compareUserId("10", "abc") < 0);
        assertTrue(ImChatSession.compareUserId("abc", "10") > 0);
    }

    @Test
    void 前导零数值相等返回零() {
        assertEquals(0, ImChatSession.compareUserId("007", "7"));
    }

    @Test
    void null入参抛NullPointerException() {
        // 空值拦截在 buildSessionId 一侧，compareUserId 本身保持原样不做防御
        assertThrows(NullPointerException.class, () -> ImChatSession.compareUserId(null, "1"));
        assertThrows(NullPointerException.class, () -> ImChatSession.compareUserId("1", null));
    }
}
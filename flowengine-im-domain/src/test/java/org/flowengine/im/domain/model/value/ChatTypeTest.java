package org.flowengine.im.domain.model.value;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 聊天类型归一化的领域测试。
 *
 * <p>fromRawType 原样承接 ImMessageApplicationServiceImpl.normalizeChatType 的口径
 * （大小写敏感、认 groupchat 别名），与既有 fromCode（大小写不敏感、不认 groupchat）
 * 是两套刻意并存的口径。本测试锁住两者差异，防止后续被「顺手统一」而改变对外行为。
 */
@Tag("dev")
@Tag("local")
class ChatTypeTest {

    @Test
    void group与groupchat归一为群聊() {
        assertTrue(ChatType.fromRawType("group").isGroup());
        assertTrue(ChatType.fromRawType("groupchat").isGroup());
        assertEquals("group", ChatType.fromRawType("groupchat").code());
    }

    @Test
    void friend与null及空串归一为私聊() {
        assertTrue(ChatType.fromRawType("friend").isFriend());
        assertTrue(ChatType.fromRawType(null).isFriend());
        assertTrue(ChatType.fromRawType("").isFriend());
    }

    @Test
    void 未知类型回落私聊() {
        assertTrue(ChatType.fromRawType("unknown").isFriend());
        assertTrue(ChatType.fromRawType("groupchat2").isFriend());
    }

    @Test
    void 大小写敏感大写与混合大小写按私聊() {
        assertTrue(ChatType.fromRawType("GROUP").isFriend());
        assertTrue(ChatType.fromRawType("Group").isFriend());
        assertTrue(ChatType.fromRawType("GROUPCHAT").isFriend());
        assertTrue(ChatType.fromRawType("groupChat").isFriend());
    }

    @Test
    void 前后空白不裁剪按私聊() {
        assertTrue(ChatType.fromRawType(" group").isFriend());
        assertTrue(ChatType.fromRawType("group ").isFriend());
    }

    @Test
    void 归一化code与原应用层口径逐字一致() {
        String[] inputs = {null, "", "group", "groupchat", "friend", "GROUP", "Group",
                " group", "group ", "unknown", "FRIEND", "groupchat "};
        for (String type : inputs) {
            String expected = "group".equals(type) || "groupchat".equals(type) ? "group" : "friend";
            assertEquals(expected, ChatType.fromRawType(type).code());
        }
    }

    @Test
    void 与fromCode的口径差异锁定() {
        // fromCode 大小写不敏感且不认 groupchat；fromRawType 相反。两套口径不可合并
        assertTrue(ChatType.fromCode("GROUP").isGroup());
        assertFalse(ChatType.fromRawType("GROUP").isGroup());
        assertTrue(ChatType.fromCode("groupchat").isFriend());
        assertTrue(ChatType.fromRawType("groupchat").isGroup());
    }
}
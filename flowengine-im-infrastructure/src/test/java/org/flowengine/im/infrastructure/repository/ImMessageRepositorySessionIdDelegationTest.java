package org.flowengine.im.infrastructure.repository;

import org.flowengine.im.domain.model.aggregate.ImChatSession;
import org.flowengine.im.infrastructure.mapper.ImMessageMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261212 R6-6：ImMessageRepositoryImpl 私聊会话 ID 派生委托
 * {@link ImChatSession#buildSessionId} 的等价性对照测试。
 *
 * <p>委托前仓储私有 compareUserId + 下划线拼接与领域实现逐字等价；
 * 本测试用 findHistory / findHistoryAfter 实际传给 Mapper 的 sessionId
 * 与领域方法返回值逐一对照，锁住委托不改历史查询口径。
 * 领域规则本身的边界覆盖见 ImChatSessionTest（cec444529，25 例）。
 *
 * <p>仓储特有口径（sessionId 直通 / 越权拒绝 / 空值回退）不在委托范围，
 * 一并在此锁定，防止后续误把整个 resolveSessionId 搬进领域。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ImMessageRepositorySessionIdDelegationTest {

    @Mock
    private ImMessageMapper mapper;

    private ImMessageRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new ImMessageRepositoryImpl(mapper);
    }

    /** 走 beforeMsgId 分支，避免触发数字 ID 的参与人兜底查询，直接捕获 sessionId。 */
    private String capturedSessionId(String userId, String requestId, String chatType) {
        repository.findHistory(userId, requestId, chatType, "m0", 10);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(mapper).selectHistory(captor.capture(), eq("m0"), eq(10), eq(userId));
        return captor.getValue();
    }

    // ---------- 委托分支：与 ImChatSession.buildSessionId 逐一对照 ----------

    @Test
    void 数字ID按数值序派生与领域一致() {
        String actual = capturedSessionId("200", "100", "friend");
        assertEquals("100_200", actual);
        assertEquals(ImChatSession.buildSessionId("200", "100", "friend"), actual);
    }

    @Test
    void 字符串ID按字典序派生与领域一致() {
        String actual = capturedSessionId("b", "a", "friend");
        assertEquals("a_b", actual);
        assertEquals(ImChatSession.buildSessionId("b", "a", "friend"), actual);
    }

    @Test
    void 数字与字符串混合退化为字典序与领域一致() {
        String actual = capturedSessionId("100", "abc", "friend");
        assertEquals(ImChatSession.buildSessionId("100", "abc", "friend"), actual);
    }

    @Test
    void 超出Long范围的数字ID按BigInteger比较与领域一致() {
        // 命中即返回，避开数字 ID 的参与人兜底（Long.parseLong 装不下 21 位，属既有口径）
        when(mapper.selectHistory(any(), eq("m0"), eq(10), any()))
                .thenReturn(java.util.List.of(new org.flowengine.im.infrastructure.persistence.po.ImMessagePO()));
        String actual = capturedSessionId("100000000000000000000", "99999999999999999999", "friend");
        assertEquals(ImChatSession.buildSessionId("100000000000000000000", "99999999999999999999", "friend"), actual);
    }

    @Test
    void 缺口补拉同样委托领域派生() {
        repository.findHistoryAfter("200", "100", "friend", "m9", 10);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(mapper).selectHistoryAfter(captor.capture(), eq("m9"), eq(10), eq("200"));
        assertEquals(ImChatSession.buildSessionId("200", "100", "friend"), captor.getValue());
    }

    // ---------- 仓储特有口径：不委托，保持原行为 ----------

    @Test
    void 群聊与groupchat别名直接用群ID() {
        assertEquals("g1", capturedSessionId("1", "g1", "group"));
    }

    @Test
    void groupchat别名按群聊直通() {
        repository.findHistory("1", "g1", "groupchat", "m0", 10);
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(mapper).selectHistory(captor.capture(), eq("m0"), eq(10), eq("1"));
        assertEquals("g1", captor.getValue());
    }

    @Test
    void 含本人的sessionId原样直通_左参与人() {
        assertEquals("100_200", capturedSessionId("100", "100_200", "friend"));
    }

    @Test
    void 含本人的sessionId原样直通_右参与人() {
        assertEquals("100_200", capturedSessionId("200", "100_200", "friend"));
    }

    @Test
    void 非本人sessionId拒绝直通并按对方ID重新派生() {
        String actual = capturedSessionId("300", "100_200", "friend");
        assertEquals(ImChatSession.buildSessionId("300", "100_200", "friend"), actual);
    }

    @Test
    void requestId空白返回null() {
        assertNull(capturedSessionId("100", " ", "friend"));
    }

    @Test
    void userId为空时普通requestId原样透传() {
        // 领域 buildSessionId 此场景返回 null；仓储历史查询口径保留透传，刻意不委托
        assertEquals("abc", capturedSessionId("", "abc", "friend"));
    }

    @Test
    void userId为null且非本人sessionId返回null() {
        assertNull(capturedSessionId(null, "100_200", "friend"));
    }
}
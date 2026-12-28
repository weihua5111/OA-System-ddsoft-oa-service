package org.flowengine.im.infrastructure.repository;

import org.flowengine.im.infrastructure.mapper.ImMessageMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessagePO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 会话 seq（20261227 起 DB 事务内原子取号）+ clientMsgId 真查。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ImMessageRepositorySeqAndIdempotencyTest {

    @Mock
    private ImMessageMapper mapper;

    private ImMessageRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new ImMessageRepositoryImpl(mapper);
    }

    @Test
    void findByClientMsgIdReturnsDomain() {
        ImMessagePO po = new ImMessagePO();
        po.setId("server-uuid");
        po.setClientMsgId("client-1");
        po.setFromUserId(1L);
        po.setToUserId(2L);
        po.setChatType("friend");
        po.setContent("hi");
        when(mapper.selectByClientMsgId("client-1")).thenReturn(po);

        Optional<?> found = repository.findByClientMsgId("client-1");
        assertTrue(found.isPresent());
        verify(mapper).selectByClientMsgId("client-1");
    }

    @Test
    void findByClientMsgIdBlankEmpty() {
        assertTrue(repository.findByClientMsgId("").isEmpty());
        verifyNoInteractions(mapper);
    }

    @Test
    void getNextConversationSeqUsesDbAtomicSeq() {
        when(mapper.nextSessionSeq("s1")).thenReturn(42L);

        assertEquals(42L, repository.getNextConversationSeq("s1"));
        verify(mapper).nextSessionSeq("s1");
    }

    @Test
    void getNextConversationSeqBlankReturnsOne() {
        assertEquals(1L, repository.getNextConversationSeq(" "));
        verifyNoInteractions(mapper);
    }

    @Test
    void getNextConversationSeqFailsWhenDbReturnsNonPositive() {
        when(mapper.nextSessionSeq("s2")).thenReturn(0L);

        assertThrows(IllegalStateException.class, () -> repository.getNextConversationSeq("s2"));
    }

    /**
     * 回归：并发重发自旋重查 selectByClientMsgId 时必须清理 MyBatis 一级缓存（flushCache=TRUE），
     * 否则同一事务/SqlSession 内首次查空的缓存结果会一直复用，永远看不到对手已提交的消息，
     * 并发重复请求全部被误报「重复的消息请求」。
     */
    @Test
    void selectByClientMsgIdFlushesLocalCacheForSpinRequery() throws Exception {
        var method = ImMessageMapper.class.getMethod("selectByClientMsgId", String.class);
        var options = method.getAnnotation(org.apache.ibatis.annotations.Options.class);
        assertNotNull(options, "selectByClientMsgId 必须标注 @Options(flushCache = TRUE)");
        assertEquals(org.apache.ibatis.annotations.Options.FlushCachePolicy.TRUE, options.flushCache(),
                "自旋重查必须清理 MyBatis 一级缓存，否则读不到并发对手刚提交的消息");
    }
}

package org.flowengine.im.infrastructure.repository;

import org.flowengine.im.infrastructure.mapper.ImMessageMapper;
import org.flowengine.im.infrastructure.persistence.po.ImMessagePO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * 会话 seq Redis INCR + clientMsgId 真查。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class ImMessageRepositorySeqAndIdempotencyTest {

    @Mock
    private ImMessageMapper mapper;

    @Mock
    private StringRedisTemplate stringRedisTemplate;

    @Mock
    private ValueOperations<String, String> valueOperations;

    private ImMessageRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new ImMessageRepositoryImpl(mapper);
        ReflectionTestUtils.setField(repository, "stringRedisTemplate", stringRedisTemplate);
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
    void getNextConversationSeqUsesRedisIncr() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(stringRedisTemplate.hasKey("im:conv:seq:s1")).thenReturn(true);
        when(valueOperations.increment("im:conv:seq:s1")).thenReturn(42L);

        assertEquals(42L, repository.getNextConversationSeq("s1"));
        verify(valueOperations).increment("im:conv:seq:s1");
        verify(mapper, never()).selectMaxConversationSeq(anyString());
    }

    @Test
    void getNextConversationSeqFallsBackToDbWhenRedisFails() {
        when(stringRedisTemplate.hasKey(anyString())).thenThrow(new RuntimeException("down"));
        when(mapper.selectMaxConversationSeq("s2")).thenReturn(7L);

        assertEquals(8L, repository.getNextConversationSeq("s2"));
    }
}

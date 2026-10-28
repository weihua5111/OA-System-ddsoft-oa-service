package org.flowengine.application.im.service.impl;

import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.repository.ImGroupMemberRepository;
import org.flowengine.infrastructure.im.config.ImRealtimePushService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.SetOperations;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImTypingServiceImplTest {

    @Mock
    private StringRedisTemplate stringRedisTemplate;
    @Mock
    private ValueOperations<String, String> valueOperations;
    @Mock
    private SetOperations<String, String> setOperations;
    @Mock
    private ImRealtimePushService realtimePushService;
    @Mock
    private ImGroupMemberRepository groupMemberRepository;

    private ImTypingServiceImpl typingService;

    @BeforeEach
    void setUp() {
        typingService = new ImTypingServiceImpl(stringRedisTemplate, realtimePushService, groupMemberRepository);
    }

    @Test
    void startTypingFriendStoresRedisAndPushesPeer() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(stringRedisTemplate.opsForSet()).thenReturn(setOperations);

        typingService.startTyping("100", "200", "friend");

        verify(valueOperations).set(eq("im:typing:friend:200:100"), anyString(), eq(5L), eq(TimeUnit.SECONDS));
        verify(setOperations).add("im:typing:idx:friend:200", "100");
        verify(realtimePushService).pushTypingEvent("200", "100", "friend", true, "100");
    }

    @Test
    void stopTypingFriendDeletesAndPushesStop() {
        when(stringRedisTemplate.opsForSet()).thenReturn(setOperations);
        typingService.stopTyping("100", "200", "friend");

        verify(stringRedisTemplate).delete("im:typing:friend:200:100");
        verify(setOperations).remove("im:typing:idx:friend:200", "100");
        verify(realtimePushService).pushTypingEvent("200", "100", "friend", false, "100");
    }

    @Test
    void startTypingGroupPushesOtherMembers() {
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(stringRedisTemplate.opsForSet()).thenReturn(setOperations);
        ImGroupMember m1 = mock(ImGroupMember.class);
        ImGroupMember m2 = mock(ImGroupMember.class);
        ImGroupMember m3 = mock(ImGroupMember.class);
        // 20261028-chenweihua：ImGroupMember.userId 已对齐库列 bigint，改为 Long 口径 mock。
        when(m1.getUserId()).thenReturn(100L);
        when(m2.getUserId()).thenReturn(200L);
        when(m3.getUserId()).thenReturn(300L);
        when(groupMemberRepository.findByGroupId("g1")).thenReturn(List.of(m1, m2, m3));

        typingService.startTyping("100", "g1", "group");

        verify(valueOperations).set(eq("im:typing:group:g1:100"), anyString(), eq(5L), eq(TimeUnit.SECONDS));
        verify(realtimePushService).pushTypingEvent("200", "100", "group", true, "g1");
        verify(realtimePushService).pushTypingEvent("300", "100", "group", true, "g1");
        verify(realtimePushService, never()).pushTypingEvent(eq("100"), anyString(), anyString(), anyBoolean(), anyString());
    }

    @Test
    void getTypingUsersExcludesSelf() {
        when(stringRedisTemplate.opsForSet()).thenReturn(setOperations);
        when(setOperations.members("im:typing:idx:friend:200")).thenReturn(Set.of("100", "200"));
        when(stringRedisTemplate.opsForValue()).thenReturn(valueOperations);
        when(valueOperations.get("im:typing:friend:200:100")).thenReturn("12345");

        Map<String, Long> result = typingService.getTypingUsers("200", "200", "friend");

        assertEquals(1, result.size());
        assertEquals(12345L, result.get("100"));
        assertFalse(result.containsKey("200"));
    }

    @Test
    void startTypingIgnoresBlankIds() {
        typingService.startTyping("", "200", "friend");
        typingService.startTyping("100", " ", "friend");
        verifyNoInteractions(stringRedisTemplate, realtimePushService);
    }
}

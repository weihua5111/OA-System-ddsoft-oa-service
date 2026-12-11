package org.flowengine.application.im.service;

import org.flowengine.im.domain.repository.ImAutoWelcomeWordRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

/**
 * 20261212 R6-7：ImAutoWelcomeService 行为锁定测试（端口化前先写先绿）。
 *
 * <p>锁住空态返回 null、取首条 welcomeWord 的口径。端口化只换 mock 目标
 * （ImAutoWelcomeMapper → ImAutoWelcomeWordRepository 端口），断言不变；
 * 「多行取首行」的查询口径随逻辑下沉由 ImAutoWelcomeWordRepositoryImplTest 锁定。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImAutoWelcomeServiceTest {

    @Mock
    private ImAutoWelcomeWordRepository welcomeWordRepository;

    private ImAutoWelcomeService service;

    @BeforeEach
    void setUp() {
        service = new ImAutoWelcomeService(welcomeWordRepository);
    }

    @Test
    void firstWelcomeEmptyReturnsNull() {
        when(welcomeWordRepository.findWelcomeWord("u1", "first")).thenReturn(null);
        assertNull(service.getFirstWelcome("u1"));
    }

    @Test
    void friendWelcomeEmptyReturnsNull() {
        when(welcomeWordRepository.findWelcomeWord("u1", "friend")).thenReturn(null);
        assertNull(service.getFriendWelcome("u1"));
    }

    @Test
    void firstWelcomeReturnsHeadRowWord() {
        when(welcomeWordRepository.findWelcomeWord("u1", "first")).thenReturn("你好");
        assertEquals("你好", service.getFirstWelcome("u1"));
    }

    @Test
    void friendWelcomeReturnsHeadRowWord() {
        when(welcomeWordRepository.findWelcomeWord("u1", "friend")).thenReturn("欢迎加好友");
        assertEquals("欢迎加好友", service.getFriendWelcome("u1"));
    }
}
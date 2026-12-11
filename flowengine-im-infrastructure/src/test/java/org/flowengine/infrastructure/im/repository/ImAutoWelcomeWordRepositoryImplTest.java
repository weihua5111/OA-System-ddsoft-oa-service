package org.flowengine.infrastructure.im.repository;

import org.flowengine.infrastructure.im.mapper.ImAutoWelcomeMapper;
import org.flowengine.infrastructure.im.po.ImAutoWelcomePO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261212 R6-7：ImAutoWelcomeWordRepositoryImpl 适配器测试。
 *
 * <p>锁住自 ImAutoWelcomeService 原样平移的查询口径：空列表返回 null、
 * 多行取首行 welcomeWord（原服务级「多行取首行」断言随逻辑下沉至此）、每次调用单次查库。
 * 查询条件（userId + welcomeType + isOpen=1 + LIMIT 1）逐字平移，见适配器实现。</p>
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImAutoWelcomeWordRepositoryImplTest {

    @Mock
    private ImAutoWelcomeMapper welcomeMapper;

    private ImAutoWelcomeWordRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new ImAutoWelcomeWordRepositoryImpl(welcomeMapper);
    }

    private static ImAutoWelcomePO po(String word) {
        ImAutoWelcomePO po = new ImAutoWelcomePO();
        po.setWelcomeWord(word);
        return po;
    }

    @Test
    void emptyListReturnsNull() {
        when(welcomeMapper.selectList(any())).thenReturn(List.of());
        assertNull(repository.findWelcomeWord("u1", "first"));
        verify(welcomeMapper, times(1)).selectList(any());
    }

    @Test
    void multipleRowsReturnHeadRowWord() {
        when(welcomeMapper.selectList(any()))
            .thenReturn(List.of(po("你好"), po("第二条")));
        assertEquals("你好", repository.findWelcomeWord("u1", "first"));
    }

    @Test
    void friendTypeReturnsHeadRowWord() {
        when(welcomeMapper.selectList(any()))
            .thenReturn(List.of(po("欢迎加好友"), po("第二条")));
        assertEquals("欢迎加好友", repository.findWelcomeWord("u1", "friend"));
    }
}
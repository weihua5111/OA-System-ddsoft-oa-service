package org.flowengine.application.im.service;

import org.flowengine.im.domain.model.aggregate.ImAutoReplySetting;
import org.flowengine.im.domain.repository.ImAutoReplyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * 20261212 R6-7：ImAutoReplyApplicationService 行为锁定测试（端口化前先写先绿）。
 *
 * <p>锁住匹配口径：EXACT 全等忽略大小写、非 EXACT 一律 trim+小写后 contains、
 * 列表顺序即优先级（首个命中即返回）、空白关键字行跳过、未知/空 matchMode 回落 fuzzy、
 * 按用户本地缓存（evictCache 后重新加载）。端口化只换 mock 目标
 * （ImAutoReplySettingMapper → ImAutoReplyRepository 端口），断言不变。
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImAutoReplyApplicationServiceTest {

    @Mock
    private ImAutoReplyRepository replyRepository;

    private ImAutoReplyApplicationService service;

    @BeforeEach
    void setUp() {
        service = new ImAutoReplyApplicationService(replyRepository);
    }

    private static ImAutoReplySetting setting(String keyword, String content, String matchMode) {
        ImAutoReplySetting setting = new ImAutoReplySetting();
        setting.setKeyword(keyword);
        setting.setReplyContent(content);
        setting.setMatchMode(matchMode);
        return setting;
    }

    @Test
    void nullQuestionReturnsNullWithoutQuery() {
        assertNull(service.matchReply("u1", null));
        verifyNoInteractions(replyRepository);
    }

    @Test
    void blankQuestionReturnsNullWithoutQuery() {
        assertNull(service.matchReply("u1", "   "));
        verifyNoInteractions(replyRepository);
    }

    @Test
    void exactMatchIgnoresCase() {
        when(replyRepository.findOpenByCreatorOrderByPriorityAsc("u1"))
            .thenReturn(List.of(setting("Hello", "reply-hello", "exact")));
        assertEquals("reply-hello", service.matchReply("u1", "hELLo"));
    }

    @Test
    void exactMatchRequiresFullEquality() {
        when(replyRepository.findOpenByCreatorOrderByPriorityAsc("u1"))
            .thenReturn(List.of(setting("Hello", "reply-hello", "exact")));
        assertNull(service.matchReply("u1", "hello world"));
    }

    @Test
    void fuzzyMatchContainsAfterTrimAndLowercase() {
        when(replyRepository.findOpenByCreatorOrderByPriorityAsc("u1"))
            .thenReturn(List.of(setting("World", "reply-world", "fuzzy")));
        assertEquals("reply-world", service.matchReply("u1", "  Hello WORLD  "));
    }

    @Test
    void firstMatchingRuleWins() {
        when(replyRepository.findOpenByCreatorOrderByPriorityAsc("u1"))
            .thenReturn(List.of(setting("hi", "A", "fuzzy"), setting("h", "B", "fuzzy")));
        assertEquals("A", service.matchReply("u1", "hi"));
    }

    @Test
    void blankKeywordRowsAreSkipped() {
        when(replyRepository.findOpenByCreatorOrderByPriorityAsc("u1"))
            .thenReturn(List.of(setting(null, "X", "fuzzy"), setting("", "Y", "fuzzy"),
                setting("   ", "Z", "fuzzy"), setting("ok", "C", "fuzzy")));
        assertEquals("C", service.matchReply("u1", "ok"));
    }

    @Test
    void unknownMatchModeFallsBackToFuzzy() {
        when(replyRepository.findOpenByCreatorOrderByPriorityAsc("u1"))
            .thenReturn(List.of(setting("ell", "reply-ell", "weird")));
        assertEquals("reply-ell", service.matchReply("u1", "hello"));
    }

    @Test
    void nullMatchModeFallsBackToFuzzy() {
        when(replyRepository.findOpenByCreatorOrderByPriorityAsc("u1"))
            .thenReturn(List.of(setting("ell", "reply-ell", null)));
        assertEquals("reply-ell", service.matchReply("u1", "hello"));
    }

    @Test
    void rulesAreCachedPerUser() {
        when(replyRepository.findOpenByCreatorOrderByPriorityAsc("u1"))
            .thenReturn(List.of(setting("hi", "A", "fuzzy")));
        assertEquals("A", service.matchReply("u1", "hi"));
        assertEquals("A", service.matchReply("u1", "hi"));
        verify(replyRepository, times(1)).findOpenByCreatorOrderByPriorityAsc("u1");
    }

    @Test
    void evictCacheForcesReload() {
        when(replyRepository.findOpenByCreatorOrderByPriorityAsc("u1"))
            .thenReturn(List.of(setting("hi", "A", "fuzzy")));
        assertEquals("A", service.matchReply("u1", "hi"));
        service.evictCache("u1");
        assertEquals("A", service.matchReply("u1", "hi"));
        verify(replyRepository, times(2)).findOpenByCreatorOrderByPriorityAsc("u1");
    }
}
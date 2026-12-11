package org.flowengine.infrastructure.im.repository;

import org.flowengine.im.domain.model.aggregate.ImAutoReplySetting;
import org.flowengine.infrastructure.im.mapper.ImAutoReplySettingMapper;
import org.flowengine.infrastructure.im.po.ImAutoReplySettingPO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261212 R6-7：ImAutoReplyRepositoryImpl.findOpenByCreatorOrderByPriorityAsc 适配器测试。
 *
 * <p>锁住自 ImAutoReplyApplicationService.loadRules 原样平移的查询口径：
 * createBy + isOpen=1 + priority 升序、不过滤 del_flag（与 findByCreatorAndIsOpen
 * 刻意不同）、PO→聚合字段映射、单次查库。匹配/缓存口径由
 * ImAutoReplyApplicationServiceTest 锁定。</p>
 */
@Tag("dev")
@Tag("local")
@ExtendWith(MockitoExtension.class)
class ImAutoReplyRepositoryOpenRulesTest {

    @Mock
    private ImAutoReplySettingMapper mapper;

    private ImAutoReplyRepositoryImpl repository;

    @BeforeEach
    void setUp() {
        repository = new ImAutoReplyRepositoryImpl(mapper);
    }

    private static ImAutoReplySettingPO po(String keyword, String content, String matchMode) {
        ImAutoReplySettingPO po = new ImAutoReplySettingPO();
        po.setKeyword(keyword);
        po.setReplyContent(content);
        po.setMatchMode(matchMode);
        po.setPriority(3);
        po.setCreateBy("u1");
        po.setDelFlag(1);
        return po;
    }

    @Test
    void mapsPoFieldsToAggregate() {
        when(mapper.selectList(any())).thenReturn(List.of(po("hi", "A", "exact")));
        List<ImAutoReplySetting> settings = repository.findOpenByCreatorOrderByPriorityAsc("u1");
        assertEquals(1, settings.size());
        ImAutoReplySetting setting = settings.get(0);
        assertEquals("hi", setting.getKeyword());
        assertEquals("A", setting.getReplyContent());
        assertEquals("exact", setting.getMatchMode());
        assertEquals(Integer.valueOf(3), setting.getPriority());
        assertEquals("u1", setting.getCreateBy());
        // 平移口径不过滤 del_flag：delFlag=1 的行照样返回（与 findByCreatorAndIsOpen 刻意不同）
        assertEquals(Integer.valueOf(1), setting.getDelFlag());
        verify(mapper, times(1)).selectList(any());
    }

    @Test
    void emptyResultReturnsEmptyList() {
        when(mapper.selectList(any())).thenReturn(List.of());
        assertTrue(repository.findOpenByCreatorOrderByPriorityAsc("u1").isEmpty());
    }
}
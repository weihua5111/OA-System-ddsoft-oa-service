package org.flowengine.notice.application.service.impl;

import org.flowengine.notice.domain.model.entity.SysNoticeOptions;
import org.flowengine.notice.domain.repository.sys.SysOptionsRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261212-chenweihua
 * 用户选项服务行为锁定测试（重构前先锁当前行为）：
 * 无 id 走插入 / 有 id 走更新、批量只计成功条数、初始化先删后建。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SysNoticeOptionsServiceImplTest {

    @Mock
    private SysOptionsRepository optionsRepository;

    @InjectMocks
    private SysNoticeOptionsServiceImpl service;

    @Test
    void 无id走插入_null与空串() {
        when(optionsRepository.insert(any())).thenReturn(true);
        SysNoticeOptions nullId = new SysNoticeOptions();
        assertTrue(service.save(nullId));
        SysNoticeOptions emptyId = new SysNoticeOptions();
        emptyId.setId("");
        assertTrue(service.save(emptyId));
        verify(optionsRepository, org.mockito.Mockito.times(2)).insert(any());
        verify(optionsRepository, never()).updateById(any());
    }

    @Test
    void 有id走更新() {
        when(optionsRepository.updateById(any())).thenReturn(true);
        SysNoticeOptions o = new SysNoticeOptions();
        o.setId("opt-1");
        assertTrue(service.save(o));
        verify(optionsRepository).updateById(o);
        verify(optionsRepository, never()).insert(any());
    }

    @Test
    void 批量保存只计成功条数() {
        SysNoticeOptions a = new SysNoticeOptions();
        SysNoticeOptions b = new SysNoticeOptions();
        b.setId("opt-b");
        when(optionsRepository.insert(a)).thenReturn(true);
        when(optionsRepository.updateById(b)).thenReturn(false);
        assertEquals(1, service.batchSave(List.of(a, b)));
    }

    @Test
    void 初始化先删后建且恒返回true() {
        assertTrue(service.initUserOptions("9001", "1", "admin"));
        InOrder order = inOrder(optionsRepository);
        order.verify(optionsRepository).deleteByUserId("9001", "1");
        order.verify(optionsRepository).initFromModule("9001", "1", "admin");
    }
}
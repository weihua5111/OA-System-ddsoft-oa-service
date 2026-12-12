package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmStakeholder;
import org.flowengine.pm.domain.repository.PmStakeholderRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 干系人应用服务行为锁定（M4 pm P1 剥离前置）：
 * 权力/利益 1–5 方格刻度越界即拒、姓名必填、删除前存在性与权限门禁。
 * 剥离 MP 注解后本测试原样复跑。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmStakeholderApplicationServiceTest extends PmApplicationTestSupport {

    @Mock
    private PmStakeholderRepository stakeholderRepository;

    @InjectMocks
    private PmStakeholderApplicationService service;

    private static PmStakeholder valid() {
        PmStakeholder s = new PmStakeholder();
        s.setProjectId(PROJECT_ID);
        s.setName("张三");
        s.setInfluence(3);
        s.setInterest(3);
        return s;
    }

    @Test
    void insert_项目ID缺失拒绝() {
        PmStakeholder s = valid();
        s.setProjectId(null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.insert(s));
        assertEquals("项目ID不能为空", e.getMessage());
        verify(stakeholderRepository, never()).insert(any());
    }

    @Test
    void insert_姓名空白拒绝() {
        PmStakeholder s = valid();
        s.setName(" ");
        ServiceException e = assertThrows(ServiceException.class, () -> service.insert(s));
        assertEquals("干系人姓名不能为空", e.getMessage());
    }

    @Test
    void insert_影响力越界拒绝() {
        PmStakeholder s = valid();
        s.setInfluence(6);
        ServiceException e = assertThrows(ServiceException.class, () -> service.insert(s));
        assertEquals("影响力必须在 1–5 之间", e.getMessage());
    }

    @Test
    void insert_关注度缺失拒绝() {
        PmStakeholder s = valid();
        s.setInterest(null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.insert(s));
        assertEquals("关注度必须在 1–5 之间", e.getMessage());
    }

    @Test
    void update_刻度越界拒绝() {
        PmStakeholder existing = valid();
        existing.setId(30L);
        when(stakeholderRepository.selectById(30L)).thenReturn(existing);
        PmStakeholder cmd = new PmStakeholder();
        cmd.setId(30L);
        cmd.setInterest(0);
        ServiceException e = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals("关注度必须在 1–5 之间", e.getMessage());
        verify(stakeholderRepository, never()).updateById(any());
    }

    @Test
    void delete_空清单拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.delete(List.of()));
        assertEquals("请选择要删除的干系人", e.getMessage());
    }

    @Test
    void delete_记录不存在时文案逐字不变() {
        when(stakeholderRepository.selectByIds(List.of(30L))).thenReturn(List.of());
        ServiceException e = assertThrows(ServiceException.class, () -> service.delete(List.of(30L)));
        assertEquals("干系人不存在或已被删除", e.getMessage());
        verify(stakeholderRepository, never()).deleteByIds(any());
    }
}
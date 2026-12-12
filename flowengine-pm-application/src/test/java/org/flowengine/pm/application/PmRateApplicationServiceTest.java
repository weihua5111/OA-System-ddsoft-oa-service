package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmRate;
import org.flowengine.pm.domain.repository.PmRateRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 费率价目表应用服务行为锁定（M4 pm P1 剥离前置）：
 * 人/角色至少一项、费率>0、生效日必填、patch null 保留原值后按合并终态校验。
 * 剥离 MP 注解后本测试原样复跑。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmRateApplicationServiceTest extends PmApplicationTestSupport {

    @Mock
    private PmRateRepository rateRepository;

    @InjectMocks
    private PmRateApplicationService service;

    private static PmRate existing() {
        PmRate r = new PmRate();
        r.setId(5L);
        r.setUserId(2L);
        r.setRate(new BigDecimal("100"));
        r.setEffectiveFrom(LocalDate.of(2026, 1, 1));
        return r;
    }

    @Test
    void insert_人与角色都缺拒绝() {
        PmRate entity = new PmRate();
        entity.setRate(new BigDecimal("100"));
        ServiceException e = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertEquals("人员与角色至少填写一项", e.getMessage());
        verify(rateRepository, never()).insert(any());
    }

    @Test
    void insert_费率非正数拒绝() {
        PmRate entity = new PmRate();
        entity.setUserId(2L);
        entity.setRate(BigDecimal.ZERO);
        ServiceException e = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertEquals("费率必须大于 0", e.getMessage());
    }

    @Test
    void insert_生效日期缺失拒绝() {
        PmRate entity = new PmRate();
        entity.setUserId(2L);
        entity.setRate(new BigDecimal("100"));
        ServiceException e = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertEquals("生效日期不能为空", e.getMessage());
    }

    @Test
    void update_不存在时文案逐字不变() {
        when(rateRepository.selectById(5L)).thenReturn(null);
        PmRate cmd = new PmRate();
        cmd.setId(5L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals("费率不存在或已被删除", e.getMessage());
    }

    @Test
    void update_patch为null的字段保留原值且不写库() {
        when(rateRepository.selectById(5L)).thenReturn(existing());
        when(rateRepository.updateById(any())).thenReturn(1);
        PmRate cmd = new PmRate();
        cmd.setId(5L);
        cmd.setRate(new BigDecimal("50"));
        service.update(cmd);
        ArgumentCaptor<PmRate> captor = ArgumentCaptor.forClass(PmRate.class);
        verify(rateRepository).updateById(captor.capture());
        PmRate patch = captor.getValue();
        assertEquals(new BigDecimal("50"), patch.getRate());
        assertNull(patch.getUserId());
        assertNull(patch.getRoleCode());
        assertNull(patch.getEffectiveFrom());
        assertEquals("1", patch.getUpdateBy());
        assertNotNull(patch.getUpdateTime());
    }

    @Test
    void update_合并终态校验失败仍拒绝() {
        when(rateRepository.selectById(5L)).thenReturn(existing());
        PmRate cmd = new PmRate();
        cmd.setId(5L);
        cmd.setRate(new BigDecimal("-1"));
        ServiceException e = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals("费率必须大于 0", e.getMessage());
        verify(rateRepository, never()).updateById(any());
    }

    @Test
    void delete_空清单拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.delete(List.of()));
        assertEquals("请选择要删除的费率", e.getMessage());
    }
}
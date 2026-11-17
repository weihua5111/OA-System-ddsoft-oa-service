package org.flowengine.hr.application.core.support;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B0-T7 工号生成器单测（覆盖清单 #1）。
 * 钉住：年份+4 位流水；当年无记录从 0001；唯一冲突递增重试；跨年按新前缀重新取基数；
 * 非数字后缀/长度非 8 回退 0 起步（前端 Number() NaN 同口径）；9999 流水用尽中文拒绝。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrEmployeeNoGeneratorTest {

    @Mock
    private HrEmployeeProjectionRepository projectionRepository;

    @InjectMocks
    private HrEmployeeNoGenerator generator;

    @Test
    void 当年无记录_从0001起步() {
        when(projectionRepository.selectMaxEmployeeNoByPrefix("2026")).thenReturn(null);
        when(projectionRepository.existsEmployeeNo("20260001")).thenReturn(false);

        assertEquals("20260001", generator.nextEmployeeNo(2026));
        verify(projectionRepository).existsEmployeeNo("20260001");
    }

    @Test
    void 当年有记录_最大流水加一() {
        when(projectionRepository.selectMaxEmployeeNoByPrefix("2026")).thenReturn("20260041");
        when(projectionRepository.existsEmployeeNo("20260042")).thenReturn(false);

        assertEquals("20260042", generator.nextEmployeeNo(2026));
    }

    @Test
    void 唯一冲突_递增重试直到可用() {
        when(projectionRepository.selectMaxEmployeeNoByPrefix("2026")).thenReturn("20260007");
        when(projectionRepository.existsEmployeeNo("20260008")).thenReturn(true);
        when(projectionRepository.existsEmployeeNo("20260009")).thenReturn(true);
        when(projectionRepository.existsEmployeeNo("20260010")).thenReturn(false);

        assertEquals("20260010", generator.nextEmployeeNo(2026));
        verify(projectionRepository).existsEmployeeNo("20260008");
        verify(projectionRepository).existsEmployeeNo("20260009");
        verify(projectionRepository).existsEmployeeNo("20260010");
    }

    @Test
    void 跨年_按新年份前缀取基数_流水重置() {
        when(projectionRepository.selectMaxEmployeeNoByPrefix("2027")).thenReturn(null);
        when(projectionRepository.existsEmployeeNo("20270001")).thenReturn(false);

        assertEquals("20270001", generator.nextEmployeeNo(2027));
        verify(projectionRepository).selectMaxEmployeeNoByPrefix("2027");
        verify(projectionRepository, never()).selectMaxEmployeeNoByPrefix("2026");
    }

    @Test
    void 非数字后缀_回退0起步() {
        when(projectionRepository.selectMaxEmployeeNoByPrefix("2026")).thenReturn("2026AB12");
        when(projectionRepository.existsEmployeeNo("20260001")).thenReturn(false);

        assertEquals("20260001", generator.nextEmployeeNo(2026));
    }

    @Test
    void 长度非8的脏数据_回退0起步() {
        when(projectionRepository.selectMaxEmployeeNoByPrefix("2026")).thenReturn("2026001");
        when(projectionRepository.existsEmployeeNo("20260001")).thenReturn(false);

        assertEquals("20260001", generator.nextEmployeeNo(2026));
    }

    @Test
    void 流水用尽9999_中文业务异常_不再查存在() {
        when(projectionRepository.selectMaxEmployeeNoByPrefix("2026")).thenReturn("20269999");

        ServiceException ex = assertThrows(ServiceException.class, () -> generator.nextEmployeeNo(2026));
        assertTrue(ex.getMessage().contains("9999"), "应提示流水上限：" + ex.getMessage());
        verify(projectionRepository, never()).existsEmployeeNo(org.mockito.ArgumentMatchers.anyString());
    }
}
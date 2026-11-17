package org.flowengine.hr.application.core.support;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.domain.core.entity.HrSalaryHistory;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 20261117-chenweihua：B0-T7 纯工具规则单测（覆盖清单 #4 日期解析 / #9 薪资掩码 / 调薪基数）。
 * 钉住：薪资掩码固定「****」不按位打星（防量级推断）；null 保持空串、0 也算有值；
 * latestSalary 排除「绩效建议」来源、无记录回退 0；日期空白→null（清空语义）、非法→中文异常。
 */
@Tag("dev")
class HrMasksSalariesDatesTest {

    @Test
    void 薪资掩码_非空一律固定四星_不泄露位数() {
        assertEquals("****", HrMasks.salary(new BigDecimal("12345.67")));
        assertEquals("****", HrMasks.salary(BigDecimal.ZERO), "0 也算有值，必须掩码");
        assertEquals("****", HrMasks.salary(new BigDecimal("8")));
    }

    @Test
    void 薪资掩码_null保持空串() {
        assertEquals("", HrMasks.salary(null));
    }

    @Test
    void 最新定薪_排除绩效建议_取最后一条真源() {
        HrSalaryHistory base = history("9001", "12000");
        HrSalaryHistory suggestion = history("绩效建议", "99999");
        assertEquals(new BigDecimal("12000"), HrSalaries.latestSalary(List.of(base, suggestion)),
                "绩效建议行只是建议投影，不参与最新定薪判定");
    }

    @Test
    void 最新定薪_无记录或全建议_回退0() {
        assertEquals(BigDecimal.ZERO, HrSalaries.latestSalary(null));
        assertEquals(BigDecimal.ZERO, HrSalaries.latestSalary(List.of()));
        assertEquals(BigDecimal.ZERO, HrSalaries.latestSalary(List.of(history("绩效建议", "8888"))));
    }

    @Test
    void 最新定薪_多条真源_取列表末条() {
        assertEquals(new BigDecimal("15000"),
                HrSalaries.latestSalary(List.of(history("9001", "12000"), history("9002", "15000"))));
    }

    @Test
    void 日期解析_合法与空白() {
        assertEquals(LocalDate.of(2026, 3, 15), HrDates.parse("2026-03-15", "签署"));
        assertEquals(LocalDate.of(2026, 3, 15), HrDates.parse(" 2026-03-15 ", "签署"));
        assertNull(HrDates.parse(null, "到期"), "null 是可选日期清空语义");
        assertNull(HrDates.parse("  ", "到期"), "空白同为清空语义");
    }

    @Test
    void 日期解析_非法格式_中文业务异常() {
        assertEquals("签署日期格式非法，应为 yyyy-MM-dd：2026/03/15",
                assertThrows(ServiceException.class, () -> HrDates.parse("2026/03/15", "签署")).getMessage());
        assertThrows(ServiceException.class, () -> HrDates.parse("2026-13-01", "起始"));
    }

    private HrSalaryHistory history(String sourceDoc, String salary) {
        HrSalaryHistory h = new HrSalaryHistory();
        h.setSourceDoc(sourceDoc);
        h.setSalary(new BigDecimal(salary));
        return h;
    }
}
package org.flowengine.pm.domain.model.entity;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 工时归集成本测试：金额 HALF_UP 两位、摘要文案逐字（正常归集/红冲回退）、来源锚点。
 */
@Tag("dev")
class PmCostRecordTest {

    private PmWorklog worklog(String hours, Long redFlushOf) {
        PmWorklog w = new PmWorklog();
        w.setId(901L);
        w.setProjectId(100L);
        w.setWorkDate(LocalDate.of(2026, 12, 1));
        w.setHours(new BigDecimal(hours));
        w.setUserName("张三");
        w.setRedFlushOf(redFlushOf);
        return w;
    }

    @Test
    void 归集_金额两位四舍五入() {
        PmCostRecord cost = PmCostRecord.forWorklog(worklog("3", null), new BigDecimal("33.335"));
        assertEquals(new BigDecimal("100.01"), cost.getAmount());
    }

    @Test
    void 归集_摘要与来源锚点逐字() {
        PmCostRecord cost = PmCostRecord.forWorklog(worklog("4.0", null), new BigDecimal("100"));
        assertEquals("工时归集 张三 4h × 100", cost.getRemark());
        assertEquals("labor", cost.getSubject());
        assertEquals("worklog", cost.getSource());
        assertEquals(901L, cost.getSourceId());
        assertEquals(100L, cost.getProjectId());
        assertEquals(LocalDate.of(2026, 12, 1), cost.getCostDate());
        assertEquals(new BigDecimal("400.00"), cost.getAmount());
    }

    @Test
    void 红冲_负数成本回退且摘要标明() {
        PmCostRecord cost = PmCostRecord.forWorklog(worklog("-4", 900L), new BigDecimal("100"));
        assertEquals(new BigDecimal("-400.00"), cost.getAmount());
        assertEquals("红冲回退 张三 -4h × 100", cost.getRemark());
    }

    @Test
    void 零费率_金额为零仍落记录() {
        PmCostRecord cost = PmCostRecord.forWorklog(worklog("4", null), BigDecimal.ZERO);
        assertEquals(new BigDecimal("0.00"), cost.getAmount());
        assertEquals("工时归集 张三 4h × 0", cost.getRemark());
    }
}
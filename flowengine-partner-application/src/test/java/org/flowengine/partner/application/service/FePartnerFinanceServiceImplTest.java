package org.flowengine.partner.application.service;

import org.flowengine.partner.application.service.impl.FePartnerFinanceServiceImpl;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerFinance;
import org.flowengine.partner.domain.repository.FePartnerFinanceRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 伙伴财务健康应用服务契约口径测试（契约 05 卷 §5.10 finance / 附录 A.100.23，真源 demo/finance.ts）。
 * 20261116-chenweihua：钉住风险等级排序（risk→warn→healthy，同级负债率降序）、派生健康度填充、
 * 阈值边界（0.70/0.85 严格大于才进高档）、分页归一与 subList、空态。投影只读不调登录态。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class FePartnerFinanceServiceImplTest {

    private final FePartnerFinanceRepository financeRepo = mock(FePartnerFinanceRepository.class);
    private final FePartnerFinanceServiceImpl service = new FePartnerFinanceServiceImpl(financeRepo);

    @Test
    void 列表_风险等级排序_同级负债率降序() {
        FePartnerFinance healthy = fin(9004L, "1000", "100", "100", "1000", "100", "无保留意见");
        FePartnerFinance warn = fin(9003L, "1000", "750", "100", "1000", "100", "无保留意见");
        FePartnerFinance riskLowDebt = fin(9002L, "1000", "800", "-50", "1000", "100", "无保留意见");
        FePartnerFinance riskHighDebt = fin(9001L, "1000", "900", "100", "1000", "100", "无保留意见");
        when(financeRepo.selectByPartnerIds(any())).thenReturn(List.of(healthy, warn, riskLowDebt, riskHighDebt));

        PageResult<FePartnerFinance> r = service.pageFinance(1, 10);
        assertEquals(4L, r.getTotal());
        assertEquals(List.of(9001L, 9002L, 9003L, 9004L),
                r.getRows().stream().map(FePartnerFinance::getPartnerId).toList());
        FePartnerFinance top = r.getRows().get(0);
        assertEquals("risk", top.getLevel());
        assertEquals(0, top.getDebtRatio().compareTo(new BigDecimal("0.9")));
        assertEquals(71, top.getScore().intValue(), "round(35×0.45 + 100×0.35 + 100×0.2) = 71");
        assertFalse(top.getIssues().isEmpty());
        assertEquals("建议暂停常规授信，改用预付/现款结算或要求提供履约保函", top.getAdvice());
        FePartnerFinance last = r.getRows().get(3);
        assertEquals("healthy", last.getLevel());
        assertEquals(0, last.getProfitMargin().compareTo(new BigDecimal("0.1")));
        assertEquals("财务状况健康，按常规付款条件执行", last.getAdvice());
    }

    @Test
    void 边界_负债率等于阈值不进高档() {
        FePartnerFinance atWarn = fin(9001L, "1000", "700", "100", "1000", "100", "无保留意见");
        FePartnerFinance atRisk = fin(9002L, "1000", "850", "100", "1000", "100", "无保留意见");
        FePartnerFinance overWarn = fin(9003L, "1000", "701", "100", "1000", "100", "无保留意见");
        FePartnerFinance overRisk = fin(9004L, "1000", "851", "100", "1000", "100", "无保留意见");
        when(financeRepo.selectByPartnerIds(any())).thenReturn(List.of(atWarn, atRisk, overWarn, overRisk));

        PageResult<FePartnerFinance> r = service.pageFinance(1, 10);
        Map<Long, String> levels = new HashMap<>();
        for (FePartnerFinance f : r.getRows()) {
            levels.put(f.getPartnerId(), f.getLevel());
        }
        assertEquals("healthy", levels.get(9001L), "0.70 不 >0.70，无异常项 → healthy");
        assertEquals("warn", levels.get(9002L), "0.85 不 >0.85 不进 risk，但 >0.70 有偏高项 → warn");
        assertEquals("warn", levels.get(9003L), "0.701 >0.70 → warn");
        assertEquals("risk", levels.get(9004L), "0.851 >0.85 → risk");
    }

    @Test
    void 分页_归一与subList() {
        FePartnerFinance a = fin(9001L, "1000", "100", "100", "1000", "100", "无保留意见");
        FePartnerFinance b = fin(9002L, "1000", "100", "100", "1000", "100", "无保留意见");
        FePartnerFinance c = fin(9003L, "1000", "100", "100", "1000", "100", "无保留意见");
        when(financeRepo.selectByPartnerIds(any())).thenReturn(List.of(a, b, c));

        PageResult<FePartnerFinance> def = service.pageFinance(0, 0);
        assertEquals(1, def.getPageNum());
        assertEquals(10, def.getPageSize());
        assertEquals(3, def.getRows().size());
        assertEquals(3L, def.getTotal());

        PageResult<FePartnerFinance> p2 = service.pageFinance(2, 2);
        assertEquals(2, p2.getPageNum());
        assertEquals(2, p2.getPageSize());
        assertEquals(1, p2.getRows().size());
        assertEquals(9003L, p2.getRows().get(0).getPartnerId().longValue());
        assertEquals(3L, p2.getTotal());

        assertEquals(500, service.pageFinance(1, 9999).getPageSize());
    }

    @Test
    void 列表_空态() {
        when(financeRepo.selectByPartnerIds(any())).thenReturn(List.of());
        PageResult<FePartnerFinance> r = service.pageFinance(1, 10);
        assertEquals(0L, r.getTotal());
        assertTrue(r.getRows().isEmpty());
    }

    // ==================== 测试辅助 ====================

    private static FePartnerFinance fin(Long id, String assets, String liab, String cash,
                                        String revenue, String profit, String opinion) {
        return new FePartnerFinance().setPartnerId(id).setPeriod("2026-Q2")
                .setTotalAssets(new BigDecimal(assets)).setTotalLiabilities(new BigDecimal(liab))
                .setOperatingCashFlow(new BigDecimal(cash)).setRevenue(new BigDecimal(revenue))
                .setNetProfit(new BigDecimal(profit)).setAuditOpinion(opinion)
                .setAuditor("测试会计师事务所").setReportDate("2026-09-01");
    }
}
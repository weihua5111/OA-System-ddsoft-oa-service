package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.payroll.query.HrPayrollDetailQuery;
import org.flowengine.hr.application.payroll.service.impl.HrPayrollDetailApplicationServiceImpl;
import org.flowengine.hr.application.payroll.vo.HrPayrollDetailVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.repository.HrPayrollDetailRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T6 核算明细只读服务回归门（T3 审查 Minor-1 六服务零单测闭环）。
 * 钉住：receiptTime null→空串互映射（未签收）与已签收格式化 yyyy-MM-dd HH:mm:ss；
 * taxProcess/items JSON 整块原样透传（桥接归 VO 注解，JsonBlockRoundTripTest 已钉出参形状）；
 * listByUserMonth 工资条本人查询投影（T5 端点消费）；runId/userId/receipt 过滤透传与页参收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrPayrollDetailApplicationServiceImplTest {

    private static final Long DETAIL = 400L;
    private static final Long RUN = 300L;
    private static final Long USER = 1L;

    @Mock
    private HrPayrollDetailRepository payrollDetailRepository;

    @InjectMocks
    private HrPayrollDetailApplicationServiceImpl service;

    private HrPayrollDetail detail(Long id, LocalDateTime receiptTime) {
        HrPayrollDetail detail = new HrPayrollDetail();
        detail.setId(id);
        detail.setRunId(RUN);
        detail.setUserId(USER);
        detail.setGross(new BigDecimal("13000.00"));
        detail.setNet(new BigDecimal("10577.50"));
        detail.setTaxProcess("{\"cumulativeIncome\":13000,\"rate\":0.03}");
        detail.setItems("[{\"name\":\"基本工资\",\"amount\":10000,\"source\":\"定薪版本9\"}]");
        detail.setReceipt(receiptTime != null);
        detail.setReceiptTime(receiptTime);
        detail.setRevision(1);
        return detail;
    }

    @Test
    void page_未签收空串_已签收格式化_JSON整块透传() {
        HrPayrollDetail unsigned = detail(DETAIL, null);
        HrPayrollDetail signed = detail(401L, LocalDateTime.of(2026, 11, 30, 12, 5, 9));
        when(payrollDetailRepository.selectPage(eq(1), eq(10), any()))
                .thenReturn(PageResult.of(List.of(unsigned, signed), 2L, 1, 10));

        PageResult<HrPayrollDetailVo> page = service.page(1, 10, null);

        HrPayrollDetailVo first = page.getRows().get(0);
        assertEquals("", first.getReceiptTime(), "未签收 receiptTime null→空串互映射（T1 COMMENT）");
        assertEquals(Boolean.FALSE, first.getReceipt());
        assertEquals("{\"cumulativeIncome\":13000,\"rate\":0.03}", first.getTaxProcess(), "计税过程整块原样透传");
        assertEquals("[{\"name\":\"基本工资\",\"amount\":10000,\"source\":\"定薪版本9\"}]", first.getItems());
        assertEquals(new BigDecimal("10577.50"), first.getNet());
        assertEquals(1, first.getRevision(), "revision 出参保留（照 B1）");
        HrPayrollDetailVo second = page.getRows().get(1);
        assertEquals("2026-11-30 12:05:09", second.getReceiptTime(), "已签收格式化 yyyy-MM-dd HH:mm:ss");
        assertEquals(Boolean.TRUE, second.getReceipt());
    }

    @Test
    void page_过滤条件透传_页参收敛() {
        when(payrollDetailRepository.selectPage(eq(1), eq(500), any()))
                .thenReturn(PageResult.empty(1, 500));
        HrPayrollDetailQuery query = new HrPayrollDetailQuery();
        query.setRunId(RUN);
        query.setUserId(USER);
        query.setReceipt(Boolean.TRUE);

        service.page(-1, 9999, query);

        ArgumentCaptor<HrPayrollDetail> cc = ArgumentCaptor.forClass(HrPayrollDetail.class);
        verify(payrollDetailRepository).selectPage(eq(1), eq(500), cc.capture());
        assertEquals(RUN, cc.getValue().getRunId());
        assertEquals(USER, cc.getValue().getUserId());
        assertEquals(Boolean.TRUE, cc.getValue().getReceipt());
    }

    @Test
    void listByUserMonth_工资条本人查询_VO投影() {
        when(payrollDetailRepository.selectByUserMonth(USER, "2026-11"))
                .thenReturn(List.of(detail(DETAIL, null)));

        List<HrPayrollDetailVo> rows = service.listByUserMonth(USER, "2026-11");

        assertEquals(1, rows.size());
        assertEquals(DETAIL, rows.get(0).getId());
        assertEquals(USER, rows.get(0).getUserId());
        assertEquals("", rows.get(0).getReceiptTime());

        when(payrollDetailRepository.selectByUserMonth(USER, "2026-12")).thenReturn(List.of());
        assertTrue(service.listByUserMonth(USER, "2026-12").isEmpty(), "无明细空列表非 null");
    }

    @Test
    void detail_不存在或id空_拒绝() {
        when(payrollDetailRepository.selectById(DETAIL)).thenReturn(null);
        assertEquals("核算明细不存在或已删除",
                assertThrows(ServiceException.class, () -> service.detail(DETAIL)).getMessage());
        assertEquals("核算明细 id 不能为空",
                assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
    }
}

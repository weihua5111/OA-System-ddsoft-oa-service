package org.flowengine.hr.application.payroll.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.payroll.query.HrPayrollRunQuery;
import org.flowengine.hr.application.payroll.service.impl.HrPayrollRunApplicationServiceImpl;
import org.flowengine.hr.application.payroll.vo.HrPayrollRunVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.payroll.repository.HrPayrollRunRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B2-T6 核算单只读服务回归门（T3 审查 Minor-1 六服务零单测闭环）。
 * 重点钉死（T2 报告 §7.1 警示坑）：run VO createBy/createTime 显式回填——实体公共列 @JsonIgnore，
 * page/detail 出参若漏回填则前端列表创建人/时刻恒空，删掉 HrPayrollRunVo.from 回填行本用例必红。
 * 另钉：createTime 格式化 yyyy-MM-dd HH:mm:ss；paidTime/processInstanceId null→空串互映射（T1 COMMENT）；
 * scopeDeptIds JSON 整块原样透传；revision 出参保留；查询条件透传与页参收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrPayrollRunApplicationServiceImplTest {

    private static final Long RUN = 300L;

    @Mock
    private HrPayrollRunRepository payrollRunRepository;

    @InjectMocks
    private HrPayrollRunApplicationServiceImpl service;

    private HrPayrollRun run() {
        HrPayrollRun run = new HrPayrollRun();
        run.setId(RUN);
        run.setMonth("2026-11");
        run.setScopeDeptIds("[\"101\",\"102\"]");
        run.setStatus("calculated");
        run.setRevision(2);
        run.setRemark("11 月核算");
        run.setCreateBy("1001");
        run.setCreateTime(LocalDateTime.of(2026, 11, 17, 9, 30, 5));
        return run;
    }

    @Test
    void page_VO显式回填createBy与createTime_T2警示坑钉死() {
        when(payrollRunRepository.selectPage(eq(1), eq(10), any()))
                .thenReturn(PageResult.of(List.of(run()), 1L, 1, 10));

        PageResult<HrPayrollRunVo> page = service.page(1, 10, null);

        HrPayrollRunVo vo = page.getRows().get(0);
        assertEquals("1001", vo.getCreateBy(), "公共列 @JsonIgnore，VO 必须显式回填创建人（漏回填即红）");
        assertEquals("2026-11-17 09:30:05", vo.getCreateTime(), "createTime 格式化 yyyy-MM-dd HH:mm:ss（漏回填即红）");
        assertEquals("", vo.getPaidTime(), "未发放 paidTime null→空串互映射");
        assertEquals("", vo.getProcessInstanceId(), "审批预留 null→空串互映射");
        assertEquals("[\"101\",\"102\"]", vo.getScopeDeptIds(), "JSON 整块文本原样透传");
        assertEquals(2, vo.getRevision(), "revision 出参保留（照 B1）");
        assertEquals(RUN, vo.getId());
        assertEquals("calculated", vo.getStatus());
    }

    @Test
    void detail_已发放格式化与流程实例保留_createTime空安全() {
        HrPayrollRun run = run();
        run.setPaidTime(LocalDateTime.of(2026, 11, 30, 10, 0, 0));
        run.setProcessInstanceId("PI-2026-001");
        when(payrollRunRepository.selectById(RUN)).thenReturn(run);

        HrPayrollRunVo vo = service.detail(RUN);

        assertEquals("2026-11-30 10:00:00", vo.getPaidTime());
        assertEquals("PI-2026-001", vo.getProcessInstanceId());
        assertEquals("1001", vo.getCreateBy());
        assertEquals("2026-11-17 09:30:05", vo.getCreateTime());

        run.setCreateTime(null);
        assertNull(service.detail(RUN).getCreateTime(), "createTime null 空安全不 NPE（历史脏数据兜底）");
    }

    @Test
    void page_查询条件透传_页参收敛() {
        when(payrollRunRepository.selectPage(eq(1), eq(500), any()))
                .thenReturn(PageResult.empty(1, 500));
        HrPayrollRunQuery query = new HrPayrollRunQuery();
        query.setMonth("2026-11");
        query.setStatus("paid");
        query.setProcessInstanceId("PI-1");

        service.page(0, 9999, query);

        ArgumentCaptor<HrPayrollRun> cc = ArgumentCaptor.forClass(HrPayrollRun.class);
        verify(payrollRunRepository).selectPage(eq(1), eq(500), cc.capture());
        assertEquals("2026-11", cc.getValue().getMonth());
        assertEquals("paid", cc.getValue().getStatus());
        assertEquals("PI-1", cc.getValue().getProcessInstanceId());
    }

    @Test
    void detail_不存在或id空_拒绝() {
        when(payrollRunRepository.selectById(RUN)).thenReturn(null);
        assertEquals("核算单不存在或已删除",
                assertThrows(ServiceException.class, () -> service.detail(RUN)).getMessage());
        assertEquals("核算单 id 不能为空",
                assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
    }
}

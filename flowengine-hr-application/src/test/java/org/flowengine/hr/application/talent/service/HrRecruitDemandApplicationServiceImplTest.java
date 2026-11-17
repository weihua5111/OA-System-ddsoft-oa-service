package org.flowengine.hr.application.talent.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.hr.application.talent.query.HrRecruitDemandQuery;
import org.flowengine.hr.application.talent.service.impl.HrRecruitDemandApplicationServiceImpl;
import org.flowengine.hr.application.talent.vo.HrRecruitDemandVo;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrRecruitDemand;
import org.flowengine.hr.domain.talent.repository.HrJobPostingRepository;
import org.flowengine.hr.domain.talent.repository.HrRecruitDemandRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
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
 * 20261117-chenweihua：B3-T4 Minor-4 承接（T2 审查 createBy/createTime VO 出参断言，照 B2
 * HrPayrollRunApplicationServiceImplTest 先例）——实体公共列 @JsonIgnore，page/detail 出参
 * 若漏回填则前端列表创建人/时刻恒空，删掉 HrRecruitDemandVo.from 回填行本用例必红。
 * 另钉：createTime 格式化 yyyy-MM-dd HH:mm:ss；processInstanceId null→空串互映射（T1 COMMENT）；
 * revision 出参保留；查询条件透传与页参收敛。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrRecruitDemandApplicationServiceImplTest {

    private static final Long DEMAND = 100L;

    @Mock
    private HrRecruitDemandRepository recruitDemandRepository;

    @Mock
    private HrJobPostingRepository jobPostingRepository;

    @InjectMocks
    private HrRecruitDemandApplicationServiceImpl service;

    private HrRecruitDemand demand() {
        HrRecruitDemand demand = new HrRecruitDemand();
        demand.setId(DEMAND);
        demand.setDeptId(200L);
        demand.setPostId(300L);
        demand.setHeadcount(3);
        demand.setDeadline(LocalDate.of(2026, 12, 31));
        demand.setReason("业务扩张补充人手");
        demand.setOverReason("");
        demand.setStatus("draft");
        demand.setRevision(0);
        demand.setRemark("年底到岗");
        demand.setCreateBy("1001");
        demand.setCreateTime(LocalDateTime.of(2026, 11, 17, 9, 30, 5));
        return demand;
    }

    @Test
    void page_VO显式回填createBy与createTime_Minor4钉死() {
        when(recruitDemandRepository.selectPage(eq(1), eq(10), any()))
                .thenReturn(PageResult.of(List.of(demand()), 1L, 1, 10));

        PageResult<HrRecruitDemandVo> page = service.page(1, 10, null);

        HrRecruitDemandVo vo = page.getRows().get(0);
        assertEquals("1001", vo.getCreateBy(), "公共列 @JsonIgnore，VO 必须显式回填创建人（漏回填即红）");
        assertEquals("2026-11-17 09:30:05", vo.getCreateTime(), "createTime 格式化 yyyy-MM-dd HH:mm:ss（漏回填即红）");
        assertEquals("", vo.getProcessInstanceId(), "审批预留 null→空串互映射");
        assertEquals(0, vo.getRevision(), "revision 出参保留（照 B1）");
        assertEquals(DEMAND, vo.getId());
        assertEquals(200L, vo.getDeptId());
        assertEquals(300L, vo.getPostId());
        assertEquals(3, vo.getHeadcount());
        assertEquals(LocalDate.of(2026, 12, 31), vo.getDeadline());
        assertEquals("draft", vo.getStatus());
        assertEquals(1L, page.getTotal());
    }

    @Test
    void detail_VO回填与流程实例保留_createTime空安全() {
        HrRecruitDemand demand = demand();
        demand.setProcessInstanceId("PI-2026-001");
        when(recruitDemandRepository.selectById(DEMAND)).thenReturn(demand);

        HrRecruitDemandVo vo = service.detail(DEMAND);

        assertEquals("PI-2026-001", vo.getProcessInstanceId());
        assertEquals("1001", vo.getCreateBy());
        assertEquals("2026-11-17 09:30:05", vo.getCreateTime());

        demand.setCreateTime(null);
        assertNull(service.detail(DEMAND).getCreateTime(), "createTime null 空安全不 NPE（历史脏数据兜底）");
    }

    @Test
    void page_查询条件透传_页参收敛() {
        when(recruitDemandRepository.selectPage(eq(1), eq(500), any()))
                .thenReturn(PageResult.empty(1, 500));
        HrRecruitDemandQuery query = new HrRecruitDemandQuery();
        query.setDeptId(200L);
        query.setPostId(300L);
        query.setStatus("recruiting");

        service.page(0, 9999, query);

        ArgumentCaptor<HrRecruitDemand> cc = ArgumentCaptor.forClass(HrRecruitDemand.class);
        verify(recruitDemandRepository).selectPage(eq(1), eq(500), cc.capture());
        assertEquals(200L, cc.getValue().getDeptId());
        assertEquals(300L, cc.getValue().getPostId());
        assertEquals("recruiting", cc.getValue().getStatus());
    }

    @Test
    void detail_不存在或id空_拒绝() {
        when(recruitDemandRepository.selectById(DEMAND)).thenReturn(null);
        assertEquals("招聘需求不存在或已删除",
                assertThrows(ServiceException.class, () -> service.detail(DEMAND)).getMessage());
        assertEquals("招聘需求 id 不能为空",
                assertThrows(ServiceException.class, () -> service.detail(null)).getMessage());
    }
}

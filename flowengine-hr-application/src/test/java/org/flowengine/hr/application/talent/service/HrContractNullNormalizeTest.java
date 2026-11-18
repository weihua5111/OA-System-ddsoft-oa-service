package org.flowengine.hr.application.talent.service;

import org.flowengine.hr.application.talent.service.impl.HrPerfPlanApplicationServiceImpl;
import org.flowengine.hr.application.talent.service.impl.HrTrainingPlanApplicationServiceImpl;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.talent.entity.HrPerfPlan;
import org.flowengine.hr.domain.talent.entity.HrTrainingPlan;
import org.flowengine.hr.domain.talent.repository.HrCourseRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfIndicatorRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfPlanRepository;
import org.flowengine.hr.domain.talent.repository.HrPerfTaskRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingEnrollmentRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingPlanRepository;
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
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T5 契约 null 归一钉死（T4 跟踪③）——perfPlan/trainingPlan
 * processInstanceId DB null → 出参 ''（审批预留恒空，照 B2 VO 互映射口径，全域同型缝隙归一）。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class HrContractNullNormalizeTest {

    @Mock private HrPerfPlanRepository perfPlanRepository;
    @Mock private HrPerfIndicatorRepository perfIndicatorRepository;
    @Mock private HrPerfTaskRepository perfTaskRepository;
    @InjectMocks private HrPerfPlanApplicationServiceImpl perfPlanService;

    @Mock private HrTrainingPlanRepository trainingPlanRepository;
    @Mock private HrCourseRepository courseRepository;
    @Mock private HrTrainingEnrollmentRepository trainingEnrollmentRepository;
    @InjectMocks private HrTrainingPlanApplicationServiceImpl trainingPlanService;

    @Test
    void perfPlan_detail_processInstanceId_null归一空串() {
        HrPerfPlan plan = new HrPerfPlan();
        plan.setId(1L);
        plan.setProcessInstanceId(null);
        when(perfPlanRepository.selectById(1L)).thenReturn(plan);
        assertEquals("", perfPlanService.detail(1L).getProcessInstanceId());
    }

    @Test
    void perfPlan_detail_非空processInstanceId原样() {
        HrPerfPlan plan = new HrPerfPlan();
        plan.setId(1L);
        plan.setProcessInstanceId("PI-9");
        when(perfPlanRepository.selectById(1L)).thenReturn(plan);
        assertEquals("PI-9", perfPlanService.detail(1L).getProcessInstanceId());
    }

    @Test
    void trainingPlan_detail_processInstanceId_null归一空串() {
        HrTrainingPlan plan = new HrTrainingPlan();
        plan.setId(2L);
        plan.setProcessInstanceId(null);
        when(trainingPlanRepository.selectById(2L)).thenReturn(plan);
        assertEquals("", trainingPlanService.detail(2L).getProcessInstanceId());
    }

    @Test
    void perfPlan_page_processInstanceId_null归一空串() {
        // R1 Minor-3 缺口钉死：page 出参逐行归一（detail 既有用例不覆盖 list 路径）
        HrPerfPlan plan = new HrPerfPlan();
        plan.setId(1L);
        plan.setProcessInstanceId(null);
        when(perfPlanRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(plan), 1, 1, 10));
        assertEquals("", perfPlanService.page(1, 10, null).getRows().get(0).getProcessInstanceId());
    }

    @Test
    void trainingPlan_page_processInstanceId_null归一空串() {
        HrTrainingPlan plan = new HrTrainingPlan();
        plan.setId(2L);
        plan.setProcessInstanceId(null);
        when(trainingPlanRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(plan), 1, 1, 10));
        assertEquals("", trainingPlanService.page(1, 10, null).getRows().get(0).getProcessInstanceId());
    }
}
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
 * 20261117-chenweihua：B3-T6 契约 null 归一回归（T4 跟踪③，补 T5 缺口）。
 * 既有 HrSalaryMaskVoTest 覆盖 offer VO processInstanceId null→''，本类补 perfPlan/trainingPlan：
 * 二者无独立 VO，归一在应用服务 detail/page 出参处理（normalizeContract）——DB null → 出参 ''，
 * 非空原样透传，不回写库。删掉 normalizeContract 或漏掉 page 行归一本类用例必红。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class HrPlanContractNullNormalizeTest {

    @Mock private HrPerfPlanRepository perfPlanRepository;
    @Mock private HrPerfIndicatorRepository perfIndicatorRepository;
    @Mock private HrPerfTaskRepository perfTaskRepository;
    @Mock private HrTrainingPlanRepository trainingPlanRepository;
    @Mock private HrCourseRepository courseRepository;
    @Mock private HrTrainingEnrollmentRepository trainingEnrollmentRepository;

    private HrPerfPlanApplicationServiceImpl perfPlanService;
    private HrTrainingPlanApplicationServiceImpl trainingPlanService;

    @BeforeEach
    void init() {
        perfPlanService = new HrPerfPlanApplicationServiceImpl(
                perfPlanRepository, perfIndicatorRepository, perfTaskRepository);
        trainingPlanService = new HrTrainingPlanApplicationServiceImpl(
                trainingPlanRepository, courseRepository, trainingEnrollmentRepository);
    }

    private HrPerfPlan perfPlan(String processInstanceId) {
        HrPerfPlan p = new HrPerfPlan();
        p.setId(1L);
        p.setName("季度考核");
        p.setStatus("active");
        p.setProcessInstanceId(processInstanceId);
        return p;
    }

    private HrTrainingPlan trainingPlan(String processInstanceId) {
        HrTrainingPlan p = new HrTrainingPlan();
        p.setId(2L);
        p.setName("年度培训");
        p.setStatus("active");
        p.setProcessInstanceId(processInstanceId);
        return p;
    }

    @Test
    void perfPlan_detail_processInstanceId为null_出参归一空串() {
        when(perfPlanRepository.selectById(1L)).thenReturn(perfPlan(null));
        assertEquals("", perfPlanService.detail(1L).getProcessInstanceId());
    }

    @Test
    void perfPlan_detail_processInstanceId非空_原样透传() {
        when(perfPlanRepository.selectById(1L)).thenReturn(perfPlan("PI-1"));
        assertEquals("PI-1", perfPlanService.detail(1L).getProcessInstanceId());
    }

    @Test
    void perfPlan_page_行processInstanceId为null_逐行归一空串() {
        when(perfPlanRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(perfPlan(null)), 1, 1, 10));
        PageResult<HrPerfPlan> result = perfPlanService.page(1, 10, null);
        assertEquals("", result.getRows().get(0).getProcessInstanceId());
    }

    @Test
    void trainingPlan_detail_processInstanceId为null_出参归一空串() {
        when(trainingPlanRepository.selectById(2L)).thenReturn(trainingPlan(null));
        assertEquals("", trainingPlanService.detail(2L).getProcessInstanceId());
    }

    @Test
    void trainingPlan_detail_processInstanceId非空_原样透传() {
        when(trainingPlanRepository.selectById(2L)).thenReturn(trainingPlan("PI-2"));
        assertEquals("PI-2", trainingPlanService.detail(2L).getProcessInstanceId());
    }

    @Test
    void trainingPlan_page_行processInstanceId为null_逐行归一空串() {
        when(trainingPlanRepository.selectPage(anyInt(), anyInt(), any()))
                .thenReturn(PageResult.of(List.of(trainingPlan(null)), 1, 1, 10));
        PageResult<HrTrainingPlan> result = trainingPlanService.page(1, 10, null);
        assertEquals("", result.getRows().get(0).getProcessInstanceId());
    }
}
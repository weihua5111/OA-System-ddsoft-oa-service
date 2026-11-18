package org.flowengine.hr.application.talent.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.talent.cmd.HrTrainingEnrollmentCmd;
import org.flowengine.hr.application.talent.service.impl.HrTrainingEnrollmentApplicationServiceImpl;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;
import org.flowengine.hr.domain.talent.entity.HrTrainingPlan;
import org.flowengine.hr.domain.talent.repository.HrCourseRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingEnrollmentRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingPlanRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T6 培训报名三键查重排除 cancelled 口径钉死（enrollment.vue resolveEnroll）。
 * 既有 HrTrainingEnrollmentCancelTest 只覆盖取消动作，本类补 create 防重语义：
 * 三键 (planId,courseId,userId) 命中非取消态报名 → 拒重复报名零写入；命中 cancelled → 不占防重/名额，
 * 放行重新报名（取消即释放，库级部分唯一索引排除 cancelled 同口径）。
 * 若把防重口径误改为「含 cancelled 也拒」或名额计数误含 cancelled，本类用例必红。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class HrTrainingEnrollmentCreateDedupTest {

    private static final Long PLAN = 100L;
    private static final Long COURSE = 200L;
    private static final Long USER = 1001L;
    private static final Long DEPT = 60L;

    @Mock private HrTrainingEnrollmentRepository trainingEnrollmentRepository;
    @Mock private HrTrainingPlanRepository trainingPlanRepository;
    @Mock private HrEmployeeProjectionRepository employeeProjectionRepository;
    @Mock private HrCourseRepository courseRepository;
    @Mock private HrChangeLogService changeLogService;
    @Mock private HrPermissionGate permissionGate;

    @InjectMocks private HrTrainingEnrollmentApplicationServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn("1001");
        login.when(LoginHelper::getNickName).thenReturn("人事专员");
        return login;
    }

    private void stubGates() {
        HrTrainingPlan plan = new HrTrainingPlan();
        plan.setId(PLAN);
        plan.setStatus("active");
        plan.setCourseIds("[\"200\"]");
        plan.setScopeDeptIds("[\"60\"]");
        when(trainingPlanRepository.selectById(PLAN)).thenReturn(plan);
        HrEmployeeView emp = new HrEmployeeView();
        emp.setUserId(USER);
        emp.setEmpStatus("regular");
        emp.setDeptId(DEPT);
        when(employeeProjectionRepository.selectEmployeeByUserId(USER)).thenReturn(emp);
    }

    private HrTrainingEnrollmentCmd cmd() {
        HrTrainingEnrollmentCmd cmd = new HrTrainingEnrollmentCmd();
        cmd.setPlanId(PLAN);
        cmd.setCourseId(COURSE);
        cmd.setUserId(USER);
        return cmd;
    }

    private HrTrainingEnrollment existing(String status) {
        HrTrainingEnrollment e = new HrTrainingEnrollment();
        e.setId(300L);
        e.setPlanId(PLAN);
        e.setCourseId(COURSE);
        e.setUserId(USER);
        e.setStatus(status);
        e.setRevision(0);
        return e;
    }

    @Test
    void create_三键命中非取消态报名_拒重复报名零写入() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubGates();
            when(trainingEnrollmentRepository.selectByPlanId(PLAN)).thenReturn(List.of(existing("enrolled")));
            assertEquals("该员工已报名此课程，请勿重复报名",
                    assertThrows(ServiceException.class, () -> service.create(cmd())).getMessage());
            verify(trainingEnrollmentRepository, never()).insert(any());
        }
    }

    @Test
    void create_三键命中cancelled_不占防重与名额_放行重新报名() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            stubGates();
            when(trainingEnrollmentRepository.selectByPlanId(PLAN)).thenReturn(List.of(existing("cancelled")));
            when(trainingEnrollmentRepository.insert(any())).thenReturn(1L);

            assertEquals(1L, service.create(cmd()));

            ArgumentCaptor<HrTrainingEnrollment> cap = ArgumentCaptor.forClass(HrTrainingEnrollment.class);
            verify(trainingEnrollmentRepository).insert(cap.capture());
            HrTrainingEnrollment created = cap.getValue();
            assertEquals("enrolled", created.getStatus(), "取消后重报走新建初始态 enrolled");
            assertEquals(PLAN, created.getPlanId());
            assertEquals(COURSE, created.getCourseId());
            assertEquals(USER, created.getUserId());
            assertEquals(BigDecimal.ZERO, created.getScore());
            assertEquals(BigDecimal.ZERO, created.getCredits());
            assertEquals("[]", created.getCertificate());
        }
    }
}
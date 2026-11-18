package org.flowengine.hr.application.talent.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.core.service.HrChangeLogService;
import org.flowengine.hr.application.core.support.HrPermissionGate;
import org.flowengine.hr.application.talent.service.impl.HrTrainingEnrollmentApplicationServiceImpl;
import org.flowengine.hr.domain.core.projection.HrEmployeeView;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.flowengine.hr.domain.talent.entity.HrCourse;
import org.flowengine.hr.domain.talent.entity.HrTrainingEnrollment;
import org.flowengine.hr.domain.talent.repository.HrCourseRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingEnrollmentRepository;
import org.flowengine.hr.domain.talent.repository.HrTrainingPlanRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B3-T5 培训自助取消钉死（enrollment.vue canCancel/cancelEnroll）：
 * 本人或 TRN_EDIT 维护权可取消；非本人非维护权拒；仅 enrolled 可取消；cancelled 幂等短路零写入；
 * 取消释放名额（status→cancelled）；留痕专用端点写。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
class HrTrainingEnrollmentCancelTest {

    private static final Long ENROLL = 300L;
    private static final Long OWNER = 1001L;

    @Mock private HrTrainingEnrollmentRepository trainingEnrollmentRepository;
    @Mock private HrTrainingPlanRepository trainingPlanRepository;
    @Mock private HrEmployeeProjectionRepository employeeProjectionRepository;
    @Mock private HrCourseRepository courseRepository;
    @Mock private HrChangeLogService changeLogService;
    @Mock private HrPermissionGate permissionGate;

    @InjectMocks private HrTrainingEnrollmentApplicationServiceImpl service;

    @BeforeEach
    void defaults() {
        HrEmployeeView emp = new HrEmployeeView();
        emp.setUserId(OWNER);
        emp.setNickName("张三");
        lenient().when(employeeProjectionRepository.selectEmployeeByUserId(anyLong())).thenReturn(emp);
        HrCourse course = new HrCourse();
        course.setId(200L);
        course.setName("沟通技巧");
        lenient().when(courseRepository.selectById(anyLong())).thenReturn(course);
    }

    private MockedStatic<LoginHelper> login(Long userId) {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(Strictness.LENIENT));
        login.when(LoginHelper::getUserId).thenReturn(userId);
        login.when(LoginHelper::getUserIdStr).thenReturn(userId == null ? "system" : String.valueOf(userId));
        login.when(LoginHelper::getNickName).thenReturn("操作人");
        return login;
    }

    private HrTrainingEnrollment enroll(String status, Long userId) {
        HrTrainingEnrollment e = new HrTrainingEnrollment();
        e.setId(ENROLL);
        e.setUserId(userId);
        e.setCourseId(200L);
        e.setPlanId(100L);
        e.setStatus(status);
        e.setRevision(0);
        return e;
    }

    @Test
    void cancel_本人enrolled_取消释放名额并留痕() {
        try (MockedStatic<LoginHelper> ignored = login(OWNER)) {
            HrTrainingEnrollment e = enroll("enrolled", OWNER);
            when(trainingEnrollmentRepository.selectById(ENROLL)).thenReturn(e);
            when(trainingEnrollmentRepository.updateById(any())).thenReturn(1);

            service.cancel(ENROLL);

            assertEquals("cancelled", e.getStatus());
            verify(changeLogService).append(any());
        }
    }

    @Test
    void cancel_非本人持维护权_放行() {
        try (MockedStatic<LoginHelper> ignored = login(9999L)) {
            HrTrainingEnrollment e = enroll("enrolled", OWNER);
            when(trainingEnrollmentRepository.selectById(ENROLL)).thenReturn(e);
            when(permissionGate.has(HrPermissionGate.TRN_EDIT)).thenReturn(true);
            when(trainingEnrollmentRepository.updateById(any())).thenReturn(1);

            service.cancel(ENROLL);

            assertEquals("cancelled", e.getStatus());
        }
    }

    @Test
    void cancel_非本人无维护权_拒绝零写入() {
        try (MockedStatic<LoginHelper> ignored = login(9999L)) {
            when(trainingEnrollmentRepository.selectById(ENROLL)).thenReturn(enroll("enrolled", OWNER));
            when(permissionGate.has(HrPermissionGate.TRN_EDIT)).thenReturn(false);

            assertEquals("无培训编辑权限",
                    assertThrows(ServiceException.class, () -> service.cancel(ENROLL)).getMessage());
            verify(trainingEnrollmentRepository, never()).updateById(any());
        }
    }

    @Test
    void cancel_已取消_幂等短路零写入() {
        try (MockedStatic<LoginHelper> ignored = login(OWNER)) {
            when(trainingEnrollmentRepository.selectById(ENROLL)).thenReturn(enroll("cancelled", OWNER));
            service.cancel(ENROLL);
            verify(trainingEnrollmentRepository, never()).updateById(any());
            verify(changeLogService, never()).append(any());
        }
    }

    @Test
    void cancel_非本人已取消_授权先于幂等_拒绝零写入() {
        // R1 Minor-1：授权门移到 cancelled 短路之前——非本人无维护权不得借幂等短路探测他人 cancelled 状态
        try (MockedStatic<LoginHelper> ignored = login(9999L)) {
            when(trainingEnrollmentRepository.selectById(ENROLL)).thenReturn(enroll("cancelled", OWNER));
            when(permissionGate.has(HrPermissionGate.TRN_EDIT)).thenReturn(false);
            assertEquals("无培训编辑权限",
                    assertThrows(ServiceException.class, () -> service.cancel(ENROLL)).getMessage());
            verify(trainingEnrollmentRepository, never()).updateById(any());
            verify(changeLogService, never()).append(any());
        }
    }

    @Test
    void cancel_非enrolled状态_拒绝() {
        try (MockedStatic<LoginHelper> ignored = login(OWNER)) {
            when(trainingEnrollmentRepository.selectById(ENROLL)).thenReturn(enroll("attended", OWNER));
            assertEquals("仅已报名状态可取消",
                    assertThrows(ServiceException.class, () -> service.cancel(ENROLL)).getMessage());
            verify(trainingEnrollmentRepository, never()).updateById(any());
        }
    }

    @Test
    void cancel_无登录态无维护权_拒绝() {
        try (MockedStatic<LoginHelper> ignored = login(null)) {
            when(trainingEnrollmentRepository.selectById(ENROLL)).thenReturn(enroll("enrolled", OWNER));
            when(permissionGate.has(HrPermissionGate.TRN_EDIT)).thenReturn(false);
            assertEquals("无培训编辑权限",
                    assertThrows(ServiceException.class, () -> service.cancel(ENROLL)).getMessage());
        }
    }
}
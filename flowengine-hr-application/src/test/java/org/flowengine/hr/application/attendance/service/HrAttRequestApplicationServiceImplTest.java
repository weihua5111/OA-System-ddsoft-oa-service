package org.flowengine.hr.application.attendance.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.hr.application.attendance.service.impl.HrAttRequestApplicationServiceImpl;
import org.flowengine.hr.application.attendance.support.AttendanceShiftResolver;
import org.flowengine.hr.domain.attendance.entity.HrAttRequest;
import org.flowengine.hr.domain.attendance.repository.HrAttRequestRepository;
import org.flowengine.hr.domain.attendance.repository.HrLeaveTypeRepository;
import org.flowengine.hr.domain.core.repository.HrEmployeeProjectionRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 20261117-chenweihua：B1-T6 Nit-C 承接——attRequest remove 状态门单测（先检后删口径备案，
 * 并发窗口照 update 门同构接受，见服务注释）。钉住：仅 draft/rejected 可删、
 * 任一越权整批拒绝零删除（防余额联动流水失去单据锚点）、空选择拒绝、操作人落 deleteByIds。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
class HrAttRequestApplicationServiceImplTest {

    private static final String OPERATOR = "9001";

    @Mock
    private HrAttRequestRepository attRequestRepository;
    @Mock
    private HrLeaveTypeRepository leaveTypeRepository;
    @Mock
    private AttendanceShiftResolver shiftResolver;
    @Mock
    private HrEmployeeProjectionRepository employeeProjectionRepository;

    @InjectMocks
    private HrAttRequestApplicationServiceImpl service;

    private MockedStatic<LoginHelper> login() {
        MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class,
                org.mockito.Mockito.withSettings().strictness(org.mockito.quality.Strictness.LENIENT));
        login.when(LoginHelper::getUserIdStr).thenReturn(OPERATOR);
        return login;
    }

    private HrAttRequest doc(Long id, String status) {
        HrAttRequest doc = new HrAttRequest();
        doc.setId(id);
        doc.setApprovalStatus(status);
        return doc;
    }

    @Test
    void 删除_草稿与已驳回_放行且操作人落库() {
        try (MockedStatic<LoginHelper> ignored = login()) {
            when(attRequestRepository.selectById(1L)).thenReturn(doc(1L, "draft"));
            when(attRequestRepository.selectById(2L)).thenReturn(doc(2L, "rejected"));

            service.remove(List.of(1L, 2L));

            verify(attRequestRepository).deleteByIds(List.of(1L, 2L), OPERATOR);
        }
    }

    @Test
    void 删除_批内混入审批中_任一越权整批拒绝零删除() {
        when(attRequestRepository.selectById(1L)).thenReturn(doc(1L, "draft"));
        when(attRequestRepository.selectById(2L)).thenReturn(doc(2L, "pending"));

        assertEquals("仅草稿或已驳回的单据可删除，审批中或已生效的单据禁止删除",
                assertThrows(ServiceException.class, () -> service.remove(List.of(1L, 2L))).getMessage());
        verify(attRequestRepository, never()).deleteByIds(anyList(), anyString());
    }

    @Test
    void 删除_已生效_拒绝防流水失去单据锚点() {
        when(attRequestRepository.selectById(1L)).thenReturn(doc(1L, "effected"));
        assertEquals("仅草稿或已驳回的单据可删除，审批中或已生效的单据禁止删除",
                assertThrows(ServiceException.class, () -> service.remove(List.of(1L))).getMessage());
        verify(attRequestRepository, never()).deleteByIds(anyList(), anyString());
    }

    @Test
    void 删除_空选择或单据不存在_中文拒绝() {
        assertEquals("请选择要删除的考勤单据",
                assertThrows(ServiceException.class, () -> service.remove(List.of())).getMessage());
        assertEquals("请选择要删除的考勤单据",
                assertThrows(ServiceException.class, () -> service.remove(null)).getMessage());
        when(attRequestRepository.selectById(9L)).thenReturn(null);
        assertEquals("考勤单据不存在或已删除",
                assertThrows(ServiceException.class, () -> service.remove(List.of(9L))).getMessage());
        verify(attRequestRepository, never()).deleteByIds(any(), any());
    }
}
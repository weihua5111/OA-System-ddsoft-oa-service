package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.ActivateRequest;
import org.flowengine.workflow.application.workflow.dto.ActivateResponse;
import org.flowengine.workflow.application.workflow.dto.SuspendRequest;
import org.flowengine.workflow.application.workflow.dto.SuspendResponse;
import org.flowengine.workflow.application.workflow.dto.SuspendStatusResponse;
import org.flowengine.workflow.domain.service.IProcessInstanceManagementDomainService;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcessOperateLogMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessOperateLogPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessSuspendApplicationService} 行为规约测试。
 * <p>
 * 覆盖挂起/恢复权限校验、域服务调用透传、操作日志写入、操作日志失败不影响主流程。
 * 不启动 Spring 容器，不连接数据库。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessSuspendApplicationService 行为测试")
@Tag("dev")
@Tag("local")
class ProcessSuspendApplicationServiceTest {

    @Mock
    private IProcessInstanceManagementDomainService managementDomainService;

    @Mock
    private ProcessOperateLogMapper processOperateLogMapper;

    @InjectMocks
    private ProcessSuspendApplicationService service;

    private static SuspendRequest newSuspendRequest() {
        return new SuspendRequest(1L, "alice", "测试挂起");
    }

    private static ActivateRequest newActivateRequest() {
        return new ActivateRequest(1L, "alice", "测试恢复");
    }

    // ==================== suspend ====================

    @Nested
    @DisplayName("suspend 权限校验")
    class SuspendPermission {

        @Test
        @DisplayName("权限校验失败时返回 SuspendResponse.failure 并携带 message")
        void permissionInvalid_returnsFailure() {
            when(managementDomainService.validateSuspendPermission("inst-1", 1L))
                    .thenReturn(new IProcessInstanceManagementDomainService.ValidationResult(false, "无权操作"));

            SuspendResponse response = service.suspendProcessInstance("inst-1", newSuspendRequest());

            assertThat(response.success()).isFalse();
            assertThat(response.message()).isEqualTo("无权操作");
            assertThat(response.suspendTime()).isNull();
            verify(managementDomainService, never()).suspendProcessInstance(
                    anyString(), anyLong(), anyString(), anyString());
            verify(processOperateLogMapper, never()).insert(any(ProcessOperateLogPO.class));
        }
    }

    @Nested
    @DisplayName("suspend 域服务调用")
    class SuspendDomainService {

        @Test
        @DisplayName("域服务返回成功时返回 SuspendResponse.success 且包含 suspendTime")
        void domainSuccess_returnsSuccess() {
            LocalDateTime now = LocalDateTime.of(2026, 7, 27, 10, 0, 0);
            when(managementDomainService.validateSuspendPermission("inst-2", 1L))
                    .thenReturn(new IProcessInstanceManagementDomainService.ValidationResult(true, null));
            when(managementDomainService.suspendProcessInstance(
                    eq("inst-2"), eq(1L), eq("alice"), eq("测试挂起")))
                    .thenReturn(new IProcessInstanceManagementDomainService.SuspendResult(true, "ok", now));

            SuspendResponse response = service.suspendProcessInstance("inst-2", newSuspendRequest());

            assertThat(response.success()).isTrue();
            assertThat(response.message()).isEqualTo("挂起成功");
            assertThat(response.suspendTime()).isEqualTo(now);
        }

        @Test
        @DisplayName("域服务返回 success=false 时返回 SuspendResponse.failure 并写出日志吗？——否")
        void domainFailure_returnsFailure_skipsLog() {
            when(managementDomainService.validateSuspendPermission("inst-3", 1L))
                    .thenReturn(new IProcessInstanceManagementDomainService.ValidationResult(true, null));
            when(managementDomainService.suspendProcessInstance(
                    eq("inst-3"), eq(1L), eq("alice"), eq("测试挂起")))
                    .thenReturn(new IProcessInstanceManagementDomainService.SuspendResult(
                            false, "实例不存在", null));

            SuspendResponse response = service.suspendProcessInstance("inst-3", newSuspendRequest());

            assertThat(response.success()).isFalse();
            assertThat(response.message()).isEqualTo("实例不存在");
            assertThat(response.suspendTime()).isNull();
            verify(processOperateLogMapper, never()).insert(any(ProcessOperateLogPO.class));
        }
    }

    @Nested
    @DisplayName("suspend 操作日志")
    class SuspendOperationLog {

        @Test
        @DisplayName("成功后由 processOperateLogMapper.insert 写入一条挂起日志")
        void success_insertsOperationLog() {
            LocalDateTime now = LocalDateTime.of(2026, 7, 27, 10, 0, 0);
            when(managementDomainService.validateSuspendPermission("inst-4", 1L))
                    .thenReturn(new IProcessInstanceManagementDomainService.ValidationResult(true, null));
            when(managementDomainService.suspendProcessInstance(
                    eq("inst-4"), eq(1L), eq("alice"), eq("测试挂起")))
                    .thenReturn(new IProcessInstanceManagementDomainService.SuspendResult(true, "ok", now));

            SuspendResponse response = service.suspendProcessInstance("inst-4", newSuspendRequest());

            assertThat(response.success()).isTrue();

            ArgumentCaptor<ProcessOperateLogPO> captor = ArgumentCaptor.forClass(ProcessOperateLogPO.class);
            verify(processOperateLogMapper).insert(captor.capture());
            ProcessOperateLogPO log = captor.getValue();
            assertThat(log.getProcessInstanceId()).isEqualTo("inst-4");
            assertThat(log.getOperateType()).isEqualTo("挂起");
            assertThat(log.getOperator()).isEqualTo("alice");
            assertThat(log.getComment()).isEqualTo("测试挂起");
            assertThat(log.getOperateTime()).isNotNull();
        }

        @Test
        @DisplayName("操作日志异常不影响主流程（仍返回 success）")
        void logException_doesNotAffectMainFlow() {
            LocalDateTime now = LocalDateTime.of(2026, 7, 27, 10, 0, 0);
            when(managementDomainService.validateSuspendPermission("inst-5", 1L))
                    .thenReturn(new IProcessInstanceManagementDomainService.ValidationResult(true, null));
            when(managementDomainService.suspendProcessInstance(
                    eq("inst-5"), eq(1L), eq("alice"), eq("测试挂起")))
                    .thenReturn(new IProcessInstanceManagementDomainService.SuspendResult(true, "ok", now));
            // 日志写入抛出异常，验证主流程不会因此失败
            org.mockito.Mockito.doThrow(new RuntimeException("日志写失败"))
                    .when(processOperateLogMapper).insert(any(ProcessOperateLogPO.class));

            SuspendResponse response = service.suspendProcessInstance("inst-5", newSuspendRequest());

            assertThat(response.success()).isTrue();
            assertThat(response.suspendTime()).isEqualTo(now);
        }
    }

    // ==================== activate ====================

    @Nested
    @DisplayName("activate 权限校验")
    class ActivatePermission {

        @Test
        @DisplayName("权限校验失败时返回 ActivateResponse.failure 并携带 message")
        void permissionInvalid_returnsFailure() {
            when(managementDomainService.validateActivatePermission("inst-6", 1L))
                    .thenReturn(new IProcessInstanceManagementDomainService.ValidationResult(false, "无权恢复"));

            ActivateResponse response = service.activateProcessInstance("inst-6", newActivateRequest());

            assertThat(response.success()).isFalse();
            assertThat(response.message()).isEqualTo("无权恢复");
            assertThat(response.activateTime()).isNull();
            verify(managementDomainService, never()).activateProcessInstance(
                    anyString(), anyLong(), anyString(), anyString());
            verify(processOperateLogMapper, never()).insert(any(ProcessOperateLogPO.class));
        }
    }

    @Nested
    @DisplayName("activate 域服务调用")
    class ActivateDomainService {

        @Test
        @DisplayName("域服务返回 true 时返回 ActivateResponse.successResult")
        void domainSuccess_returnsSuccessResult() {
            when(managementDomainService.validateActivatePermission("inst-7", 1L))
                    .thenReturn(new IProcessInstanceManagementDomainService.ValidationResult(true, null));
            when(managementDomainService.activateProcessInstance(
                    eq("inst-7"), eq(1L), eq("alice"), eq("测试恢复")))
                    .thenReturn(true);

            ActivateResponse response = service.activateProcessInstance("inst-7", newActivateRequest());

            assertThat(response.success()).isTrue();
            assertThat(response.message()).isEqualTo("恢复成功");
            assertThat(response.activateTime()).isNotNull();

            ArgumentCaptor<ProcessOperateLogPO> captor = ArgumentCaptor.forClass(ProcessOperateLogPO.class);
            verify(processOperateLogMapper).insert(captor.capture());
            ProcessOperateLogPO log = captor.getValue();
            assertThat(log.getProcessInstanceId()).isEqualTo("inst-7");
            assertThat(log.getOperateType()).isEqualTo("恢复");
            assertThat(log.getOperator()).isEqualTo("alice");
            assertThat(log.getComment()).isEqualTo("测试恢复");
        }

        @Test
        @DisplayName("域服务返回 false 时返回 ActivateResponse.failure 且不写日志")
        void domainFailure_returnsFailure() {
            when(managementDomainService.validateActivatePermission("inst-8", 1L))
                    .thenReturn(new IProcessInstanceManagementDomainService.ValidationResult(true, null));
            when(managementDomainService.activateProcessInstance(
                    eq("inst-8"), eq(1L), eq("alice"), eq("测试恢复")))
                    .thenReturn(false);

            ActivateResponse response = service.activateProcessInstance("inst-8", newActivateRequest());

            assertThat(response.success()).isFalse();
            assertThat(response.message()).isEqualTo("恢复失败");
            assertThat(response.activateTime()).isNull();
            verify(processOperateLogMapper, never()).insert(any(ProcessOperateLogPO.class));
        }
    }

    // ==================== getSuspendStatus ====================

    @Nested
    @DisplayName("getSuspendStatus")
    class GetSuspendStatus {

        @Test
        @DisplayName("透传域服务 SuspendStatus 字段到 SuspendStatusResponse（已挂起）")
        void passthroughSuspended() {
            LocalDateTime now = LocalDateTime.of(2026, 7, 27, 10, 0, 0);
            when(managementDomainService.getSuspendStatus("inst-9"))
                    .thenReturn(new IProcessInstanceManagementDomainService.SuspendStatus(
                            true, 2L, "bob", now, "投诉检查", false));

            SuspendStatusResponse response = service.getSuspendStatus("inst-9");

            assertThat(response.isSuspended()).isTrue();
            assertThat(response.suspendUserId()).isEqualTo(2L);
            assertThat(response.suspendUserName()).isEqualTo("bob");
            assertThat(response.suspendTime()).isEqualTo(now);
            assertThat(response.suspendReason()).isEqualTo("投诉检查");
            assertThat(response.canActivate()).isFalse();
        }

        @Test
        @DisplayName("透传域服务 SuspendStatus 字段到 SuspendStatusResponse（未挂起，可恢复）")
        void passthroughNotSuspended() {
            when(managementDomainService.getSuspendStatus("inst-10"))
                    .thenReturn(new IProcessInstanceManagementDomainService.SuspendStatus(
                            false, null, null, null, null, true));

            SuspendStatusResponse response = service.getSuspendStatus("inst-10");

            assertThat(response.isSuspended()).isFalse();
            assertThat(response.suspendUserId()).isNull();
            assertThat(response.suspendUserName()).isNull();
            assertThat(response.suspendTime()).isNull();
            assertThat(response.suspendReason()).isNull();
            assertThat(response.canActivate()).isTrue();
        }
    }
}

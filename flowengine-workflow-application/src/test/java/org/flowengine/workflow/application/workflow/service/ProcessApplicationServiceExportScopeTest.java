package org.flowengine.workflow.application.workflow.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.application.workflow.dto.ExportFlowDataDTO;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.UserResolveDomainService;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstFavoriteMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstSubscribeMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstUrgeMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessApplicationService#exportFlowData} 数据范围测试（20261015 审计整改 P1-05）。
 * <p>
 * 锁住四条契约：
 * <ol>
 *   <li>导出人身份来自服务端认证上下文，不信任客户端参数；</li>
 *   <li>未登录用户不能导出；</li>
 *   <li>非管理员的数据范围是「本人 + 本部门」；</li>
 *   <li>管理员才放开全部（白名单传 null）。</li>
 * </ol>
 * <p>
 * <b>20261015-chenweihua 校准</b>：原用例按 {@code StpUtil.getLoginIdAsString()}（登录标识
 * {@code sys_user:2}）构造期望值，但 {@code fe_wf_inst_info.starter} 实测存的是<b>数字用户 ID</b>
 * （{@code "1"}），且数据范围已从单个发起人扩为「本人 + 本部门」的白名单集合，
 * 故这里改为 mock {@code LoginHelper} 并断言传入仓储的发起人集合内容。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("ProcessApplicationService 导出数据范围")
class ProcessApplicationServiceExportScopeTest {

    @Mock
    private ProcessInstanceRepository processInstanceRepository;

    @Mock
    private FlowableEngineService flowableEngineService;

    @Mock
    private InstInfoMapper instInfoMapper;

    @Mock
    private InstStepMapper instStepMapper;

    @Mock
    private WorkflowStatsCounterService statsCounterService;

    @Mock
    private DocumentProcessingService documentProcessingService;

    @Mock
    private SendMsgApplicationService sendMsgApplicationService;

    @Mock
    private InstUrgeMapper instUrgeMapper;

    @Mock
    private TimingSubmitMapper timingSubmitMapper;

    @Mock
    private InstFavoriteMapper instFavoriteMapper;

    @Mock
    private InstSubscribeMapper instSubscribeMapper;

    @Mock
    private UserResolveDomainService.SysDeptFacade sysDeptFacade;

    @InjectMocks
    private ProcessApplicationService service;

    private static ExportFlowDataDTO request() {
        ExportFlowDataDTO dto = new ExportFlowDataDTO();
        dto.setFlowId("flow-1");
        return dto;
    }

    @Test
    @DisplayName("未登录用户导出被拒绝，不触达文档服务")
    void should_reject_export_without_login() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(null);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            Map<String, Object> result = service.exportFlowData(request(), "attacker-payload");

            assertThat(result.get("success")).isEqualTo(false);
            assertThat(result.get("message").toString()).contains("重新登录");
            verifyNoInteractions(documentProcessingService);
        }
    }

    @Test
    @DisplayName("非管理员导出的范围是本人 + 本部门")
    void should_scope_non_admin_export_to_self_and_department() throws Exception {
        when(documentProcessingService.exportFlowDataToOss(any(ExportFlowDataDTO.class), any()))
                .thenReturn("http://oss/excel/export/x.xlsx");

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(2L);
            login.when(LoginHelper::getDeptId).thenReturn(103L);
            org.mockito.Mockito.when(sysDeptFacade.getUsersByDeptId("103")).thenReturn(List.of("2", "3", "4"));

            Map<String, Object> result = service.exportFlowData(request(), "someone-else");

            assertThat(result.get("success")).isEqualTo(true);

            @SuppressWarnings("unchecked")
            ArgumentCaptor<Collection<String>> captor = ArgumentCaptor.forClass(Collection.class);
            verify(documentProcessingService).exportFlowDataToOss(any(ExportFlowDataDTO.class), captor.capture());

            // 本人（数字 ID，与 starter 列同口径）+ 本部门成员 + 永不命中的哨兵
            // 20261015-chenweihua 自审补强：原断言只有 contains，若哪天实现误把
            // 无关部门/全量用户并进来（范围被放宽），contains 仍然通过。
            // 这里补精确大小与哨兵断言，把「恰好是这几个」锁死。
            assertThat(captor.getValue()).contains("2", "3", "4");
            assertThat(captor.getValue()).hasSize(4);
            assertThat(captor.getValue()).contains("__no_visible_starter__");
        }
    }

    @Test
    @DisplayName("取不到本部门成员时只收敛不放宽，退化为仅本人")
    void should_fall_back_to_self_when_department_lookup_fails() throws Exception {
        when(documentProcessingService.exportFlowDataToOss(any(ExportFlowDataDTO.class), any()))
                .thenReturn("http://oss/excel/export/x.xlsx");
        when(sysDeptFacade.getUsersByDeptId("103")).thenThrow(new RuntimeException("sys_user 不可用"));

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            login.when(LoginHelper::getUserId).thenReturn(2L);
            login.when(LoginHelper::getDeptId).thenReturn(103L);

            service.exportFlowData(request(), "someone-else");

            @SuppressWarnings("unchecked")
            ArgumentCaptor<Collection<String>> captor = ArgumentCaptor.forClass(Collection.class);
            verify(documentProcessingService).exportFlowDataToOss(any(ExportFlowDataDTO.class), captor.capture());

            assertThat(captor.getValue()).contains("2");
            // 哨兵值不可被真实用户 ID 覆盖掉，否则「导不到任何数据」会退化成「仅本人」
            assertThat(captor.getValue()).hasSize(2);
        }
    }

    @Test
    @DisplayName("管理员导出不设数据范围")
    void should_not_scope_admin_export() throws Exception {
        when(documentProcessingService.exportFlowDataToOss(any(ExportFlowDataDTO.class), isNull()))
                .thenReturn("http://oss/excel/export/x.xlsx");

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(true);
            login.when(LoginHelper::getUserId).thenReturn(1L);

            Map<String, Object> result = service.exportFlowData(request(), null);

            assertThat(result.get("success")).isEqualTo(true);
            verify(documentProcessingService).exportFlowDataToOss(any(ExportFlowDataDTO.class), isNull());
        }
    }

    @Test
    @DisplayName("flowId 缺失仍然拒绝导出")
    void should_reject_export_without_flow_id() {
        ExportFlowDataDTO empty = new ExportFlowDataDTO();

        try (MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(true);

            Map<String, Object> result = service.exportFlowData(empty, null);

            assertThat(result.get("success")).isEqualTo(false);
            verifyNoInteractions(documentProcessingService);
        }
    }
}

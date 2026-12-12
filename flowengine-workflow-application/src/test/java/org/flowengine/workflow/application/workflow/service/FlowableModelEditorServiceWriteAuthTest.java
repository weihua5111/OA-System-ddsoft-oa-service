package org.flowengine.workflow.application.workflow.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.repository.ModelRepository;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.model.definition.Model;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link FlowableModelEditorService} 模型级写授权测试（20261015 审计整改 P1-04）。
 * <p>
 * 控制器上的 {@code @SaCheckPermission} 只回答「是否有模型模块功能权限」，
 * 不回答「该 modelId 是否属于当前用户」。这里锁住：非创建人、非管理员不能保存模型。
 * <p>
 * <b> 校准</b>：原用例按 {@code SecurityUtils.getUsername()}（账号名）
 * 构造期望值，但 {@code fe_wf_model.create_by} 实际存的是登录标识（实测 {@code sys_user:1}），
 * 实现已改为双方折算成用户主键比较，故这里同步改用 {@code LoginHelper.getUserId()}，
 * 并同时覆盖 {@code sys_user:N} 与裸 {@code N} 两种写入形态。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@DisplayName("FlowableModelEditorService 模型写授权")
class FlowableModelEditorServiceWriteAuthTest {

    private static final String MODEL_ID = "2065121192495153153";

    @Mock
    private ModelRepository modelRepository;

    @Mock
    private ProcInfoRepository procInfoRepository;

    @Mock
    private WorkflowModelRepository workflowModelRepository;

    @Mock
    private FlowableEngineGateway flowableEngineGateway;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private FlowableModelEditorService service;

    private static Model modelOf(String creator) {
        Model po = new Model();
        po.setId(2065121192495153153L);
        po.setName("财务报销");
        po.setKey("finance");
        po.setCreator(creator);
        po.setModelEditorJson("{\"stencil\":{}}");
        return po;
    }

    @Test
    @DisplayName("创建人本人可以保存模型（登录标识形态）")
    void should_allow_owner_to_save() throws Exception {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(modelOf("sys_user:7"));
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"stencil\":{}}");

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            service.saveModelEditorJsonPut(MODEL_ID, Map.of("a", 1));

            verify(modelRepository).updateById(any(Model.class));
        }
    }

    @Test
    @DisplayName("创建人本人可以保存模型（裸数字主键形态）")
    void should_allow_owner_saving_when_creator_is_plain_id() throws Exception {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(modelOf("7"));
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"stencil\":{}}");

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            service.saveModelEditorJsonPut(MODEL_ID, Map.of("a", 1));

            verify(modelRepository).updateById(any(Model.class));
        }
    }

    @Test
    @DisplayName("非创建人且非管理员保存他人模型被拒绝，且不产生任何写库")
    void should_reject_non_owner_save() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(modelOf("sys_user:99"));

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            assertThatThrownBy(() ->
                    service.saveModelEditorJsonPut(MODEL_ID, Map.of("a", 1)))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessageContaining("无权");

            verify(modelRepository, never()).updateById(any(Model.class));
        }
    }

    @Test
    @DisplayName("未登录时写操作被拒绝（fail-closed）")
    void should_reject_anonymous_write() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(modelOf("sys_user:99"));

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(null);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            assertThatThrownBy(() ->
                    service.saveModelEditorJsonPut(MODEL_ID, Map.of("a", 1)))
                    .isInstanceOf(WorkflowBusinessException.class);

            verify(modelRepository, never()).updateById(any(Model.class));
        }
    }

    @Test
    @DisplayName("历史模型创建人为空时仅管理员可写")
    void should_allow_admin_when_creator_missing() throws Exception {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(modelOf(null));
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"stencil\":{}}");

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            security.when(SecurityUtils::isAdmin).thenReturn(true);
            login.when(LoginHelper::getUserId).thenReturn(7L);

            service.saveModelEditorJsonPut(MODEL_ID, Map.of("a", 1));

            verify(modelRepository).updateById(any(Model.class));
        }
    }

    @Test
    @DisplayName("创建人为 system 这类不可解析值时，非管理员一律被拒")
    void should_reject_non_admin_when_creator_unparsable() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(modelOf("system"));

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);

            assertThatThrownBy(() ->
                    service.saveModelEditorJsonPut(MODEL_ID, Map.of("a", 1)))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessageContaining("无权");

            verify(modelRepository, never()).updateById(any(Model.class));
        }
    }
}

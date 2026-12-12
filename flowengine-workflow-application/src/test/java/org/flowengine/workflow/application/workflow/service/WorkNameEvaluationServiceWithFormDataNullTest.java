package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.repository.SysDeptRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.WorkNameConfigRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link WorkNameEvaluationService} 消费 WithFormData 变体的 null 防护行为锁定。
 *
 * <p>存量缺陷：findOneByInstIdAndStepIdWithFormData 未命中抛 NPE，致 loadFormData 的
 * 「step==null 返回空 Map」防护分支不可达，表单字段占位符求值会 NPE 阻断名称刷新。
 * 适配器补齐 null 防护后，未命中应渲染为空串、不阻断、不写库。本测试以端口返回 null
 * 模拟未命中，钉死 refreshOnFormDataSaved 走防护分支（空值渲染、无 UPDATE）而非 NPE。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("工作名称求值：WithFormData 未命中走空值防护分支")
@Tag("dev")
class WorkNameEvaluationServiceWithFormDataNullTest {

    @Mock
    private WorkNameConfigRepository workNameConfigRepository;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private ProcessInstanceRepository processInstanceRepository;
    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private SysDeptRepository sysDeptRepository;
    @Mock
    private WorkflowModelRepository workflowModelRepository;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private WorkNameEvaluationService service;

    @Test
    @DisplayName("refreshOnFormDataSaved：表单字段步骤未命中（端口返回 null）渲染空串、不写库、不 NPE")
    void 表单步骤未命中走空值防护() {
        InstInfo instInfo = InstInfo.builder()
                .instId("inst-1")
                .name("旧名")
                .workNameExpression("{step-1#form#1#amount}")
                .build();
        when(instInfoRepository.findByInstIds(List.of("inst-1"))).thenReturn(List.of(instInfo));

        InstStep step = new InstStep();
        step.setStepId("step-1");
        when(instStepQueryRepository.findStepsByInstId("inst-1")).thenReturn(List.of(step));
        when(instStepQueryRepository.findOneByInstIdAndStepIdWithFormData("inst-1", "step-1")).thenReturn(null);

        service.refreshOnFormDataSaved("inst-1");

        verify(processInstanceRepository, never()).update(org.mockito.ArgumentMatchers.any());
    }
}
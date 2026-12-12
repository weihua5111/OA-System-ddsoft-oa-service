package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link WorkflowFormRuntimeApplicationService} 消费 WithFormData 变体的 null 防护行为锁定。
 *
 * <p>存量缺陷：InstStepQueryRepositoryAdapter.findOneByInstIdAndStepIdWithFormData 未命中时
 * 对 null 调 toStep 抛 NPE，致 resolveStep 永远抛 NPE 而非返回 null，saveRuntimeData 的
 * 「流程步骤不存在」防护分支不可达。适配器补齐 null 防护后，未命中应走业务异常分支。
 * 本测试以端口返回 null 模拟未命中，钉死调用方走防护分支（业务异常）而非 NPE。
 */
@Tag("dev")
@DisplayName("表单运行态：WithFormData 未命中走步骤不存在防护分支")
class WorkflowFormRuntimeApplicationServiceWithFormDataNullTest {

    private final InstInfoRepository instInfoRepository = mock(InstInfoRepository.class);
    private final InstStepQueryRepository instStepQueryRepository = mock(InstStepQueryRepository.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final WorkNameEvaluationService workNameEvaluationService = mock(WorkNameEvaluationService.class);

    private final WorkflowFormRuntimeApplicationService service = new WorkflowFormRuntimeApplicationService(
            instInfoRepository, instStepQueryRepository, objectMapper, workNameEvaluationService);

    @Test
    @DisplayName("saveRuntimeData：步骤未命中（端口返回 null）抛「流程步骤不存在」业务异常，而非 NPE")
    void 步骤未命中走防护分支() {
        InstInfo instInfo = InstInfo.builder().instId("inst-1").deleteStatus(0).status(1).build();
        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(instInfo));
        when(instStepQueryRepository.findOneByInstIdAndStepIdWithFormData("inst-1", "step-1")).thenReturn(null);

        Map<String, Object> requestData = Map.of("formId", "f1", "instId", "inst-1", "stepId", "step-1");

        assertThatThrownBy(() -> service.saveRuntimeData(requestData))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程步骤不存在");
    }
}
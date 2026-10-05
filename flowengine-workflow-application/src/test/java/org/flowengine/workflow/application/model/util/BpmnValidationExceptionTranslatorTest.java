package org.flowengine.workflow.application.model.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link BpmnValidationExceptionTranslator} 的兼容性测试。
 *
 * <p>测试使用 Flowable 异常的文本契约，不实例化引擎，确保翻译逻辑可独立、快速执行。</p>
 */
@Tag("dev")
@Tag("local")
class BpmnValidationExceptionTranslatorTest {

    @Test
    @DisplayName("空消息或非 BPMN 解析错误不参与翻译")
    void shouldIgnoreUnrelatedMessages() {
        assertThat(BpmnValidationExceptionTranslator.translate(null)).isNull();
        assertThat(BpmnValidationExceptionTranslator.translate("  ")).isNull();
        assertThat(BpmnValidationExceptionTranslator.translate("database unavailable")).isNull();
    }

    @Test
    @DisplayName("已知校验项会带上节点和流程上下文")
    void shouldTranslateKnownProblemWithContext() {
        String rawMessage = "Errors while parsing: [Validation set: 'flowable-executable-process' "
                + "| Problem: 'flowable-exclusive-gateway-no-outgoing-seq-flow'] : invalid - "
                + "[Extra info : processDefinitionId = leaveProcess | id = gateway-1 "
                + "| activityName = 金额判断]";

        String translated = BpmnValidationExceptionTranslator.translate(rawMessage);

        assertThat(translated)
                .isEqualTo("排他网关 金额判断（id=gateway-1）缺少出向连线，请检查后重试（流程：leaveProcess）");
    }

    @Test
    @DisplayName("缺少节点信息时使用稳定占位符")
    void shouldUsePlaceholdersWhenNodeContextIsMissing() {
        String rawMessage = "Errors while parsing: [Problem: "
                + "'flowable-activity-has-no-incoming-sequence-flow']";

        String translated = BpmnValidationExceptionTranslator.translate(rawMessage);

        assertThat(translated).isEqualTo("活动 （未命名）（id=?）缺少入向连线，请检查后重试");
    }

    @Test
    @DisplayName("未知校验项降级为可排查的通用提示")
    void shouldFallbackForUnknownProblem() {
        String rawMessage = "Errors while parsing: [Problem: 'flowable-new-validation-rule']";

        String translated = BpmnValidationExceptionTranslator.translate(rawMessage);

        assertThat(translated)
                .isEqualTo("BPMN 流程图不合法（flowable-new-validation-rule），请在流程设计器中修正后重试");
    }

    @Test
    @DisplayName("无法提取校验项时仍返回通用提示")
    void shouldFallbackWhenProblemCodeIsMissing() {
        String translated = BpmnValidationExceptionTranslator.translate("Errors while parsing: malformed xml");

        assertThat(translated)
                .isEqualTo("BPMN 流程图不合法（未知校验项），请在流程设计器中修正后重试");
    }
}

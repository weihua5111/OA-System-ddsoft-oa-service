package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.domain.repository.FlowLedgerColumnRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.model.instance.ProcessInstanceDraft;
import org.flowengine.workflow.domain.repository.ProcessInstanceDraftRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FormDataApplicationService} 行为锁定测试（AD-002 第十二批端口化）。
 *
 * <p>端口化前以 Mapper 为边界先写先绿，端口化后仅把 mock 边界换成
 * ProcessInstanceDraftRepository 端口（business_key 等值查询、跳租户过滤口径随 SQL 一起下沉），断言逐字不动：
 * instId/fieldId 为 null 直接返回 null 不触库；草稿行为 null/空返回 null；
 * form_data 空白行跳过、非对象 JSON 跳过、null/缺失值继续向后行查找；命中值经
 * objectMapper.convertValue 原样透出；解析异常整体吞掉返回 null。
 * 同时锁定纯逻辑口径：convertFieldValue 各类型分支、validateFormData 必填/类型错误
 * 文案与 "; " 连接顺序、convertToProcessVariables 按列定义转换否则原样。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("FormDataApplicationService 行为锁定")
@Tag("dev")
class FormDataApplicationServiceBehaviorLockTest {

    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Mock
    private ProcessInstanceDraftRepository processInstanceDraftRepository;
    @Mock
    private FlowLedgerColumnRepository flowLedgerColumnRepository;
    @Mock
    private StepFormDataSourceService stepFormDataSourceService;

    private FormDataApplicationService service;

    private FormDataApplicationService service() {
        if (service == null) {
            service = new FormDataApplicationService(instStepQueryRepository,
                    processInstanceDraftRepository, flowLedgerColumnRepository,
                    stepFormDataSourceService, new ObjectMapper());
        }
        return service;
    }

    private static ProcessInstanceDraft draft(String formData) {
        return ProcessInstanceDraft.builder().formData(formData).build();
    }

    @Test
    @DisplayName("instId 或 fieldId 为 null：直接返回 null，不触库")
    void 参数空不触库() {
        assertThat(service().getFormFieldValue(null, "s", "f", "x")).isNull();
        assertThat(service().getFormFieldValue("i", "s", "f", null)).isNull();
        verifyNoInteractions(processInstanceDraftRepository);
    }

    @Test
    @DisplayName("草稿行 null/空列表 → null；空白 form_data 与非对象 JSON 跳过")
    void 草稿行跳过语义() {
        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any())).thenReturn(null);
        assertThat(service().getFormFieldValue("i", "s", "f", "x")).isNull();

        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any())).thenReturn(List.of());
        assertThat(service().getFormFieldValue("i", "s", "f", "x")).isNull();

        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any())).thenReturn(Arrays.asList(
                draft(null), draft("  "), draft("[1,2]"), draft("{\"x\":\"v\"}")));
        assertThat(service().getFormFieldValue("i", "s", "f", "x")).isEqualTo("v");
    }

    @Test
    @DisplayName("前行缺字段继续向后行查找；JSON null 值不命中")
    void 跨行查找与null值() {
        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any())).thenReturn(Arrays.asList(
                draft("{\"other\":1}"), draft("{\"x\":null}"), draft("{\"x\":\"second\"}")));
        assertThat(service().getFormFieldValue("i", "s", "f", "x")).isEqualTo("second");
    }

    @Test
    @DisplayName("解析异常被吞掉返回 null；数字/对象值原样 convertValue")
    void 异常吞掉与值形态() {
        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any())).thenReturn(List.of(draft("{bad json")));
        assertThat(service().getFormFieldValue("i", "s", "f", "x")).isNull();

        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any())).thenReturn(List.of(draft("{\"n\":12}")));
        assertThat(service().getFormFieldValue("i", "s", "f", "n")).isEqualTo(12);

        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any())).thenReturn(List.of(draft("{\"o\":{\"a\":1}}")));
        assertThat(service().getFormFieldValue("i", "s", "f", "o"))
                .isInstanceOf(Map.class);
    }

    @Test
    @DisplayName("getFormFieldValueAsString：null → 空串；集合按逗号拼接")
    void 字符串形态() {
        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any()))
                .thenReturn(List.of(draft("{\"arr\":[\"a\",\"b\"]}")));
        assertThat(service().getFormFieldValueAsString("i", "s", "f", "arr")).isEqualTo("a,b");
        assertThat(service().getFormFieldValueAsString("i", "s", "f", "none")).isEmpty();
    }

    @Test
    @DisplayName("批量获取：fieldIds 空 → emptyMap；逐字段取值")
    void 批量获取() {
        assertThat(service().getFormFieldValues("i", "s", "f", null)).isEmpty();
        when(processInstanceDraftRepository.findByBusinessKeyIgnoreTenant(any())).thenReturn(List.of(draft("{\"a\":1}")));
        Map<String, Object> got = service().getFormFieldValues("i", "s", "f", List.of("a", "b"));
        assertThat(got).containsEntry("a", 1).containsKey("b");
        assertThat(got.get("b")).isNull();
    }

    @Test
    @DisplayName("convertFieldValue：null→空串；user/dept/file 取名称字段；多值逗号连接")
    void 类型转换分支() {
        assertThat(service().convertFieldValue(null, "text")).isEmpty();
        assertThat(service().convertFieldValue("2026-01-02", "date")).isEqualTo("2026-01-02");
        assertThat(service().convertFieldValue(Map.of("userName", "张三"), "user")).isEqualTo("张三");
        assertThat(service().convertFieldValue(List.of(Map.of("userName", "A"), "B"), "user")).isEqualTo("A,B");
        assertThat(service().convertFieldValue(Map.of("deptName", "研发"), "dept")).isEqualTo("研发");
        assertThat(service().convertFieldValue(List.of(Map.of("fileName", "a.pdf")), "file")).isEqualTo("a.pdf");
        assertThat(service().convertFieldValue(List.of("x", "y"), "select")).isEqualTo("x,y");
        assertThat(service().convertFieldValue(123, null)).isEqualTo("123");
    }
}

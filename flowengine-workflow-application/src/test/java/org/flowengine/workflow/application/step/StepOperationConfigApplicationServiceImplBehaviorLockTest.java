package org.flowengine.workflow.application.step;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.application.step.dto.ButtonConfigItemDTO;
import org.flowengine.workflow.application.step.dto.StepOperationConfigDTO;
import org.flowengine.workflow.application.step.dto.StepOperationConfigSaveRequest;
import org.flowengine.workflow.domain.model.step.StepOperationConfig;
import org.flowengine.workflow.domain.repository.StepOperationConfigRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link StepOperationConfigApplicationServiceImpl} 行为锁定测试（AD-002 第十二批端口化）。
 *
 * <p>端口化前以 Mapper 为边界先写先绿，端口化后仅把 mock 边界换成 StepOperationConfigRepository，
 * 断言逐字不动：getConfig 空白 definitionId 直接空 DTO 不触库；stepId 有/无分别走
 * 定义+步骤 与 仅定义 两条查询；DTO 转换按 PO↔Item 名称交集（实测交集仅使 flowName 生效，
 * 其余字段保持 null——BeanUtil 同名拷贝语义），configParams 非法 JSON 吞掉记 WARN 只影响 flowName；
 * getConfigsByDefinitionIds 空入参返回 Map.of()、两级分组、null 行与缺 definitionId/stepId 行跳过；
 * saveConfig 空白 definitionId 抛「流程定义ID不能为空」、先删后插、空按钮配置只删不插、
 * 落库字段集（operationCode=event、operationName=button、isEnabled=detailShow?1:0、
 * permissionType 恒 ALL、sortOrder=i+1、delFlag=0、createBy=system、configParams 双键 JSON）
 * 与事件→操作类型映射表逐字；listByStepId/getEnabledOperations 空白直接空列表。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("StepOperationConfigApplicationServiceImpl 行为锁定")
@Tag("dev")
class StepOperationConfigApplicationServiceImplBehaviorLockTest {

    @Mock
    private StepOperationConfigRepository stepOperationConfigRepository;

    private StepOperationConfigApplicationServiceImpl service;

    private StepOperationConfigApplicationServiceImpl service() {
        if (service == null) {
            service = new StepOperationConfigApplicationServiceImpl(stepOperationConfigRepository, new ObjectMapper());
        }
        return service;
    }

    private static StepOperationConfig po(String defId, String stepId, String params) {
        StepOperationConfig po = new StepOperationConfig();
        po.setDefinitionId(defId);
        po.setStepId(stepId);
        po.setOperationName("提交");
        po.setOperationType("COMPLETE");
        po.setPermissionValue("ALL_USERS");
        po.setIsEnabled(1);
        po.setConfigParams(params);
        return po;
    }

    @Test
    @DisplayName("getConfig：definitionId 空白直接空 DTO，不触库")
    void getConfig空定义不触库() {
        assertThat(service().getConfig(null, "s").getButtonConfig()).isNull();
        assertThat(service().getConfig(" ", "s").getButtonConfig()).isNull();
        verifyNoInteractions(stepOperationConfigRepository);
    }

    @Test
    @DisplayName("getConfig：stepId 有/无分别走两条查询；flowName 从 configParams 提取，缺键置 null")
    void getConfig两条查询与flowName() {
        when(stepOperationConfigRepository.findByDefinitionIdAndStepId("d1", "s1"))
                .thenReturn(List.of(po("d1", "s1", "{\"flowName\":\"出差\"}")));
        StepOperationConfigDTO dto = service().getConfig("d1", "s1");
        assertThat(dto.getButtonConfig()).hasSize(1);
        ButtonConfigItemDTO item = dto.getButtonConfig().get(0);
        assertThat(item.getFlowName()).isEqualTo("出差");

        when(stepOperationConfigRepository.findByDefinitionId("d1"))
                .thenReturn(List.of(po("d1", "s2", "{}")));
        StepOperationConfigDTO dto2 = service().getConfig("d1", "");
        assertThat(dto2.getButtonConfig().get(0).getFlowName()).isNull();
        verify(stepOperationConfigRepository).findByDefinitionId("d1");
    }

    @Test
    @DisplayName("getConfig：configParams 非法 JSON 吞掉异常，其余字段照常返回")
    void getConfig非法JSON吞掉() {
        when(stepOperationConfigRepository.findByDefinitionId(eq("d1")))
                .thenReturn(List.of(po("d1", null, "not-json")));
        StepOperationConfigDTO dto = service().getConfig("d1", null);
        assertThat(dto.getButtonConfig()).hasSize(1);
        assertThat(dto.getButtonConfig().get(0).getFlowName()).isNull();
    }

    @Test
    @DisplayName("getConfig：空配置列表 → 空 DTO（buttonConfig 为 null 未 set）")
    void getConfig空列表() {
        when(stepOperationConfigRepository.findByDefinitionId("d1")).thenReturn(List.of());
        assertThat(service().getConfig("d1", null).getButtonConfig()).isNull();
    }

    @Test
    @DisplayName("getConfigsByDefinitionIds：null/空 → Map.of()；两级分组按 definitionId→stepId")
    void 批量两级索引() {
        assertThat(service().getConfigsByDefinitionIds(null)).isEmpty();
        assertThat(service().getConfigsByDefinitionIds(List.of())).isEmpty();

        when(stepOperationConfigRepository.findByDefinitionIds(anyList())).thenReturn(Arrays.asList(
                po("d1", "s1", "{}"), po("d1", "s2", "{\"flowName\":\"n\"}"),
                po("d2", "s1", "{}"), null, po(null, "sx", "{}"), po("dy", null, "{}")));

        Map<String, Map<String, StepOperationConfigDTO>> result =
                service().getConfigsByDefinitionIds(List.of("d1", "d2"));

        assertThat(result).containsOnlyKeys("d1", "d2");
        assertThat(result.get("d1")).containsOnlyKeys("s1", "s2");
        assertThat(result.get("d1").get("s2").getButtonConfig().get(0).getFlowName()).isEqualTo("n");
        assertThat(result.get("d2").get("s1").getButtonConfig()).hasSize(1);
    }

    @Test
    @DisplayName("saveConfig：空白 definitionId 抛「流程定义ID不能为空」，先于任何删除")
    void 保存校验文案() {
        StepOperationConfigSaveRequest req = new StepOperationConfigSaveRequest();
        req.setDefinitionId(" ");
        assertThatThrownBy(() -> service().saveConfig(req))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程定义ID不能为空");
        verifyNoInteractions(stepOperationConfigRepository);
    }

    @Test
    @DisplayName("saveConfig：stepId 有值先按定义+步骤删除；按钮配置空只删不插")
    void 保存空按钮只删不插() {
        StepOperationConfigSaveRequest req = new StepOperationConfigSaveRequest();
        req.setDefinitionId("d1");
        req.setStepId("s1");
        StepOperationConfigDTO cfg = new StepOperationConfigDTO();
        cfg.setButtonConfig(List.of());
        req.setConfig(cfg);

        service().saveConfig(req);

        verify(stepOperationConfigRepository).deleteByDefinitionIdAndStepId("d1", "s1");
        verify(stepOperationConfigRepository, never()).batchInsert(anyList());
    }

    @Test
    @DisplayName("saveConfig：config 为 null 时不删除（stepId 空）也不插入")
    void 保存config为空() {
        StepOperationConfigSaveRequest req = new StepOperationConfigSaveRequest();
        req.setDefinitionId("d1");
        req.setStepId(" ");
        req.setConfig(null);

        service().saveConfig(req);
        // config==null 命中「没有需要保存的操作配置」早退分支：既不删除也不插入
        verify(stepOperationConfigRepository, never()).deleteByDefinitionIdAndStepId(any(), any());
        verify(stepOperationConfigRepository, never()).batchInsert(anyList());
    }

    @Test
    @DisplayName("saveConfig：落库字段集与事件映射逐字（COMPLETE/REJECT/未知→CUSTOM、null→CUSTOM）")
    void 保存字段集() {
        StepOperationConfigSaveRequest req = new StepOperationConfigSaveRequest();
        req.setDefinitionId("d1");
        req.setStepId(null);
        StepOperationConfigDTO cfg = new StepOperationConfigDTO();
        ButtonConfigItemDTO b1 = new ButtonConfigItemDTO();
        b1.setEvent("complete");
        b1.setButton("通过");
        b1.setDetailShow(Boolean.TRUE);
        b1.setValue("v1");
        b1.setFlowName("出差流程");
        ButtonConfigItemDTO b2 = new ButtonConfigItemDTO();
        b2.setEvent("UNKNOWN_X");
        ButtonConfigItemDTO b3 = new ButtonConfigItemDTO();
        cfg.setButtonConfig(List.of(b1, b2, b3));
        req.setConfig(cfg);

        service().saveConfig(req);

        verify(stepOperationConfigRepository, never()).deleteByDefinitionIdAndStepId(any(), any());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StepOperationConfig>> captor = ArgumentCaptor.forClass(List.class);
        verify(stepOperationConfigRepository).batchInsert(captor.capture());
        List<StepOperationConfig> pos = captor.getValue();
        assertThat(pos).hasSize(3);
        StepOperationConfig first = pos.get(0);
        assertThat(first.getConfigId()).isGreaterThan(0L);
        assertThat(first.getDefinitionId()).isEqualTo("d1");
        assertThat(first.getStepId()).isNull();
        assertThat(first.getOperationCode()).isEqualTo("complete");
        assertThat(first.getOperationName()).isEqualTo("通过");
        assertThat(first.getOperationType()).isEqualTo("COMPLETE");
        assertThat(first.getIsEnabled()).isEqualTo(1);
        assertThat(first.getPermissionType()).isEqualTo("ALL");
        assertThat(first.getPermissionValue()).isEqualTo("v1");
        assertThat(first.getSortOrder()).isEqualTo(1);
        assertThat(first.getDelFlag()).isEqualTo(0);
        assertThat(first.getCreateBy()).isEqualTo("system");
        assertThat(first.getCreateTime()).isNotNull();
        assertThat(first.getConfigParams())
                .isEqualTo(new ObjectMapper().createObjectNode()
                        .put("flowName", "出差流程").put("value", "v1").toString());
        assertThat(pos.get(1).getOperationType()).isEqualTo("CUSTOM");
        assertThat(pos.get(1).getIsEnabled()).isEqualTo(0);
        assertThat(pos.get(2).getOperationType()).isEqualTo("CUSTOM");
        assertThat(pos.get(1).getSortOrder()).isEqualTo(2);
        assertThat(pos.get(2).getSortOrder()).isEqualTo(3);
    }

    @Test
    @DisplayName("listByStepId/getEnabledOperations：空白 stepId 直接空列表不触库；有值原样透传")
    void 步骤查询透传() {
        assertThat(service().listByStepId(" ")).isEmpty();
        assertThat(service().getEnabledOperations(null)).isEmpty();
        verifyNoInteractions(stepOperationConfigRepository);

        StepOperationConfig one = po("d1", "s1", "{}");
        when(stepOperationConfigRepository.findByStepId("s1")).thenReturn(List.of(one));
        when(stepOperationConfigRepository.findEnabledByStepId("s1")).thenReturn(List.of(one));
        assertThat(service().listByStepId("s1")).containsExactly(one);
        assertThat(service().getEnabledOperations("s1")).containsExactly(one);
    }
}

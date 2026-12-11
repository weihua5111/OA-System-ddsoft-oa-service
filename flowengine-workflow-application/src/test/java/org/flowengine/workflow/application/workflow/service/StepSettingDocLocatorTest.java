package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link StepSettingDocLocator} 行为锁定测试（AD-002 第四批端口化先行）。
 *
 * <p>锁住：快照三种落库格式（数组/单对象/平铺 map）的解析、text 节点与对象节点的取值差异、
 * 快照缺失时 legacy 表回退的 modelId 口径（procDefinitionDbId 优先、modelid 兜底）、
 * 以及「任何读取/解析失败都返回 null，绝不阻断提交主链路」的失败取向。
 * 端口化只允许替换注入类型，断言不得改动。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StepSettingDocLocator 行为锁定")
@Tag("dev")
class StepSettingDocLocatorTest {

    private static final String INST_ID = "inst-001";
    private static final String STEP_ID = "Activity_001";
    private static final String FIELD = "collaborationConfig";

    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private StepSettingRepository stepSettingLegacyRepository;

    private StepSettingDocLocator locator;

    @BeforeEach
    void setUp() {
        locator = new StepSettingDocLocator(instInfoRepository, stepSettingLegacyRepository, new ObjectMapper());
    }

    private static InstInfo inst(String snapshot) {
        return InstInfo.builder()
                .instId(INST_ID)
                .snapshotStepSettings(snapshot)
                .procDefinitionDbId(2082744405316296706L)
                .modelid("model-key-001")
                .procVersion(3)
                .build();
    }

    @Test
    @DisplayName("任一入参为 null 直接返回 null，不查库")
    void null_args_should_return_null_without_query() {
        assertThat(locator.getConfigJson(null, STEP_ID, FIELD)).isNull();
        assertThat(locator.getConfigJson(INST_ID, null, FIELD)).isNull();
        assertThat(locator.getConfigJson(INST_ID, STEP_ID, null)).isNull();
        verifyNoInteractions(instInfoRepository, stepSettingLegacyRepository);
    }

    @Test
    @DisplayName("实例不存在返回 null，不回退 legacy")
    void missing_inst_should_return_null() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.empty());

        assertThat(locator.getConfigJson(INST_ID, STEP_ID, FIELD)).isNull();
        verifyNoInteractions(stepSettingLegacyRepository);
    }

    @Test
    @DisplayName("主流数组格式快照命中：text 节点取原文，不再回退 legacy")
    void array_snapshot_text_node_should_win() {
        String doc = "{\"mode\":\"all\"}";
        String snapshot = "[{\"stepId\":\"" + STEP_ID + "\",\"doc\":{\"" + FIELD + "\":"
                + new ObjectMapper().valueToTree(doc) + "}}]";
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(snapshot)));

        assertThat(locator.getConfigJson(INST_ID, STEP_ID, FIELD)).isEqualTo(doc);
        verifyNoInteractions(stepSettingLegacyRepository);
    }

    @Test
    @DisplayName("旧版单对象格式快照命中；doc 内列值为对象时取 toString 紧凑 JSON")
    void single_object_snapshot_object_node_should_toString() {
        String snapshot = "{\"stepId\":\"" + STEP_ID + "\",\"doc\":{\"" + FIELD + "\":{\"mode\":\"all\"}}}";
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(snapshot)));

        assertThat(locator.getConfigJson(INST_ID, STEP_ID, FIELD)).isEqualTo("{\"mode\":\"all\"}");
    }

    @Test
    @DisplayName("历史平铺 map 格式快照命中")
    void flat_map_snapshot_should_hit() {
        String snapshot = "{\"" + STEP_ID + "\":{\"" + FIELD + "\":\"cfg\"}}";
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(snapshot)));

        assertThat(locator.getConfigJson(INST_ID, STEP_ID, FIELD)).isEqualTo("cfg");
    }

    @Test
    @DisplayName("快照缺该步骤/该列时回退 legacy：modelId 优先取 procDefinitionDbId")
    void missing_snapshot_field_should_fallback_with_proc_definition_db_id() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(null)));
        StepSetting legacy = StepSetting.builder().collaborationConfig("legacy-cfg").build();
        when(stepSettingLegacyRepository.findOne("2082744405316296706", 3, STEP_ID))
                .thenReturn(Optional.of(legacy));

        assertThat(locator.getConfigJson(INST_ID, STEP_ID, FIELD)).isEqualTo("legacy-cfg");
        verifyNoMoreInteractions(stepSettingLegacyRepository);
    }

    @Test
    @DisplayName("老实例 procDefinitionDbId 为空时用 modelid 定位 legacy；automationConfig 列同口径")
    void null_db_id_should_fallback_to_modelid() {
        InstInfo po = inst(null);
        po.setProcDefinitionDbId(null);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(po));
        StepSetting legacy = StepSetting.builder().automationConfig("auto-cfg").build();
        when(stepSettingLegacyRepository.findOne("model-key-001", 3, STEP_ID))
                .thenReturn(Optional.of(legacy));

        assertThat(locator.getConfigJson(INST_ID, STEP_ID, "automationConfig")).isEqualTo("auto-cfg");
    }

    @Test
    @DisplayName("modelId 缺失或 procVersion 为空时返回 null，不查 legacy")
    void missing_model_or_version_should_return_null() {
        InstInfo noModel = inst(null);
        noModel.setProcDefinitionDbId(null);
        noModel.setModelid(" ");
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(noModel));
        assertThat(locator.getConfigJson(INST_ID, STEP_ID, FIELD)).isNull();

        InstInfo noVersion = inst(null);
        noVersion.setProcVersion(null);
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(noVersion));
        assertThat(locator.getConfigJson(INST_ID, STEP_ID, FIELD)).isNull();

        verifyNoInteractions(stepSettingLegacyRepository);
    }

    @Test
    @DisplayName("legacy 无行或未知列名返回 null")
    void legacy_miss_or_unknown_field_should_return_null() {
        when(instInfoRepository.findByInstId(INST_ID)).thenReturn(Optional.of(inst(null)));
        when(stepSettingLegacyRepository.findOne(anyString(), org.mockito.ArgumentMatchers.eq(3), anyString()))
                .thenReturn(Optional.empty());
        assertThat(locator.getConfigJson(INST_ID, STEP_ID, FIELD)).isNull();

        StepSetting legacy = StepSetting.builder().collaborationConfig("cfg").build();
        when(stepSettingLegacyRepository.findOne("2082744405316296706", 3, STEP_ID))
                .thenReturn(Optional.of(legacy));
        assertThat(locator.getConfigJson(INST_ID, STEP_ID, "unknownColumn")).isNull();
    }

    @Test
    @DisplayName("读取/解析失败一律返回 null（失败取向：不阻断提交主链路）")
    void any_failure_should_return_null() {
        when(instInfoRepository.findByInstId(INST_ID)).thenThrow(new RuntimeException("db down"));
        assertThat(locator.getConfigJson(INST_ID, STEP_ID, FIELD)).isNull();

        // thenThrow 之后再 when() 会真调 mock 触发上抛，改用 doReturn 重新打桩
        org.mockito.Mockito.doReturn(Optional.of(inst("not-a-json"))).when(instInfoRepository).findByInstId(INST_ID);
        assertThat(locator.getConfigJson(INST_ID, STEP_ID, FIELD)).isNull();
    }
}
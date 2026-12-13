package org.flowengine.workflow.application.step.service;

import org.flowengine.workflow.application.step.dto.OaVStepDTO;
import org.flowengine.workflow.application.step.dto.OaVStepSaveRequest;
import org.flowengine.workflow.domain.model.step.OaVStep;
import org.flowengine.workflow.domain.repository.OaVStepRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link OaVStepApplicationService} 行为锁定测试（AD-002 第十二批端口化）。
 *
 * <p>端口化前以 Mapper 为边界先写先绿，端口化后仅把 mock 边界换成 OaVStepRepository，断言逐字不动：
 * getByModelId 的 null/空 → 空列表与 12 字段逐位 DTO 映射；getOavSteps 的 delFlag null/0 过滤与
 * 12 键 Map（键名逐字，含 camelCase conditionExpr）；getOaVSteps 委托小写版；save 有 id 走 update；
 * insert 命中后按 stepid+vstepid 反查取 ID（未命中返回 null）；insert 影响行数 0 → null；
 * update 无 id 直接 false 不触库；delete/deleteByVStepId 以影响行数>0 为真；batchSave 计数非 null；
 * copyToStep 按目标模型查询后以 stepid==源步骤过滤再逐条 save。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("OaVStepApplicationService 行为锁定")
@Tag("dev")
class OaVStepApplicationServiceBehaviorLockTest {

    private static final LocalDateTime T1 = LocalDateTime.of(2026, 12, 1, 10, 0, 0);

    @Mock
    private OaVStepRepository oaVStepRepository;

    private OaVStepApplicationService service;

    private OaVStepApplicationService service() {
        if (service == null) {
            service = new OaVStepApplicationService(oaVStepRepository);
        }
        return service;
    }

    private static OaVStep po(Long id, String modelid, String stepid, Integer vstepid, Integer delFlag) {
        OaVStep po = new OaVStep();
        po.setId(id);
        po.setModelid(modelid);
        po.setStepid(stepid);
        po.setVstepid(vstepid);
        po.setVstepname("V" + vstepid);
        po.setType("condition");
        po.setConditionExpr("amt>100");
        po.setAssignType("user");
        po.setAssignValue("u1");
        po.setStepConfig("{}");
        po.setDelFlag(delFlag);
        po.setCreateTime(T1);
        po.setUpdateTime(T1);
        return po;
    }

    @Test
    @DisplayName("getByModelId：mapper 返回 null → 空列表；有行 → 12 字段逐位映射")
    void getByModelId空与安全映射() {
        when(oaVStepRepository.selectByModelId("m-1")).thenReturn(null);
        assertThat(service().getByModelId("m-1")).isEmpty();

        when(oaVStepRepository.selectByModelId("m-1")).thenReturn(List.of(po(7L, "m-1", "s-1", 3, 0)));
        List<OaVStepDTO> dtos = service().getByModelId("m-1");
        assertThat(dtos).hasSize(1);
        OaVStepDTO dto = dtos.get(0);
        assertThat(dto.getId()).isEqualTo(7L);
        assertThat(dto.getModelid()).isEqualTo("m-1");
        assertThat(dto.getStepid()).isEqualTo("s-1");
        assertThat(dto.getVstepid()).isEqualTo(3);
        assertThat(dto.getVstepname()).isEqualTo("V3");
        assertThat(dto.getType()).isEqualTo("condition");
        assertThat(dto.getConditionExpr()).isEqualTo("amt>100");
        assertThat(dto.getAssignType()).isEqualTo("user");
        assertThat(dto.getAssignValue()).isEqualTo("u1");
        assertThat(dto.getStepConfig()).isEqualTo("{}");
        assertThat(dto.getCreateTime()).isEqualTo(T1);
        assertThat(dto.getUpdateTime()).isEqualTo(T1);
    }

    @Test
    @DisplayName("getOavSteps：仅 delFlag null 或 0 的行透出，Map 键名逐字（12 键）")
    void getOavSteps过滤软删并锁定键名() {
        when(oaVStepRepository.selectByModelId("m-1")).thenReturn(Arrays.asList(
                po(1L, "m-1", "s-1", 1, null), po(2L, "m-1", "s-1", 2, 0),
                po(3L, "m-1", "s-1", 3, 1)));

        List<Map<String, Object>> rows = service().getOavSteps("m-1");

        assertThat(rows).hasSize(2);
        Map<String, Object> first = rows.get(0);
        assertThat(first).containsOnlyKeys("id", "modelid", "stepid", "vstepid", "vstepname",
                "type", "conditionExpr", "assignType", "assignValue", "stepConfig",
                "createTime", "updateTime");
        assertThat(first.get("vstepid")).isEqualTo(1);
        assertThat(service().getOaVSteps("m-1")).hasSize(2);
    }

    @Test
    @DisplayName("getById：查无返回 null；命中透出全 12 字段")
    void getById空值语义() {
        when(oaVStepRepository.selectById(9L)).thenReturn(null);
        assertThat(service().getById(9L)).isNull();

        when(oaVStepRepository.selectById(7L)).thenReturn(po(7L, "m-1", "s-1", 3, 0));
        OaVStepDTO dto = service().getById(7L);
        assertThat(dto.getId()).isEqualTo(7L);
        assertThat(dto.getStepid()).isEqualTo("s-1");
    }

    @Test
    @DisplayName("save：已有 id 走 update 分支返回原 id；update 影响行数 0 返回 null")
    void save带id转更新() {
        OaVStepSaveRequest req = new OaVStepSaveRequest(5L, "m-1", "s-1", 2,
                "改名", "condition", "c", "u", "v", "{}");
        when(oaVStepRepository.updateOaVStep(eq(5L), eq("改名"), eq("condition"), eq("c"),
                eq("u"), eq("v"), eq("{}"))).thenReturn(1);
        assertThat(service().save(req)).isEqualTo(5L);

        when(oaVStepRepository.updateOaVStep(eq(6L), any(), any(), any(), any(), any(), any()))
                .thenReturn(0);
        OaVStepSaveRequest fail = new OaVStepSaveRequest(6L, "m-1", "s-1", 2,
                "x", "t", "c", "u", "v", "{}");
        assertThat(service().save(fail)).isNull();
    }

    @Test
    @DisplayName("save 新增：九参逐字落库后按 stepid+vstepid 反查取 ID；未命中返回 null")
    void save新增反查ID() {
        OaVStepSaveRequest req = new OaVStepSaveRequest(null, "m-1", "s-1", 2,
                "v", "t", "c", "u", "a", "cfg");
        when(oaVStepRepository.insertOaVStep("m-1", "s-1", 2, "v", "t", "c", "u", "a", "cfg"))
                .thenReturn(1);
        when(oaVStepRepository.selectByModelId("m-1")).thenReturn(List.of(
                po(8L, "m-1", "s-1", 9, 0), po(9L, "m-1", "s-1", 2, 0)));

        assertThat(service().save(req)).isEqualTo(9L);
    }

    @Test
    @DisplayName("save 新增：反查空列表或影响行数 0 → null")
    void save新增未命中返回null() {
        OaVStepSaveRequest req = new OaVStepSaveRequest(null, "m-1", "s-1", 2,
                "v", "t", "c", "u", "a", "cfg");
        when(oaVStepRepository.insertOaVStep(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(1);
        when(oaVStepRepository.selectByModelId("m-1")).thenReturn(List.of());
        assertThat(service().save(req)).isNull();

        when(oaVStepRepository.insertOaVStep(any(), any(), any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(0);
        assertThat(service().save(req)).isNull();
    }

    @Test
    @DisplayName("update：id 为 null 直接 false，不触库")
    void update缺id不触库() {
        OaVStepSaveRequest req = new OaVStepSaveRequest(null, "m-1", "s-1", 2,
                "v", "t", "c", "u", "a", "cfg");
        assertThat(service().update(req)).isFalse();
        verify(oaVStepRepository, never()).updateOaVStep(anyLong(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("delete/deleteByVStepId：影响行数>0 为真，=0 为假")
    void 删除按影响行数() {
        when(oaVStepRepository.deleteById(4L)).thenReturn(1);
        assertThat(service().delete(4L)).isTrue();
        when(oaVStepRepository.deleteByVStepId(3)).thenReturn(0);
        assertThat(service().deleteByVStepId(3)).isFalse();
    }

    @Test
    @DisplayName("batchSave：仅统计 save 返回非 null 的条数")
    void batchSave计数() {
        when(oaVStepRepository.insertOaVStep(isNull(), isNull(), isNull(), isNull(), isNull(),
                isNull(), isNull(), isNull(), isNull())).thenReturn(0);
        OaVStepSaveRequest ok = new OaVStepSaveRequest(1L, "m", "s", 1, "n", "t", "c", "u", "a", "cfg");
        OaVStepSaveRequest bad = new OaVStepSaveRequest(null, "m", "s", 2, "n", "t", "c", "u", "a", "cfg");
        when(oaVStepRepository.updateOaVStep(eq(1L), any(), any(), any(), any(), any(), any())).thenReturn(1);
        when(oaVStepRepository.insertOaVStep(eq("m"), eq("s"), eq(2), any(), any(), any(), any(), any(), any()))
                .thenReturn(0);

        assertThat(service().batchSave("m", "s", List.of(ok, bad))).isEqualTo(1);
    }

    @Test
    @DisplayName("copyToStep：按目标模型查询、以 stepid==源步骤过滤，逐条以目标步骤落库并计入反查命中的份数")
    void copyToStep按目标模型过滤复制() {
        // 第一次返回源数据（src + other 两行，仅 src 参与复制），第二次为 save 内的反查（命中 dst 行）
        when(oaVStepRepository.selectByModelId("m2")).thenReturn(
                Arrays.asList(po(1L, "m2", "src", 1, 0), po(2L, "m2", "other", 2, 0)),
                List.of(po(3L, "m2", "dst", 1, 0)));
        when(oaVStepRepository.insertOaVStep("m2", "dst", 1, "V1", "condition", "amt>100", "user", "u1", "{}"))
                .thenReturn(1);

        int copied = service().copyToStep("src", "dst", "m2");

        assertThat(copied).isEqualTo(1);
        verify(oaVStepRepository).insertOaVStep(eq("m2"), eq("dst"), eq(1), eq("V1"), eq("condition"),
                eq("amt>100"), eq("user"), eq("u1"), eq("{}"));
        verify(oaVStepRepository, never()).insertOaVStep(eq("m2"), eq("dst"), eq(2), any(), any(),
                any(), any(), any(), any());
    }
}

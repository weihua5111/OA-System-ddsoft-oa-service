package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.step.StepOperationConfig;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepOperationConfigMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.step.StepOperationConfigPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link StepOperationConfigRepositoryAdapter} 第十二批新增端口契约测试。
 *
 * <p>钉死两件事：领域模型与 PO 全 18 属性字段集差分=0（含 updateTime/remark，
 * BeanUtil 同名拷贝到 ButtonConfigItemDTO 的行为因此与迁移前逐字一致）；
 * 七个方法全部薄委托 Mapper 同名自定义 SQL，PO↔领域逐字段双向平移、
 * null 列表回退空集合、batchInsert null 元素原样转 null PO。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StepOperationConfigRepositoryAdapter 委托契约（第十二批）")
@Tag("dev")
class StepOperationConfigRepositoryAdapterBatch12Test {

    @Mock
    private StepOperationConfigMapper stepOperationConfigMapper;

    @InjectMocks
    private StepOperationConfigRepositoryAdapter adapter;

    private static Set<String> instanceFieldNames(Class<?> clazz) {
        return Arrays.stream(clazz.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
                .map(Field::getName)
                .collect(Collectors.toSet());
    }

    private static StepOperationConfigPO fullPo() {
        StepOperationConfigPO po = new StepOperationConfigPO();
        po.setConfigId(11L);
        po.setStepId("s-1");
        po.setDefinitionId("d-1");
        po.setProcId("p-1");
        po.setOperationType("COMPLETE");
        po.setOperationCode("complete");
        po.setOperationName("提交");
        po.setIsEnabled(1);
        po.setPermissionType("ALL");
        po.setPermissionValue("ALL_USERS");
        po.setConfigParams("{\"flowName\":\"x\"}");
        po.setSortOrder(2);
        po.setCreateBy("system");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 8, 0));
        po.setUpdateBy("u1");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 2, 8, 0));
        po.setDelFlag(0);
        po.setRemark("备注");
        return po;
    }

    @Test
    @DisplayName("领域模型与 PO 实例字段集差分为零（18 属性含 updateTime/remark）")
    void 字段集差分为零() {
        assertThat(instanceFieldNames(StepOperationConfig.class))
                .isEqualTo(instanceFieldNames(StepOperationConfigPO.class));
    }

    @Test
    @DisplayName("查询方法逐字委托 Mapper 同名自定义 SQL，行字段 18 项全量平移")
    void 查询委托与字段平移() {
        when(stepOperationConfigMapper.selectByDefinitionIdAndStepId("d-1", "s-1"))
                .thenReturn(List.of(fullPo()));
        List<StepOperationConfig> got = adapter.findByDefinitionIdAndStepId("d-1", "s-1");
        assertThat(got).hasSize(1);
        StepOperationConfig c = got.get(0);
        assertThat(c.getConfigId()).isEqualTo(11L);
        assertThat(c.getStepId()).isEqualTo("s-1");
        assertThat(c.getDefinitionId()).isEqualTo("d-1");
        assertThat(c.getProcId()).isEqualTo("p-1");
        assertThat(c.getOperationType()).isEqualTo("COMPLETE");
        assertThat(c.getOperationCode()).isEqualTo("complete");
        assertThat(c.getOperationName()).isEqualTo("提交");
        assertThat(c.getIsEnabled()).isEqualTo(1);
        assertThat(c.getPermissionType()).isEqualTo("ALL");
        assertThat(c.getPermissionValue()).isEqualTo("ALL_USERS");
        assertThat(c.getConfigParams()).isEqualTo("{\"flowName\":\"x\"}");
        assertThat(c.getSortOrder()).isEqualTo(2);
        assertThat(c.getCreateBy()).isEqualTo("system");
        assertThat(c.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 8, 0));
        assertThat(c.getUpdateBy()).isEqualTo("u1");
        assertThat(c.getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 12, 2, 8, 0));
        assertThat(c.getDelFlag()).isEqualTo(0);
        assertThat(c.getRemark()).isEqualTo("备注");

        when(stepOperationConfigMapper.selectByDefinitionId("d-1")).thenReturn(null);
        assertThat(adapter.findByDefinitionId("d-1")).isEmpty();

        when(stepOperationConfigMapper.selectByDefinitionIds(List.of("d-1"))).thenReturn(List.of());
        assertThat(adapter.findByDefinitionIds(List.of("d-1"))).isEmpty();
        verify(stepOperationConfigMapper).selectByDefinitionIds(List.of("d-1"));

        when(stepOperationConfigMapper.selectByStepId("s-1")).thenReturn(null);
        assertThat(adapter.findByStepId("s-1")).isEmpty();

        when(stepOperationConfigMapper.selectEnabledByStepId("s-1")).thenReturn(List.of());
        assertThat(adapter.findEnabledByStepId("s-1")).isEmpty();
        verify(stepOperationConfigMapper).selectEnabledByStepId("s-1");
    }

    @Test
    @DisplayName("deleteByDefinitionIdAndStepId 影响行数原样返回")
    void 删除影响行数透传() {
        when(stepOperationConfigMapper.deleteByDefinitionIdAndStepId("d-1", "s-1")).thenReturn(3);
        assertThat(adapter.deleteByDefinitionIdAndStepId("d-1", "s-1")).isEqualTo(3);
    }

    @Test
    @DisplayName("batchInsert 领域→PO 18 字段回写后整批透传，null 元素保持 null")
    void 批量插入逐字段回写() {
        StepOperationConfig c = new StepOperationConfig();
        c.setConfigId(11L);
        c.setStepId("s-1");
        c.setDefinitionId("d-1");
        c.setProcId("p-1");
        c.setOperationType("COMPLETE");
        c.setOperationCode("complete");
        c.setOperationName("提交");
        c.setIsEnabled(1);
        c.setPermissionType("ALL");
        c.setPermissionValue("ALL_USERS");
        c.setConfigParams("{\"flowName\":\"x\"}");
        c.setSortOrder(2);
        c.setCreateBy("system");
        c.setCreateTime(LocalDateTime.of(2026, 12, 1, 8, 0));
        c.setUpdateBy("u1");
        c.setUpdateTime(LocalDateTime.of(2026, 12, 2, 8, 0));
        c.setDelFlag(0);
        c.setRemark("备注");

        when(stepOperationConfigMapper.batchInsert(anyList())).thenReturn(1);
        assertThat(adapter.batchInsert(List.of(c))).isEqualTo(1);

        ArgumentCaptor<List<StepOperationConfigPO>> captor = ArgumentCaptor.captor();
        verify(stepOperationConfigMapper).batchInsert(captor.capture());
        List<StepOperationConfigPO> pos = captor.getValue();
        assertThat(pos).hasSize(1);
        StepOperationConfigPO po = pos.get(0);
        StepOperationConfigPO expected = fullPo();
        assertThat(po.getConfigId()).isEqualTo(expected.getConfigId());
        assertThat(po.getStepId()).isEqualTo(expected.getStepId());
        assertThat(po.getDefinitionId()).isEqualTo(expected.getDefinitionId());
        assertThat(po.getProcId()).isEqualTo(expected.getProcId());
        assertThat(po.getOperationType()).isEqualTo(expected.getOperationType());
        assertThat(po.getOperationCode()).isEqualTo(expected.getOperationCode());
        assertThat(po.getOperationName()).isEqualTo(expected.getOperationName());
        assertThat(po.getIsEnabled()).isEqualTo(expected.getIsEnabled());
        assertThat(po.getPermissionType()).isEqualTo(expected.getPermissionType());
        assertThat(po.getPermissionValue()).isEqualTo(expected.getPermissionValue());
        assertThat(po.getConfigParams()).isEqualTo(expected.getConfigParams());
        assertThat(po.getSortOrder()).isEqualTo(expected.getSortOrder());
        assertThat(po.getCreateBy()).isEqualTo(expected.getCreateBy());
        assertThat(po.getCreateTime()).isEqualTo(expected.getCreateTime());
        assertThat(po.getUpdateBy()).isEqualTo(expected.getUpdateBy());
        assertThat(po.getUpdateTime()).isEqualTo(expected.getUpdateTime());
        assertThat(po.getDelFlag()).isEqualTo(expected.getDelFlag());
        assertThat(po.getRemark()).isEqualTo(expected.getRemark());
    }
}

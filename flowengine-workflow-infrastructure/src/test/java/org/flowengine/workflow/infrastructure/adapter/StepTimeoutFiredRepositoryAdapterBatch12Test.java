package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.step.StepTimeoutFired;
import org.flowengine.workflow.infrastructure.workflow.mapper.StepTimeoutFiredMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.StepTimeoutFiredPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link StepTimeoutFiredRepositoryAdapter} 第十二批新增端口契约测试。
 *
 * <p>钉死领域模型与 PO 六字段集差分=0（instId/stepId/stepName/receiveTime/limitTime/firedAt）；
 * findTimeoutCandidates 原样委托候选扫描 SQL 并逐字段平移、null 回退空列表；
 * insertIfAbsent 影响行数原样透传（抢占语义 0/1 不加工）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("StepTimeoutFiredRepositoryAdapter 委托契约（第十二批）")
@Tag("dev")
class StepTimeoutFiredRepositoryAdapterBatch12Test {

    @Mock
    private StepTimeoutFiredMapper stepTimeoutFiredMapper;

    @InjectMocks
    private StepTimeoutFiredRepositoryAdapter adapter;

    private static Set<String> instanceFieldNames(Class<?> clazz) {
        return Arrays.stream(clazz.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
                .map(Field::getName)
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("领域模型与 PO 实例字段集差分为零（六字段）")
    void 字段集差分为零() {
        assertThat(instanceFieldNames(StepTimeoutFired.class))
                .isEqualTo(instanceFieldNames(StepTimeoutFiredPO.class));
    }

    @Test
    @DisplayName("候选扫描逐字段平移；Mapper 返回 null 回退空列表")
    void 候选扫描平移与空回退() {
        StepTimeoutFiredPO po = new StepTimeoutFiredPO();
        po.setInstId("i-1");
        po.setStepId("s-1");
        po.setStepName("审批");
        po.setReceiveTime(LocalDateTime.of(2026, 12, 1, 8, 0));
        po.setLimitTime(24);
        po.setFiredAt(null);
        when(stepTimeoutFiredMapper.selectTimeoutCandidates()).thenReturn(List.of(po));

        List<StepTimeoutFired> got = adapter.findTimeoutCandidates();

        assertThat(got).hasSize(1);
        assertThat(got.get(0).getInstId()).isEqualTo("i-1");
        assertThat(got.get(0).getStepId()).isEqualTo("s-1");
        assertThat(got.get(0).getStepName()).isEqualTo("审批");
        assertThat(got.get(0).getReceiveTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 8, 0));
        assertThat(got.get(0).getLimitTime()).isEqualTo(24);
        assertThat(got.get(0).getFiredAt()).isNull();

        when(stepTimeoutFiredMapper.selectTimeoutCandidates()).thenReturn(null);
        assertThat(adapter.findTimeoutCandidates()).isEmpty();
        verify(stepTimeoutFiredMapper, org.mockito.Mockito.times(2)).selectTimeoutCandidates();
    }

    @Test
    @DisplayName("insertIfAbsent 抢占影响行数原样透传")
    void 抢占行数透传() {
        when(stepTimeoutFiredMapper.insertIfAbsent("i-1", "s-1")).thenReturn(1);
        assertThat(adapter.insertIfAbsent("i-1", "s-1")).isEqualTo(1);
        when(stepTimeoutFiredMapper.insertIfAbsent("i-2", "s-2")).thenReturn(0);
        assertThat(adapter.insertIfAbsent("i-2", "s-2")).isEqualTo(0);
    }
}

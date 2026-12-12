package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcInfoPO;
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
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProcInfoRepositoryAdapter} 第九批新增方法委托契约测试。
 *
 * <p>钉死 findLatestByModelId/updateById 薄委托，以及第九批补齐的
 * ProcInfoPO 全 25 字段读写对称（含 7 个界面配置列）——
 * FlowableModelEditorService.syncVersionAfterDeploy 的整行读改写
 * 依赖非 null 字段写回口径与旧 PO 直连一致，漏一列即改行为。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProcInfoRepositoryAdapter 委托契约（第九批）")
@Tag("dev")
class ProcInfoRepositoryAdapterBatch9Test {

    @Mock
    private ProcInfoMapper procInfoMapper;

    @InjectMocks
    private ProcInfoRepositoryAdapter adapter;

    private static ProcInfoPO fullPo() {
        ProcInfoPO po = new ProcInfoPO();
        po.setId(5L);
        po.setProcId("p1");
        po.setProcKey("k1");
        po.setVersion(2);
        po.setProcVersion(2);
        po.setName("流程A");
        po.setCateid(7L);
        po.setModelid("9");
        po.setDeployid("dep-1");
        po.setStepid("s1");
        po.setFormid("f1");
        po.setFrmver("1");
        po.setCreator("sys_user:7");
        po.setCreatime(LocalDateTime.of(2026, 1, 1, 0, 0));
        po.setDescription("描述");
        po.setLatest(1);
        po.setStatus(1);
        po.setDelFlag(0);
        po.setStartFlowAppButton(1);
        po.setIsDisplay(0);
        po.setFlowAppButton("[]");
        po.setCustomButton("[]");
        po.setHeadPosition("top");
        po.setUpAndDownSpacing("8");
        po.setOriginalAngle("0");
        return po;
    }

    private static Set<String> instanceFieldNames(Class<?> clazz) {
        return Arrays.stream(clazz.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic())
                .map(Field::getName)
                .collect(Collectors.toSet());
    }

    @Test
    @DisplayName("领域模型与 PO 实例字段集差分为零（25 字段平移，含 7 个界面配置列）")
    void 字段集差分为零() {
        assertThat(instanceFieldNames(ProcInfo.class))
                .isEqualTo(instanceFieldNames(ProcInfoPO.class));
    }

    @Test
    @DisplayName("findLatestByModelId：selectLatestByModelId 原样转交，全 25 字段读侧映射")
    void findLatestByModelId薄委托与全字段映射() {
        ProcInfoPO po = fullPo();
        when(procInfoMapper.selectLatestByModelId("9")).thenReturn(po);

        ProcInfo d = adapter.findLatestByModelId("9");

        assertThat(d.getId()).isEqualTo(5L);
        assertThat(d.getProcId()).isEqualTo("p1");
        assertThat(d.getProcKey()).isEqualTo("k1");
        assertThat(d.getVersion()).isEqualTo(2);
        assertThat(d.getProcVersion()).isEqualTo(2);
        assertThat(d.getName()).isEqualTo("流程A");
        assertThat(d.getCateid()).isEqualTo(7L);
        assertThat(d.getModelid()).isEqualTo("9");
        assertThat(d.getDeployid()).isEqualTo("dep-1");
        assertThat(d.getStepid()).isEqualTo("s1");
        assertThat(d.getFormid()).isEqualTo("f1");
        assertThat(d.getFrmver()).isEqualTo("1");
        assertThat(d.getCreator()).isEqualTo("sys_user:7");
        assertThat(d.getCreatime()).isEqualTo(LocalDateTime.of(2026, 1, 1, 0, 0));
        assertThat(d.getDescription()).isEqualTo("描述");
        assertThat(d.getLatest()).isEqualTo(1);
        assertThat(d.getStatus()).isEqualTo(1);
        assertThat(d.getDelFlag()).isEqualTo(0);
        assertThat(d.getStartFlowAppButton()).isEqualTo(1);
        assertThat(d.getIsDisplay()).isEqualTo(0);
        assertThat(d.getFlowAppButton()).isEqualTo("[]");
        assertThat(d.getCustomButton()).isEqualTo("[]");
        assertThat(d.getHeadPosition()).isEqualTo("top");
        assertThat(d.getUpAndDownSpacing()).isEqualTo("8");
        assertThat(d.getOriginalAngle()).isEqualTo("0");
        verify(procInfoMapper).selectLatestByModelId("9");
        verifyNoMoreInteractions(procInfoMapper);
    }

    @Test
    @DisplayName("findLatestByModelId：未命中返回 null")
    void findLatestByModelId_null语义() {
        when(procInfoMapper.selectLatestByModelId("none")).thenReturn(null);
        assertThat(adapter.findLatestByModelId("none")).isNull();
    }

    @Test
    @DisplayName("updateById：读改写全 25 字段原值回写（仅 version/procVersion 变更），影响行数透传")
    void updateById整行读改写不丢列() {
        ProcInfoPO source = fullPo();
        when(procInfoMapper.selectLatestByKey("k1")).thenReturn(source);
        ProcInfo d = adapter.findLatestByKey("k1");
        d.setVersion(3);
        d.setProcVersion(3);
        when(procInfoMapper.updateById(org.mockito.ArgumentMatchers.any(ProcInfoPO.class))).thenReturn(1);

        assertThat(adapter.updateById(d)).isEqualTo(1);

        ArgumentCaptor<ProcInfoPO> cap = ArgumentCaptor.forClass(ProcInfoPO.class);
        verify(procInfoMapper).updateById(cap.capture());
        ProcInfoPO w = cap.getValue();
        assertThat(w.getVersion()).isEqualTo(3);
        assertThat(w.getProcVersion()).isEqualTo(3);
        assertThat(w.getId()).isEqualTo(source.getId());
        assertThat(w.getProcId()).isEqualTo(source.getProcId());
        assertThat(w.getProcKey()).isEqualTo(source.getProcKey());
        assertThat(w.getName()).isEqualTo(source.getName());
        assertThat(w.getCateid()).isEqualTo(source.getCateid());
        assertThat(w.getModelid()).isEqualTo(source.getModelid());
        assertThat(w.getDeployid()).isEqualTo(source.getDeployid());
        assertThat(w.getStepid()).isEqualTo(source.getStepid());
        assertThat(w.getFormid()).isEqualTo(source.getFormid());
        assertThat(w.getFrmver()).isEqualTo(source.getFrmver());
        assertThat(w.getCreator()).isEqualTo(source.getCreator());
        assertThat(w.getCreatime()).isEqualTo(source.getCreatime());
        assertThat(w.getDescription()).isEqualTo(source.getDescription());
        assertThat(w.getLatest()).isEqualTo(source.getLatest());
        assertThat(w.getStatus()).isEqualTo(source.getStatus());
        assertThat(w.getDelFlag()).isEqualTo(source.getDelFlag());
        assertThat(w.getStartFlowAppButton()).isEqualTo(source.getStartFlowAppButton());
        assertThat(w.getIsDisplay()).isEqualTo(source.getIsDisplay());
        assertThat(w.getFlowAppButton()).isEqualTo(source.getFlowAppButton());
        assertThat(w.getCustomButton()).isEqualTo(source.getCustomButton());
        assertThat(w.getHeadPosition()).isEqualTo(source.getHeadPosition());
        assertThat(w.getUpAndDownSpacing()).isEqualTo(source.getUpAndDownSpacing());
        assertThat(w.getOriginalAngle()).isEqualTo(source.getOriginalAngle());
    }
}
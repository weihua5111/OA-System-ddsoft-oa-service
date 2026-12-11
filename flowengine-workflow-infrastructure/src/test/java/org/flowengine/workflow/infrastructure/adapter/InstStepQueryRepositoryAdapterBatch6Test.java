package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.workflow.domain.model.instance.InstStep;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link InstStepQueryRepositoryAdapter} 第六批新增方法的委托契约测试
 * （SubmitPostProcess/StartStep/ProcessInfo 注入端口化）。
 *
 * <p>钉死：insert 全字段转 PO 原样转交 MP insert（与 insertIfAbsent 的
 * ON CONFLICT DO NOTHING 刻意不同，冲突异常不吞）、listByInstId 仅 inst_id 等值、
 * 无 del_flag 过滤、无排序（与 findTimelineByInstId/findStepsByInstId 口径分立）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstStepQueryRepositoryAdapter 委托契约（第六批）")
@Tag("dev")
class InstStepQueryRepositoryAdapterBatch6Test {

    @Mock
    private InstStepMapper instStepMapper;

    @InjectMocks
    private InstStepQueryRepositoryAdapter adapter;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(InstStepPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, InstStepPO.class);
    }

    @Test
    @DisplayName("insert：14 字段全量转 PO 原样转交 MP insert，影响行数不做加工")
    void insert全字段转PO() {
        InstStep step = new InstStep();
        step.setId(1L);
        step.setStepInstanceId("si-001");
        step.setInstId("inst-001");
        step.setProcId("pid-001");
        step.setStepId("s1");
        step.setStepName("部门审批");
        step.setSortNo(2);
        step.setFormData("{}");
        step.setReceiveTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        step.setDealTime(LocalDateTime.of(2026, 12, 1, 11, 0));
        step.setDealUser("1001");
        step.setCurhandler("1001,1002");
        step.setDeleteStatus(0);
        step.setDelFlag(0);
        when(instStepMapper.insert(any(InstStepPO.class))).thenReturn(1);

        assertThat(adapter.insert(step)).isEqualTo(1);

        ArgumentCaptor<InstStepPO> captor = ArgumentCaptor.forClass(InstStepPO.class);
        verify(instStepMapper).insert(captor.capture());
        InstStepPO po = captor.getValue();
        assertThat(po.getId()).isEqualTo(1L);
        assertThat(po.getStepInstanceId()).isEqualTo("si-001");
        assertThat(po.getInstId()).isEqualTo("inst-001");
        assertThat(po.getProcId()).isEqualTo("pid-001");
        assertThat(po.getStepId()).isEqualTo("s1");
        assertThat(po.getStepName()).isEqualTo("部门审批");
        assertThat(po.getSortNo()).isEqualTo(2);
        assertThat(po.getFormData()).isEqualTo("{}");
        assertThat(po.getReceiveTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0));
        assertThat(po.getDealTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 11, 0));
        assertThat(po.getDealUser()).isEqualTo("1001");
        assertThat(po.getCurhandler()).isEqualTo("1001,1002");
        assertThat(po.getDeleteStatus()).isEqualTo(0);
        assertThat(po.getDelFlag()).isEqualTo(0);
        verifyNoMoreInteractions(instStepMapper);
    }

    @Test
    @DisplayName("insert：Mapper 异常原样上抛（启动/提交链路靠它回滚），不吞不兜底")
    void insert异常不吞() {
        when(instStepMapper.insert(any(InstStepPO.class))).thenThrow(new RuntimeException("dup key"));

        assertThatThrownBy(() -> adapter.insert(new InstStep()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("dup key");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("listByInstId：仅 inst_id 等值，无 del_flag 过滤、无排序；null→空列表")
    void listByInstIdWrapper逐字() {
        InstStepPO po = new InstStepPO();
        po.setInstId("inst-001");
        po.setStepId("s1");
        po.setReceiveTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        when(instStepMapper.selectList(any())).thenReturn(List.of(po));

        List<InstStep> result = adapter.listByInstId("inst-001");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getStepId()).isEqualTo("s1");
        assertThat(result.get(0).getReceiveTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0));

        ArgumentCaptor<LambdaQueryWrapper<InstStepPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instStepMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("inst_id =");
        assertThat(sql).doesNotContain("del_flag");
        assertThat(sql).doesNotContain("ORDER BY");

        when(instStepMapper.selectList(any())).thenReturn(null);
        assertThat(adapter.listByInstId("inst-002")).isEmpty();
    }
}
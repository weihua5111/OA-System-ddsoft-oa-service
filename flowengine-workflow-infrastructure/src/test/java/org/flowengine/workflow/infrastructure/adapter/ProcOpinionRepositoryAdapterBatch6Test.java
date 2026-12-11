package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.workflow.domain.model.opinion.ProcOpinion;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcOpinionMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcOpinionPO;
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
 * {@link ProcOpinionRepositoryAdapter} 第六批新增方法的委托契约测试
 * （ProcessInfoApplicationService 注入端口化）。
 *
 * <p>钉死：insert 全字段转 PO（20 字段对称，userId 内存字段不落列由 PO 注解承载）、
 * 各查询 Wrapper 与迁移前 service 直拼逐字对应（等值/可选条件/ge-lt 左闭右开/
 * 升降序/LIMIT 1）、PO→领域全字段映射不漂移、null 语义与异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProcOpinionRepositoryAdapter 委托契约（第六批）")
@Tag("dev")
class ProcOpinionRepositoryAdapterBatch6Test {

    @Mock
    private ProcOpinionMapper procOpinionMapper;

    @InjectMocks
    private ProcOpinionRepositoryAdapter adapter;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(ProcOpinionPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, ProcOpinionPO.class);
    }

    private static ProcOpinion fullDomain() {
        ProcOpinion op = new ProcOpinion();
        op.setId(1L);
        op.setInstId("inst-001");
        op.setTaskId("task-001");
        op.setStepId("s1");
        op.setStepName("部门审批");
        op.setApprover("1001");
        op.setApproverName("张三");
        op.setUserId("mem-only");
        op.setUserName("zhangsan");
        op.setType("host");
        op.setOpinion("同意");
        op.setResult("approve");
        op.setAttachments("[]");
        op.setApproveTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        op.setNodeType("userTask");
        op.setTaskType("approve");
        op.setBusinessKey("bk");
        op.setBusinessType("bt");
        op.setTenantId(9L);
        op.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        return op;
    }

    private static ProcOpinionPO fullPo() {
        ProcOpinionPO po = new ProcOpinionPO();
        po.setId(1L);
        po.setInstId("inst-001");
        po.setTaskId("task-001");
        po.setStepId("s1");
        po.setStepName("部门审批");
        po.setApprover("1001");
        po.setApproverName("张三");
        po.setUserId("mem-only");
        po.setUserName("zhangsan");
        po.setType("host");
        po.setOpinion("同意");
        po.setResult("approve");
        po.setAttachments("[]");
        po.setApproveTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        po.setNodeType("userTask");
        po.setTaskType("approve");
        po.setBusinessKey("bk");
        po.setBusinessType("bt");
        po.setTenantId(9L);
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        return po;
    }

    @Test
    @DisplayName("insert：20 字段全量转 PO 原样转交 MP insert，影响行数不做加工")
    void insert全字段转PO() {
        when(procOpinionMapper.insert(any(ProcOpinionPO.class))).thenReturn(1);

        assertThat(adapter.insert(fullDomain())).isEqualTo(1);

        ArgumentCaptor<ProcOpinionPO> captor = ArgumentCaptor.forClass(ProcOpinionPO.class);
        verify(procOpinionMapper).insert(captor.capture());
        ProcOpinionPO po = captor.getValue();
        ProcOpinionPO expected = fullPo();
        assertThat(po.getId()).isEqualTo(expected.getId());
        assertThat(po.getInstId()).isEqualTo(expected.getInstId());
        assertThat(po.getTaskId()).isEqualTo(expected.getTaskId());
        assertThat(po.getStepId()).isEqualTo(expected.getStepId());
        assertThat(po.getStepName()).isEqualTo(expected.getStepName());
        assertThat(po.getApprover()).isEqualTo(expected.getApprover());
        assertThat(po.getApproverName()).isEqualTo(expected.getApproverName());
        assertThat(po.getUserId()).isEqualTo(expected.getUserId());
        assertThat(po.getUserName()).isEqualTo(expected.getUserName());
        assertThat(po.getType()).isEqualTo(expected.getType());
        assertThat(po.getOpinion()).isEqualTo(expected.getOpinion());
        assertThat(po.getResult()).isEqualTo(expected.getResult());
        assertThat(po.getAttachments()).isEqualTo(expected.getAttachments());
        assertThat(po.getApproveTime()).isEqualTo(expected.getApproveTime());
        assertThat(po.getNodeType()).isEqualTo(expected.getNodeType());
        assertThat(po.getTaskType()).isEqualTo(expected.getTaskType());
        assertThat(po.getBusinessKey()).isEqualTo(expected.getBusinessKey());
        assertThat(po.getBusinessType()).isEqualTo(expected.getBusinessType());
        assertThat(po.getTenantId()).isEqualTo(expected.getTenantId());
        assertThat(po.getCreateTime()).isEqualTo(expected.getCreateTime());
        verifyNoMoreInteractions(procOpinionMapper);
    }

    @Test
    @DisplayName("insert：Mapper 异常原样上抛，不吞不兜底")
    void insert异常不吞() {
        when(procOpinionMapper.insert(any(ProcOpinionPO.class))).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> adapter.insert(fullDomain()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("countByResultAndCreateTimeRange：result 等值 + create_time ge/lt 左闭右开")
    void 月度退回统计Wrapper逐字() {
        LocalDateTime from = LocalDateTime.of(2026, 11, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 12, 1, 0, 0);
        when(procOpinionMapper.selectCount(any())).thenReturn(2L);

        assertThat(adapter.countByResultAndCreateTimeRange("back", from, to)).isEqualTo(2L);

        ArgumentCaptor<LambdaQueryWrapper<ProcOpinionPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(procOpinionMapper).selectCount(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("result =");
        assertThat(sql).contains("create_time >=");
        assertThat(sql).contains("create_time <");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("back", from, to);
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("findLatestByInstIdAndStepId：可选条件 + create_time 倒序 + LIMIT 1；全字段映射不漂移")
    void 最新意见Wrapper与映射() {
        when(procOpinionMapper.selectOne(any())).thenReturn(fullPo());

        ProcOpinion result = adapter.findLatestByInstIdAndStepId("inst-001", "s1");

        assertThat(result.getInstId()).isEqualTo("inst-001");
        assertThat(result.getStepName()).isEqualTo("部门审批");
        assertThat(result.getApprover()).isEqualTo("1001");
        assertThat(result.getApproverName()).isEqualTo("张三");
        assertThat(result.getUserName()).isEqualTo("zhangsan");
        assertThat(result.getType()).isEqualTo("host");
        assertThat(result.getResult()).isEqualTo("approve");
        assertThat(result.getOpinion()).isEqualTo("同意");
        assertThat(result.getApproveTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 10, 0));
        assertThat(result.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0));
        assertThat(result.getTaskId()).isEqualTo("task-001");
        assertThat(result.getAttachments()).isEqualTo("[]");
        assertThat(result.getNodeType()).isEqualTo("userTask");
        assertThat(result.getTaskType()).isEqualTo("approve");
        assertThat(result.getBusinessKey()).isEqualTo("bk");
        assertThat(result.getBusinessType()).isEqualTo("bt");
        assertThat(result.getTenantId()).isEqualTo(9L);
        assertThat(result.getId()).isEqualTo(1L);

        ArgumentCaptor<LambdaQueryWrapper<ProcOpinionPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(procOpinionMapper).selectOne(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("inst_id =");
        assertThat(sql).contains("step_id =");
        assertThat(sql).contains("ORDER BY");
        assertThat(sql).contains("create_time DESC");
        assertThat(sql).contains("LIMIT 1");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("findLatestByInstIdAndStepId：空白入参不追加条件；未命中返回 null")
    void 最新意见可选条件与null() {
        when(procOpinionMapper.selectOne(any())).thenReturn(null);

        assertThat(adapter.findLatestByInstIdAndStepId(null, " ")).isNull();

        ArgumentCaptor<LambdaQueryWrapper<ProcOpinionPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(procOpinionMapper).selectOne(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).doesNotContain("inst_id");
        assertThat(sql).doesNotContain("step_id");
        assertThat(sql).contains("LIMIT 1");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("listByInstIdAndStepIdOrderByCreateTimeAsc：inst_id 恒定、stepId 可选、升序；null→空列表")
    void 升序列表Wrapper逐字() {
        when(procOpinionMapper.selectList(any())).thenReturn(List.of(fullPo()));

        List<ProcOpinion> result = adapter.listByInstIdAndStepIdOrderByCreateTimeAsc("inst-001", null);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getUserId()).isEqualTo("mem-only");

        ArgumentCaptor<LambdaQueryWrapper<ProcOpinionPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(procOpinionMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("inst_id =");
        assertThat(sql).doesNotContain("step_id");
        assertThat(sql).contains("create_time ASC");

        when(procOpinionMapper.selectList(any())).thenReturn(null);
        assertThat(adapter.listByInstIdAndStepIdOrderByCreateTimeAsc("inst-001", "s1")).isEmpty();
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("listByInstIdOrderByCreateTimeDesc / listByInstIdAndStepIdOrderByCreateTimeDesc：倒序口径分立")
    void 倒序列表Wrapper逐字() {
        when(procOpinionMapper.selectList(any())).thenReturn(List.of(fullPo()));

        adapter.listByInstIdOrderByCreateTimeDesc("inst-001");
        adapter.listByInstIdAndStepIdOrderByCreateTimeDesc("inst-001", "s1");

        ArgumentCaptor<LambdaQueryWrapper<ProcOpinionPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(procOpinionMapper, org.mockito.Mockito.times(2)).selectList(captor.capture());
        String sql1 = captor.getAllValues().get(0).getSqlSegment();
        assertThat(sql1).contains("inst_id =");
        assertThat(sql1).doesNotContain("step_id");
        assertThat(sql1).contains("create_time DESC");
        String sql2 = captor.getAllValues().get(1).getSqlSegment();
        assertThat(sql2).contains("inst_id =");
        assertThat(sql2).contains("step_id =");
        assertThat(sql2).contains("create_time DESC");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("listByInstId：仅 inst_id 等值、无排序（与升序/倒序版本刻意分立）")
    void 无排序列表Wrapper逐字() {
        when(procOpinionMapper.selectList(any())).thenReturn(List.of(fullPo()));

        assertThat(adapter.listByInstId("inst-001")).hasSize(1);

        ArgumentCaptor<LambdaQueryWrapper<ProcOpinionPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(procOpinionMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("inst_id =");
        assertThat(sql).doesNotContain("ORDER BY");
    }
}
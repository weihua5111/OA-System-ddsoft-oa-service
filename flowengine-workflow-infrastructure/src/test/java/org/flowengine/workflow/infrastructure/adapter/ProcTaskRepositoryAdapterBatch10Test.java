package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.workflow.domain.model.task.ProcTask;
import org.flowengine.workflow.infrastructure.workflow.mapper.ProcTaskMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcTaskPO;
import org.junit.jupiter.api.BeforeAll;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProcTaskRepositoryAdapter} 第十批新增方法委托契约测试。
 *
 * <p>钉死：findPage 的 Wrapper 与迁移前 queryPage 直拼逐字对应（五可选条件 +
 * del_flag=0 恒定 + create_time 倒序 + Page 整除页码口径）、自定义 SQL 薄委托、
 * updateById 全 27 字段转 PO（整行读改写漏一列即改行为）、
 * PO↔领域字段集差分与全字段值对照（含 updateTime）、null 语义与异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ProcTaskRepositoryAdapter 委托契约（第十批）")
@Tag("dev")
class ProcTaskRepositoryAdapterBatch10Test {

    @Mock
    private ProcTaskMapper procTaskMapper;

    @InjectMocks
    private ProcTaskRepositoryAdapter adapter;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(ProcTaskPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, ProcTaskPO.class);
    }

    private static ProcTaskPO fullPo() {
        ProcTaskPO po = new ProcTaskPO();
        po.setId(1L);
        po.setTaskId("TASK-1");
        po.setTaskName("部门审批");
        po.setTaskDefKey("step1");
        po.setProcessInstanceId("INST-1");
        po.setDefinitionKey("PK");
        po.setProcInstId("INST-1");
        po.setProcDefId("PD-1");
        po.setProcDefKey("PK");
        po.setStatus(1);
        po.setTaskType("normal");
        po.setNodeType("userTask");
        po.setAssignee("1001");
        po.setCandidateUsers("[\"1001\"]");
        po.setCandidateGroups("[\"g1\"]");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setEndTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        po.setDueDate(LocalDateTime.of(2026, 12, 2, 9, 0));
        po.setPriority("5");
        po.setBusinessKey("BK-1");
        po.setBusinessType("BT-1");
        po.setTenantId(9L);
        po.setCreateBy("u1");
        po.setUpdateBy("u2");
        po.setUpdateTime(LocalDateTime.of(2026, 12, 1, 11, 0));
        po.setDelFlag(0);
        po.setRemark("r");
        return po;
    }

    private static ProcTask fullDomain() {
        ProcTask t = new ProcTask();
        t.setId(1L);
        t.setTaskId("TASK-1");
        t.setTaskName("部门审批");
        t.setTaskDefKey("step1");
        t.setProcessInstanceId("INST-1");
        t.setDefinitionKey("PK");
        t.setProcInstId("INST-1");
        t.setProcDefId("PD-1");
        t.setProcDefKey("PK");
        t.setStatus(1);
        t.setTaskType("normal");
        t.setNodeType("userTask");
        t.setAssignee("1001");
        t.setCandidateUsers("[\"1001\"]");
        t.setCandidateGroups("[\"g1\"]");
        t.setCreateTime(LocalDateTime.of(2026, 12, 1, 9, 0));
        t.setEndTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        t.setDueDate(LocalDateTime.of(2026, 12, 2, 9, 0));
        t.setPriority("5");
        t.setBusinessKey("BK-1");
        t.setBusinessType("BT-1");
        t.setTenantId(9L);
        t.setCreateBy("u1");
        t.setUpdateBy("u2");
        t.setUpdateTime(LocalDateTime.of(2026, 12, 1, 11, 0));
        t.setDelFlag(0);
        t.setRemark("r");
        return t;
    }

    private static void assertAllFields(ProcTask d, ProcTaskPO po) {
        assertThat(d.getId()).isEqualTo(po.getId());
        assertThat(d.getTaskId()).isEqualTo(po.getTaskId());
        assertThat(d.getTaskName()).isEqualTo(po.getTaskName());
        assertThat(d.getTaskDefKey()).isEqualTo(po.getTaskDefKey());
        assertThat(d.getProcessInstanceId()).isEqualTo(po.getProcessInstanceId());
        assertThat(d.getDefinitionKey()).isEqualTo(po.getDefinitionKey());
        assertThat(d.getProcInstId()).isEqualTo(po.getProcInstId());
        assertThat(d.getProcDefId()).isEqualTo(po.getProcDefId());
        assertThat(d.getProcDefKey()).isEqualTo(po.getProcDefKey());
        assertThat(d.getStatus()).isEqualTo(po.getStatus());
        assertThat(d.getTaskType()).isEqualTo(po.getTaskType());
        assertThat(d.getNodeType()).isEqualTo(po.getNodeType());
        assertThat(d.getAssignee()).isEqualTo(po.getAssignee());
        assertThat(d.getCandidateUsers()).isEqualTo(po.getCandidateUsers());
        assertThat(d.getCandidateGroups()).isEqualTo(po.getCandidateGroups());
        assertThat(d.getCreateTime()).isEqualTo(po.getCreateTime());
        assertThat(d.getEndTime()).isEqualTo(po.getEndTime());
        assertThat(d.getDueDate()).isEqualTo(po.getDueDate());
        assertThat(d.getPriority()).isEqualTo(po.getPriority());
        assertThat(d.getBusinessKey()).isEqualTo(po.getBusinessKey());
        assertThat(d.getBusinessType()).isEqualTo(po.getBusinessType());
        assertThat(d.getTenantId()).isEqualTo(po.getTenantId());
        assertThat(d.getCreateBy()).isEqualTo(po.getCreateBy());
        assertThat(d.getUpdateBy()).isEqualTo(po.getUpdateBy());
        assertThat(d.getUpdateTime()).isEqualTo(po.getUpdateTime());
        assertThat(d.getDelFlag()).isEqualTo(po.getDelFlag());
        assertThat(d.getRemark()).isEqualTo(po.getRemark());
    }

    private static void assertAllFields(ProcTaskPO po, ProcTask d) {
        assertThat(po.getId()).isEqualTo(d.getId());
        assertThat(po.getTaskId()).isEqualTo(d.getTaskId());
        assertThat(po.getTaskName()).isEqualTo(d.getTaskName());
        assertThat(po.getTaskDefKey()).isEqualTo(d.getTaskDefKey());
        assertThat(po.getProcessInstanceId()).isEqualTo(d.getProcessInstanceId());
        assertThat(po.getDefinitionKey()).isEqualTo(d.getDefinitionKey());
        assertThat(po.getProcInstId()).isEqualTo(d.getProcInstId());
        assertThat(po.getProcDefId()).isEqualTo(d.getProcDefId());
        assertThat(po.getProcDefKey()).isEqualTo(d.getProcDefKey());
        assertThat(po.getStatus()).isEqualTo(d.getStatus());
        assertThat(po.getTaskType()).isEqualTo(d.getTaskType());
        assertThat(po.getNodeType()).isEqualTo(d.getNodeType());
        assertThat(po.getAssignee()).isEqualTo(d.getAssignee());
        assertThat(po.getCandidateUsers()).isEqualTo(d.getCandidateUsers());
        assertThat(po.getCandidateGroups()).isEqualTo(d.getCandidateGroups());
        assertThat(po.getCreateTime()).isEqualTo(d.getCreateTime());
        assertThat(po.getEndTime()).isEqualTo(d.getEndTime());
        assertThat(po.getDueDate()).isEqualTo(d.getDueDate());
        assertThat(po.getPriority()).isEqualTo(d.getPriority());
        assertThat(po.getBusinessKey()).isEqualTo(d.getBusinessKey());
        assertThat(po.getBusinessType()).isEqualTo(d.getBusinessType());
        assertThat(po.getTenantId()).isEqualTo(d.getTenantId());
        assertThat(po.getCreateBy()).isEqualTo(d.getCreateBy());
        assertThat(po.getUpdateBy()).isEqualTo(d.getUpdateBy());
        assertThat(po.getUpdateTime()).isEqualTo(d.getUpdateTime());
        assertThat(po.getDelFlag()).isEqualTo(d.getDelFlag());
        assertThat(po.getRemark()).isEqualTo(d.getRemark());
    }

    @Test
    @DisplayName("字段集差分：领域模型与 PO 非静态字段名集完全一致（27/27，含 updateTime）")
    void 字段集差分为零() {
        Set<String> poFields = Arrays.stream(ProcTaskPO.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName).collect(Collectors.toSet());
        Set<String> domainFields = Arrays.stream(ProcTask.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName).collect(Collectors.toSet());
        assertThat(domainFields).isEqualTo(poFields);
        assertThat(poFields).hasSize(27);
    }

    @Test
    @DisplayName("findPage：五条件全追加 + del_flag=0 + create_time 倒序，Page 整除页码口径")
    @SuppressWarnings("unchecked")
    void findPage全条件与分页() {
        Page<ProcTaskPO> page = new Page<>(2, 10);
        page.setRecords(List.of(fullPo()));
        when(procTaskMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        List<ProcTask> result = adapter.findPage("1001", 1, "PK", "INST-1", "BK-1", 2, 10);

        assertThat(result).hasSize(1);
        assertAllFields(result.get(0), fullPo());
        ArgumentCaptor<Page<ProcTaskPO>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper<ProcTaskPO>> wrapperCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(procTaskMapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(2);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(10);
        String sql = wrapperCaptor.getValue().getSqlSegment();
        assertThat(sql).contains("assignee =").contains("status =").contains("proc_def_key =")
                .contains("proc_inst_id =").contains("business_key =").contains("del_flag =")
                .contains("ORDER BY").contains("create_time DESC");
        assertThat(wrapperCaptor.getValue().getParamNameValuePairs().values())
                .contains("1001", 1, "PK", "INST-1", "BK-1", 0);
        verifyNoMoreInteractions(procTaskMapper);
    }

    @Test
    @DisplayName("findPage：空白/null 可选条件不追加，仅 del_flag=0 与排序；缺省页 1/20")
    @SuppressWarnings("unchecked")
    void findPage可选条件() {
        Page<ProcTaskPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(procTaskMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        adapter.findPage("  ", null, null, " ", "", 1, 20);

        ArgumentCaptor<LambdaQueryWrapper<ProcTaskPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(procTaskMapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).doesNotContain("assignee =").doesNotContain("status =")
                .doesNotContain("proc_def_key =").doesNotContain("proc_inst_id =")
                .doesNotContain("business_key =");
        assertThat(sql).contains("del_flag =").contains("create_time DESC");
    }

    @Test
    @DisplayName("findTodoByAssignee：自定义 SQL 原样转交，全字段映射不漂移")
    void findTodoByAssignee委托() {
        when(procTaskMapper.selectTodoByAssignee("1001")).thenReturn(List.of(fullPo()));

        List<ProcTask> result = adapter.findTodoByAssignee("1001");

        assertThat(result).hasSize(1);
        assertAllFields(result.get(0), fullPo());
        verifyNoMoreInteractions(procTaskMapper);
    }

    @Test
    @DisplayName("findByTaskId：自定义 SQL 原样转交；未命中返回 null；投影缺失列保持 null")
    void findByTaskId委托与null() {
        when(procTaskMapper.selectByTaskId("TASK-1")).thenReturn(fullPo());
        assertAllFields(adapter.findByTaskId("TASK-1"), fullPo());

        when(procTaskMapper.selectByTaskId("TASK-NONE")).thenReturn(null);
        assertThat(adapter.findByTaskId("TASK-NONE")).isNull();

        // selectByTaskId 投影不含 process_instance_id/definition_key，读侧恒 null 口径保持
        ProcTaskPO projected = fullPo();
        projected.setProcessInstanceId(null);
        projected.setDefinitionKey(null);
        when(procTaskMapper.selectByTaskId("TASK-2")).thenReturn(projected);
        ProcTask t = adapter.findByTaskId("TASK-2");
        assertThat(t.getProcessInstanceId()).isNull();
        assertThat(t.getDefinitionKey()).isNull();
    }

    @Test
    @DisplayName("updateById：27 字段全量转 PO 原样转交，影响行数不做加工")
    void updateById全字段转PO() {
        when(procTaskMapper.updateById(any(ProcTaskPO.class))).thenReturn(1);

        assertThat(adapter.updateById(fullDomain())).isEqualTo(1);

        ArgumentCaptor<ProcTaskPO> captor = ArgumentCaptor.forClass(ProcTaskPO.class);
        verify(procTaskMapper).updateById(captor.capture());
        assertAllFields(captor.getValue(), fullDomain());
        verifyNoMoreInteractions(procTaskMapper);
    }

    @Test
    @DisplayName("updateById：Mapper 异常原样上抛，不吞不兜底")
    void updateById异常不吞() {
        when(procTaskMapper.updateById(any(ProcTaskPO.class))).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> adapter.updateById(fullDomain()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }
}
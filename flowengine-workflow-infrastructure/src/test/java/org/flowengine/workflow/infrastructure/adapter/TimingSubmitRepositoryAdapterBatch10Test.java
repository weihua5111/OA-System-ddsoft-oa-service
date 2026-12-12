package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.workflow.domain.model.instance.TimingSubmit;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.TimingSubmitPO;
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
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link TimingSubmitRepositoryAdapter} 第十批委托契约测试。
 *
 * <p>钉死薄委托（12 个方法不调错 Mapper 方法、参数位逐字）、Wrapper 下沉口径
 * （executing/pending/统计/批量取消四套条件与迁移前应用层直拼逐字对应）、
 * PO↔领域全 18 字段逐字等价（字段集差分 + 全字段值对照，含 updateTime）、
 * insert 主键回写、null 语义与异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TimingSubmitRepositoryAdapter 委托契约（第十批）")
@Tag("dev")
class TimingSubmitRepositoryAdapterBatch10Test {

    @Mock
    private TimingSubmitMapper timingSubmitMapper;

    @InjectMocks
    private TimingSubmitRepositoryAdapter adapter;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(TimingSubmitPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, TimingSubmitPO.class);
    }

    private static TimingSubmitPO fullPo() {
        TimingSubmitPO po = new TimingSubmitPO();
        po.setId("ts-1");
        po.setInstId("INST-1");
        po.setTaskId("TASK-1");
        po.setStepId("STEP-1");
        po.setProcId("PROC-1");
        po.setUserId("1001");
        po.setLoginName("zhangsan");
        po.setOpinion("同意");
        po.setResult("reject");
        po.setSubmitTime(LocalDateTime.of(2026, 12, 13, 9, 0));
        po.setStatus("pending");
        po.setExecuteTime(LocalDateTime.of(2026, 12, 13, 9, 1));
        po.setFailReason("r");
        po.setRetryCount(2);
        po.setCreateTime(LocalDateTime.of(2026, 12, 12, 9, 0));
        po.setUpdateTime(LocalDateTime.of(2026, 12, 12, 10, 0));
        po.setTenantId("T-1");
        po.setDelFlag(0);
        return po;
    }

    private static TimingSubmit fullDomain() {
        return TimingSubmit.builder()
                .id("ts-1").instId("INST-1").taskId("TASK-1").stepId("STEP-1").procId("PROC-1")
                .userId("1001").loginName("zhangsan").opinion("同意").result("reject")
                .submitTime(LocalDateTime.of(2026, 12, 13, 9, 0)).status("pending")
                .executeTime(LocalDateTime.of(2026, 12, 13, 9, 1)).failReason("r").retryCount(2)
                .createTime(LocalDateTime.of(2026, 12, 12, 9, 0))
                .updateTime(LocalDateTime.of(2026, 12, 12, 10, 0))
                .tenantId("T-1").delFlag(0)
                .build();
    }

    private static void assertAllFields(TimingSubmit d, TimingSubmitPO po) {
        assertThat(d.getId()).isEqualTo(po.getId());
        assertThat(d.getInstId()).isEqualTo(po.getInstId());
        assertThat(d.getTaskId()).isEqualTo(po.getTaskId());
        assertThat(d.getStepId()).isEqualTo(po.getStepId());
        assertThat(d.getProcId()).isEqualTo(po.getProcId());
        assertThat(d.getUserId()).isEqualTo(po.getUserId());
        assertThat(d.getLoginName()).isEqualTo(po.getLoginName());
        assertThat(d.getOpinion()).isEqualTo(po.getOpinion());
        assertThat(d.getResult()).isEqualTo(po.getResult());
        assertThat(d.getSubmitTime()).isEqualTo(po.getSubmitTime());
        assertThat(d.getStatus()).isEqualTo(po.getStatus());
        assertThat(d.getExecuteTime()).isEqualTo(po.getExecuteTime());
        assertThat(d.getFailReason()).isEqualTo(po.getFailReason());
        assertThat(d.getRetryCount()).isEqualTo(po.getRetryCount());
        assertThat(d.getCreateTime()).isEqualTo(po.getCreateTime());
        assertThat(d.getUpdateTime()).isEqualTo(po.getUpdateTime());
        assertThat(d.getTenantId()).isEqualTo(po.getTenantId());
        assertThat(d.getDelFlag()).isEqualTo(po.getDelFlag());
    }

    private static void assertAllFields(TimingSubmitPO po, TimingSubmit d) {
        assertThat(po.getId()).isEqualTo(d.getId());
        assertThat(po.getInstId()).isEqualTo(d.getInstId());
        assertThat(po.getTaskId()).isEqualTo(d.getTaskId());
        assertThat(po.getStepId()).isEqualTo(d.getStepId());
        assertThat(po.getProcId()).isEqualTo(d.getProcId());
        assertThat(po.getUserId()).isEqualTo(d.getUserId());
        assertThat(po.getLoginName()).isEqualTo(d.getLoginName());
        assertThat(po.getOpinion()).isEqualTo(d.getOpinion());
        assertThat(po.getResult()).isEqualTo(d.getResult());
        assertThat(po.getSubmitTime()).isEqualTo(d.getSubmitTime());
        assertThat(po.getStatus()).isEqualTo(d.getStatus());
        assertThat(po.getExecuteTime()).isEqualTo(d.getExecuteTime());
        assertThat(po.getFailReason()).isEqualTo(d.getFailReason());
        assertThat(po.getRetryCount()).isEqualTo(d.getRetryCount());
        assertThat(po.getCreateTime()).isEqualTo(d.getCreateTime());
        assertThat(po.getUpdateTime()).isEqualTo(d.getUpdateTime());
        assertThat(po.getTenantId()).isEqualTo(d.getTenantId());
        assertThat(po.getDelFlag()).isEqualTo(d.getDelFlag());
    }

    @Test
    @DisplayName("字段集差分：领域模型与 PO 非静态字段名集完全一致（18/18，含 updateTime）")
    void 字段集差分为零() {
        Set<String> poFields = Arrays.stream(TimingSubmitPO.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName).collect(Collectors.toSet());
        Set<String> domainFields = Arrays.stream(TimingSubmit.class.getDeclaredFields())
                .filter(f -> !Modifier.isStatic(f.getModifiers()))
                .map(Field::getName).collect(Collectors.toSet());
        assertThat(domainFields).isEqualTo(poFields);
        assertThat(poFields).hasSize(18);
    }

    @Test
    @DisplayName("findExecuting：Wrapper status=executing + del_flag=0，全字段映射不漂移")
    @SuppressWarnings("unchecked")
    void findExecuting条件与映射() {
        when(timingSubmitMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(fullPo()));

        List<TimingSubmit> result = adapter.findExecuting();

        assertThat(result).hasSize(1);
        assertAllFields(result.get(0), fullPo());
        ArgumentCaptor<LambdaQueryWrapper<TimingSubmitPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(timingSubmitMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("status =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("executing", 0);
        verifyNoMoreInteractions(timingSubmitMapper);
    }

    @Test
    @DisplayName("findExecuting：Mapper 返回 null 时返回空列表")
    @SuppressWarnings("unchecked")
    void findExecuting空语义() {
        when(timingSubmitMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(null);

        assertThat(adapter.findExecuting()).isEmpty();
    }

    @Test
    @DisplayName("updateById：18 字段全量转 PO 原样转交，影响行数不做加工")
    void updateById全字段转PO() {
        when(timingSubmitMapper.updateById(any(TimingSubmitPO.class))).thenReturn(1);

        assertThat(adapter.updateById(fullDomain())).isEqualTo(1);

        ArgumentCaptor<TimingSubmitPO> captor = ArgumentCaptor.forClass(TimingSubmitPO.class);
        verify(timingSubmitMapper).updateById(captor.capture());
        assertAllFields(captor.getValue(), fullDomain());
        verifyNoMoreInteractions(timingSubmitMapper);
    }

    @Test
    @DisplayName("updateById：Mapper 异常原样上抛，不吞不兜底")
    void updateById异常不吞() {
        when(timingSubmitMapper.updateById(any(TimingSubmitPO.class))).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> adapter.updateById(fullDomain()))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    @DisplayName("countPendingByTaskIdAndLoginName：两参原样转交，返回值不做加工")
    void countPending委托() {
        when(timingSubmitMapper.countPendingByTaskIdAndLoginName("TASK-1", "zhangsan")).thenReturn(3);

        assertThat(adapter.countPendingByTaskIdAndLoginName("TASK-1", "zhangsan")).isEqualTo(3);
        verifyNoMoreInteractions(timingSubmitMapper);
    }

    @Test
    @DisplayName("insert：全字段转 PO 原样转交 MP insert，主键回写入参领域对象")
    void insert主键回写() {
        when(timingSubmitMapper.insert(any(TimingSubmitPO.class))).thenAnswer(inv -> {
            TimingSubmitPO po = inv.getArgument(0);
            po.setId("generated-uuid");
            return 1;
        });
        TimingSubmit row = fullDomain();
        row.setId(null);

        assertThat(adapter.insert(row)).isEqualTo(1);

        ArgumentCaptor<TimingSubmitPO> captor = ArgumentCaptor.forClass(TimingSubmitPO.class);
        verify(timingSubmitMapper).insert(captor.capture());
        TimingSubmit expected = fullDomain();
        // 模拟 MP ASSIGN_UUID 回写发生在同一个 PO 实例上，captor 捕获的是回写后的终态
        expected.setId("generated-uuid");
        assertAllFields(captor.getValue(), expected);
        assertThat(row.getId()).isEqualTo("generated-uuid");
        verifyNoMoreInteractions(timingSubmitMapper);
    }

    @Test
    @DisplayName("findById：全字段映射不漂移；未命中返回 null")
    void findById映射与null() {
        when(timingSubmitMapper.selectById("ts-1")).thenReturn(fullPo());
        assertAllFields(adapter.findById("ts-1"), fullPo());

        when(timingSubmitMapper.selectById("ts-none")).thenReturn(null);
        assertThat(adapter.findById("ts-none")).isNull();
    }

    @Test
    @DisplayName("casPendingToExecuting：两参原样转交 CAS SQL，命中行数不做加工")
    void cas抢占委托() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 9, 0);
        when(timingSubmitMapper.casPendingToExecuting("ts-1", now)).thenReturn(1);

        assertThat(adapter.casPendingToExecuting("ts-1", now)).isEqualTo(1);
        verifyNoMoreInteractions(timingSubmitMapper);
    }

    @Test
    @DisplayName("findByUserId：userId/status/limit/offset 参数位逐字转交")
    void findByUserId参数位() {
        when(timingSubmitMapper.selectByUserId("1001", "pending", 10, 20)).thenReturn(List.of(fullPo()));

        List<TimingSubmit> result = adapter.findByUserId("1001", "pending", 10, 20);

        assertThat(result).hasSize(1);
        assertAllFields(result.get(0), fullPo());
        verify(timingSubmitMapper).selectByUserId("1001", "pending", 10, 20);
        verifyNoMoreInteractions(timingSubmitMapper);
    }

    @Test
    @DisplayName("findByTaskIdAndLoginName：两参原样转交自定义 SQL")
    void findByTaskIdAndLoginName委托() {
        when(timingSubmitMapper.selectByTaskIdAndLoginName("TASK-1", "zhangsan")).thenReturn(List.of(fullPo()));

        assertThat(adapter.findByTaskIdAndLoginName("TASK-1", "zhangsan")).hasSize(1);
        verifyNoMoreInteractions(timingSubmitMapper);
    }

    @Test
    @DisplayName("countByStatus：Wrapper status=? + del_flag=0，selectCount 语义")
    @SuppressWarnings("unchecked")
    void countByStatus条件() {
        when(timingSubmitMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(7L);

        assertThat(adapter.countByStatus("failed")).isEqualTo(7L);

        ArgumentCaptor<LambdaQueryWrapper<TimingSubmitPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(timingSubmitMapper).selectCount(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("status =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("failed", 0);
        verifyNoMoreInteractions(timingSubmitMapper);
    }

    @Test
    @DisplayName("findPendingByUserIdAndTaskId：Wrapper 四条件均无条件追加")
    @SuppressWarnings("unchecked")
    void findPendingByUserIdAndTaskId四条件() {
        when(timingSubmitMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(fullPo()));

        assertThat(adapter.findPendingByUserIdAndTaskId("1001", "TASK-1")).hasSize(1);

        ArgumentCaptor<LambdaQueryWrapper<TimingSubmitPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(timingSubmitMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("user_id =").contains("task_id =").contains("status =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("1001", "TASK-1", "pending", 0);
        verifyNoMoreInteractions(timingSubmitMapper);
    }

    @Test
    @DisplayName("findPendingSubmits：now/limit 原样转交；Mapper 返回 null 时原样返回 null")
    void findPendingSubmits委托与null透传() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 9, 0);
        when(timingSubmitMapper.selectPendingSubmits(now, 100)).thenReturn(List.of(fullPo()));
        assertThat(adapter.findPendingSubmits(now, 100)).hasSize(1);

        when(timingSubmitMapper.selectPendingSubmits(now, 100)).thenReturn(null);
        assertThat(adapter.findPendingSubmits(now, 100)).isNull();
    }

    @Test
    @DisplayName("casExecutingToFailed：三参原样转交 CAS SQL，命中行数不做加工")
    void cas失败标记委托() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 13, 9, 0);
        when(timingSubmitMapper.casExecutingToFailed("ts-1", now, "boom")).thenReturn(0);

        assertThat(adapter.casExecutingToFailed("ts-1", now, "boom")).isZero();
        verifyNoMoreInteractions(timingSubmitMapper);
    }
}
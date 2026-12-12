package org.flowengine.workflow.infrastructure.adapter;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.instance.InstInfoQueryCriteria;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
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
 * {@link InstInfoRepositoryAdapter} 第六批新增方法的委托契约测试
 * （ProcessInfoApplicationService 注入端口化）。
 *
 * <p>钉死：updateUrgency/updateWorkName 薄委托（影响行数原样返回、异常不吞）、
 * findRelatedInstList 的 Wrapper 与迁移前逐字对应（四条件无条件追加 + startime 倒序 + LIMIT 20，
 * selectList 非 selectPage）、criteria 新增 statusNe/procIds/startimeGe/startimeLt 的
 * 条件下发口径（ne / IN / ge / lt，左闭右开）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("InstInfoRepositoryAdapter 委托契约（第六批）")
@Tag("dev")
class InstInfoRepositoryAdapterBatch6Test {

    @Mock
    private InstInfoMapper instInfoMapper;

    @InjectMocks
    private InstInfoRepositoryAdapter adapter;

    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(InstInfoPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, InstInfoPO.class);
    }

    @Test
    @DisplayName("updateUrgency / updateWorkName：两参原样转交，影响行数不做加工，异常不吞")
    void 紧急程度与工作名称薄委托() {
        when(instInfoMapper.updateUrgency("inst-001", "urgent")).thenReturn(1);
        assertThat(adapter.updateUrgency("inst-001", "urgent")).isEqualTo(1);
        verify(instInfoMapper).updateUrgency("inst-001", "urgent");

        when(instInfoMapper.updateWorkName("inst-001", "w")).thenReturn(0);
        assertThat(adapter.updateWorkName("inst-001", "w")).isZero();
        verify(instInfoMapper).updateWorkName("inst-001", "w");
        verifyNoMoreInteractions(instInfoMapper);

        when(instInfoMapper.updateUrgency("inst-002", "general")).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> adapter.updateUrgency("inst-002", "general"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("findRelatedInstList：四条件无条件追加 + startime 倒序 + LIMIT 20，selectList 语义")
    void 相关流程Wrapper逐字() {
        InstInfoPO po = new InstInfoPO();
        po.setInstId("inst-002");
        po.setName("相关流程");
        when(instInfoMapper.selectList(any())).thenReturn(List.of(po));

        List<InstInfo> result = adapter.findRelatedInstList("1001", "pid-001", "inst-001");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getInstId()).isEqualTo("inst-002");
        assertThat(result.get(0).getName()).isEqualTo("相关流程");

        ArgumentCaptor<LambdaQueryWrapper<InstInfoPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).selectList(captor.capture());
        LambdaQueryWrapper<InstInfoPO> wrapper = captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertThat(sql).contains("starter");
        assertThat(sql).contains("proc_id");
        assertThat(sql).contains("delete_status");
        assertThat(sql).contains("inst_id <>");
        assertThat(sql).contains("ORDER BY");
        assertThat(sql).contains("start_time DESC");
        assertThat(sql).contains("LIMIT 20");
        assertThat(wrapper.getParamNameValuePairs().values())
                .contains("1001", "pid-001", 0, "inst-001");
        verifyNoMoreInteractions(instInfoMapper);
    }

    @Test
    @DisplayName("findRelatedInstList：Mapper 返回 null 时返回空列表，异常不吞")
    void 相关流程空与异常() {
        when(instInfoMapper.selectList(any())).thenReturn(null);
        assertThat(adapter.findRelatedInstList("1001", "pid-001", "inst-001")).isEmpty();

        when(instInfoMapper.selectList(any())).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> adapter.findRelatedInstList("1001", "pid-001", "inst-001"))
                .isInstanceOf(RuntimeException.class)
                .hasMessage("db down");
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("criteria 扩展：statusNe 下发 ne、procIds 下发 IN、startimeGe/Lt 下发 ge/lt（左闭右开）")
    void 条件扩展下发口径() {
        when(instInfoMapper.selectCount(any())).thenReturn(2L);
        InstInfoQueryCriteria criteria = new InstInfoQueryCriteria();
        criteria.setDeleteStatus(0);
        criteria.setStatusNe(1);
        criteria.setProcIds(List.of("pid-001", "pid-002"));
        LocalDateTime from = LocalDateTime.of(2026, 11, 1, 0, 0);
        LocalDateTime to = LocalDateTime.of(2026, 12, 1, 0, 0);
        criteria.setStartimeGe(from);
        criteria.setStartimeLt(to);

        assertThat(adapter.countByCriteria(criteria)).isEqualTo(2L);

        ArgumentCaptor<LambdaQueryWrapper<InstInfoPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).selectCount(captor.capture());
        LambdaQueryWrapper<InstInfoPO> wrapper = captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertThat(sql).contains("status <>");
        assertThat(sql).contains("proc_id IN");
        assertThat(sql).contains("start_time >=");
        assertThat(sql).contains("start_time <");
        assertThat(sql).doesNotContain("ORDER BY");
        assertThat(wrapper.getParamNameValuePairs().values())
                .contains(0, 1, "pid-001", "pid-002", from, to);
    }

    @Test
    @SuppressWarnings("unchecked")
    @DisplayName("criteria 扩展：新字段全 null 时不追加任何新条件（既有调用方零影响）")
    void 条件扩展缺省不追加() {
        when(instInfoMapper.selectCount(any())).thenReturn(5L);
        InstInfoQueryCriteria criteria = new InstInfoQueryCriteria();
        criteria.setStarter("1001");
        criteria.setDeleteStatus(0);

        assertThat(adapter.countByCriteria(criteria)).isEqualTo(5L);

        ArgumentCaptor<LambdaQueryWrapper<InstInfoPO>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).selectCount(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).doesNotContain("<>");
        assertThat(sql).doesNotContain("IN");
        assertThat(sql).doesNotContain("start_time");
    }

    @Test
    @DisplayName("读改写等价：findByInstId→改字段→updateById 全链路，服务触及字段与快照字段零漂移")
    void 读改写路径字段集差分核验() {
        // 模拟 SubmitPostProcess/StartStep 的读改写：selectByInstId 取全列 PO → 领域模型 →
        // 服务改 currentStep/taskid/status/modelid/procVersion/快照/updateTime → updateById。
        // 钉死：服务触及的每个字段都进 UPDATE；toDomain 映射的其余字段原值回写；
        // 与旧 PO 直连的 SET 列集差分仅为 5 个「原值回写」列（work_name_expression/
        // step_form_info/excel_total_address/excel_month_address/tenant_id，写回值=读到的值，
        // 行终态逐字相同）。update_time 现已被 toDomain 映射（漏映射已修复），本测试服务写前
        // 显式 setUpdateTime(12:00) 覆盖读到的值，故写回值=12:00（与修复前一致，显式设置兜住）。
        InstInfoPO loaded = new InstInfoPO();
        loaded.setId(1L);
        loaded.setInstId("inst-001");
        loaded.setName("请假申请");
        loaded.setProcessName("请假流程");
        loaded.setSn("SN-001");
        loaded.setStartime(LocalDateTime.of(2026, 12, 1, 9, 0));
        loaded.setStarter("1001");
        loaded.setStatus(1);
        loaded.setDeleteStatus(0);
        loaded.setDelFlag(0);
        loaded.setUrgency("general");
        loaded.setUrgencyName("一般");
        loaded.setNum("N1");
        loaded.setHoldUpStatus(0);
        loaded.setTimeOutStatus(0);
        loaded.setProcId("mk:3:dep");
        loaded.setProcKey("mk");
        loaded.setModelid("m-old");
        loaded.setCurrentStepId("s0");
        loaded.setCurrentStepName("旧步骤");
        loaded.setTaskid("t0");
        loaded.setBusinessKey("bk");
        loaded.setBusinessType("bt");
        loaded.setFormId("f1");
        loaded.setFrmVer("1");
        loaded.setCreateTime(LocalDateTime.of(2026, 12, 1, 8, 0));
        loaded.setUpdateTime(LocalDateTime.of(2026, 12, 1, 8, 30));
        loaded.setProcVersion(2);
        loaded.setProcDefinitionDbId(70L);
        loaded.setSnapshotStepSettings("old-step");
        loaded.setSnapshotFormConfig("old-form");
        loaded.setSnapshotButtonConfig("old-btn");
        loaded.setSnapshotParticipantRules("old-part");
        loaded.setSnapshotTimingRules("old-timing");
        loaded.setSnapshotGuideConfig("old-guide");
        loaded.setBpmnXmlSnapshot("old-xml");
        loaded.setSnapshotHash("old-hash");
        loaded.setWorkNameExpression("wne");
        loaded.setStepFormInfo("sfi");
        loaded.setExcelTotalAddress("eta");
        loaded.setExcelMonthAddress("ema");
        loaded.setTenantId(9L);
        when(instInfoMapper.selectByInstId("inst-001")).thenReturn(loaded);
        when(instInfoMapper.updateById(any(InstInfoPO.class))).thenReturn(1);

        InstInfo info = adapter.findByInstId("inst-001").orElseThrow();
        // 服务侧改动（SubmitPost 回填 + StartStep 快照冻结的并集）
        info.setCurrentStepId("s1");
        info.setCurrentStepName("新步骤");
        info.setTaskid("t1");
        info.setStatus(2);
        info.setStepid("s1");
        info.setModelid("m-new");
        info.setProcVersion(3);
        info.setProcDefinitionDbId(77L);
        info.setSnapshotStepSettings("new-step");
        info.setSnapshotFormConfig("new-form");
        info.setSnapshotButtonConfig("new-btn");
        info.setSnapshotParticipantRules("new-part");
        info.setSnapshotTimingRules("new-timing");
        info.setSnapshotGuideConfig("new-guide");
        info.setBpmnXmlSnapshot("new-xml");
        info.setSnapshotHash("new-hash");
        info.setUpdateTime(LocalDateTime.of(2026, 12, 1, 12, 0));
        assertThat(adapter.updateById(info)).isEqualTo(1);

        ArgumentCaptor<InstInfoPO> captor = ArgumentCaptor.forClass(InstInfoPO.class);
        verify(instInfoMapper).updateById(captor.capture());
        InstInfoPO written = captor.getValue();
        // 服务触及字段全部进 UPDATE
        assertThat(written.getCurrentStepId()).isEqualTo("s1");
        assertThat(written.getCurrentStepName()).isEqualTo("新步骤");
        assertThat(written.getTaskid()).isEqualTo("t1");
        assertThat(written.getStatus()).isEqualTo(2);
        assertThat(written.getModelid()).isEqualTo("m-new");
        assertThat(written.getProcVersion()).isEqualTo(3);
        assertThat(written.getProcDefinitionDbId()).isEqualTo(77L);
        assertThat(written.getSnapshotStepSettings()).isEqualTo("new-step");
        assertThat(written.getSnapshotFormConfig()).isEqualTo("new-form");
        assertThat(written.getSnapshotButtonConfig()).isEqualTo("new-btn");
        assertThat(written.getSnapshotParticipantRules()).isEqualTo("new-part");
        assertThat(written.getSnapshotTimingRules()).isEqualTo("new-timing");
        assertThat(written.getSnapshotGuideConfig()).isEqualTo("new-guide");
        assertThat(written.getBpmnXmlSnapshot()).isEqualTo("new-xml");
        assertThat(written.getSnapshotHash()).isEqualTo("new-hash");
        assertThat(written.getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 12, 0));
        // toDomain 映射的其余字段原值回写（WHERE 主键与业务列不漂移）
        assertThat(written.getId()).isEqualTo(1L);
        assertThat(written.getInstId()).isEqualTo("inst-001");
        assertThat(written.getName()).isEqualTo("请假申请");
        assertThat(written.getProcessName()).isEqualTo("请假流程");
        assertThat(written.getSn()).isEqualTo("SN-001");
        assertThat(written.getStartime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 9, 0));
        assertThat(written.getStarter()).isEqualTo("1001");
        assertThat(written.getDeleteStatus()).isZero();
        assertThat(written.getDelFlag()).isZero();
        assertThat(written.getUrgency()).isEqualTo("general");
        assertThat(written.getUrgencyName()).isEqualTo("一般");
        assertThat(written.getNum()).isEqualTo("N1");
        assertThat(written.getHoldUpStatus()).isZero();
        assertThat(written.getTimeOutStatus()).isZero();
        assertThat(written.getProcId()).isEqualTo("mk:3:dep");
        assertThat(written.getProcKey()).isEqualTo("mk");
        assertThat(written.getBusinessKey()).isEqualTo("bk");
        assertThat(written.getBusinessType()).isEqualTo("bt");
        assertThat(written.getFormId()).isEqualTo("f1");
        assertThat(written.getFrmVer()).isEqualTo("1");
        assertThat(written.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 12, 1, 8, 0));
        // SET 列集差分：仅 5 个原值回写列不再下发（写回值=读到的值，行终态不变）；
        // stepid 为 PO exist=false 内存字段，本就不落列
        assertThat(written.getWorkNameExpression()).isNull();
        assertThat(written.getStepFormInfo()).isNull();
        assertThat(written.getExcelTotalAddress()).isNull();
        assertThat(written.getExcelMonthAddress()).isNull();
        assertThat(written.getTenantId()).isNull();
        assertThat(written.getStepid()).isNull();
    }
}
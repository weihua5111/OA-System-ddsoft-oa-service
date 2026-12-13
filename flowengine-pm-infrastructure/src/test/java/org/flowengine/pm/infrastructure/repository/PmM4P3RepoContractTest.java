package org.flowengine.pm.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.pm.mapper.PmChangeMapper;
import org.flowengine.infrastructure.pm.mapper.PmCostRecordMapper;
import org.flowengine.infrastructure.pm.mapper.PmIssueMapper;
import org.flowengine.infrastructure.pm.mapper.PmMilestoneMapper;
import org.flowengine.infrastructure.pm.mapper.PmRiskMapper;
import org.flowengine.infrastructure.pm.mapper.PmWorklogMapper;
import org.flowengine.infrastructure.pm.persistence.PmChangePO;
import org.flowengine.infrastructure.pm.persistence.PmCostRecordPO;
import org.flowengine.infrastructure.pm.persistence.PmIssuePO;
import org.flowengine.infrastructure.pm.persistence.PmMilestonePO;
import org.flowengine.infrastructure.pm.persistence.PmRiskPO;
import org.flowengine.infrastructure.pm.persistence.PmWorklogPO;
import org.flowengine.pm.domain.model.entity.PmChange;
import org.flowengine.pm.domain.model.entity.PmCostRecord;
import org.flowengine.pm.domain.model.entity.PmWorklog;
import org.flowengine.pm.domain.repository.impl.PmChangeRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmCostRecordRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmIssueRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmMilestoneRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmRiskRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmWorklogRepositoryImpl;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M4 pm P3 批适配器契约（Change/CostRecord/Issue/Milestone/Risk/Worklog）：
 * 命名端口方法的 Wrapper SQL 段与原应用层拼装逐字对齐（LIMIT/排序/仅取列/条件可选性），
 * 分页经 PageResult 回传口径不变，雪花 ID 回写域实体。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PM P3 变更费用缺陷里程碑风险工时适配器契约")
@Tag("dev")
@Tag("local")
class PmM4P3RepoContractTest {

    @Mock
    private PmChangeMapper changeMapper;
    @Mock
    private PmCostRecordMapper costRecordMapper;
    @Mock
    private PmIssueMapper issueMapper;
    @Mock
    private PmMilestoneMapper milestoneMapper;
    @Mock
    private PmRiskMapper riskMapper;
    @Mock
    private PmWorklogMapper worklogMapper;

    @InjectMocks
    private PmChangeRepositoryImpl changeRepository;
    @InjectMocks
    private PmCostRecordRepositoryImpl costRecordRepository;
    @InjectMocks
    private PmIssueRepositoryImpl issueRepository;
    @InjectMocks
    private PmMilestoneRepositoryImpl milestoneRepository;
    @InjectMocks
    private PmRiskRepositoryImpl riskRepository;
    @InjectMocks
    private PmWorklogRepositoryImpl worklogRepository;

    @BeforeAll
    static void initTableInfo() {
        PmRepoTestSupport.initTableInfo(PmChangePO.class, PmCostRecordPO.class, PmIssuePO.class,
                PmMilestonePO.class, PmRiskPO.class, PmWorklogPO.class);
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<LambdaQueryWrapper> queryCaptor() {
        return ArgumentCaptor.forClass(LambdaQueryWrapper.class);
    }

    private static Page emptyPage() {
        Page<Object> page = new Page<>(1, 10);
        page.setRecords(List.of());
        page.setTotal(0L);
        return page;
    }

    // ---------- pm_change ----------

    @Test
    @DisplayName("change selectPageByProject：18 列裁剪排除 description/reason + status 可选 + create_time DESC + del_flag，PageResult 透传 total")
    @SuppressWarnings("unchecked")
    void change_列表分页() {
        Page<PmChangePO> page = new Page<>(1, 10);
        PmChangePO po = new PmChangePO();
        po.setId(7L);
        page.setRecords(List.of(po));
        page.setTotal(42L);
        when(changeMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        PageResult<PmChange> pr = changeRepository.selectPageByProject(1, 10, 100L, "");
        assertThat(pr.getTotal()).isEqualTo(42L);
        assertThat(pr.getRows()).hasSize(1);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(changeMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSelect()).isEqualTo("id,project_id,change_code,title,source,"
                + "impact_scope,impact_days,impact_cost,impact_resource,impact_risk,status,"
                + "decided_id,decided_name,decided_at,implement_task_id,baseline_id,version,create_time");
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("project_id =").doesNotContain("status =")
                .contains("ORDER BY create_time DESC").contains("del_flag =");
    }

    @Test
    @DisplayName("change selectPendingTop：LIMIT 尾置 + projectIds=null 不追加 IN；非 null 追加 IN；insert 雪花 ID 回写")
    @SuppressWarnings("unchecked")
    void change_待决议置顶与回写() {
        when(changeMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        changeRepository.selectPendingTop(500, null);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(changeMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("status =").contains("LIMIT 500")
                .doesNotContain("project_id IN").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("pending");

        changeRepository.selectPendingTop(500, List.of(1L, 2L));
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(changeMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSegment()).contains("project_id IN");

        when(changeMapper.insert(any(PmChangePO.class))).thenAnswer(inv -> {
            ((PmChangePO) inv.getArgument(0)).setId(501L);
            return 1;
        });
        PmChange c = new PmChange();
        c.setProjectId(100L);
        changeRepository.insert(c);
        assertThat(c.getId()).isEqualTo(501L);
    }

    // ---------- pm_cost_record ----------

    @Test
    @DisplayName("costRecord selectPageByProject：cost_date/create_time 双降序；AC 两列裁剪与空 IN 短路")
    @SuppressWarnings("unchecked")
    void costRecord_分页与汇总列裁剪() {
        when(costRecordMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(emptyPage());
        costRecordRepository.selectPageByProject(1, 10, 100L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(costRecordMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("project_id =")
                .contains("ORDER BY cost_date DESC,create_time DESC").contains("del_flag =");

        when(costRecordMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        costRecordRepository.selectSubjectAmountsByProjectId(100L);
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(costRecordMapper).selectList(captor2.capture());
        assertThat(captor2.getValue().getSqlSelect()).isEqualTo("subject,amount");

        assertThat(costRecordRepository.selectProjectAmountsByProjectIds(List.of())).isEmpty();
        costRecordRepository.selectProjectAmountsByProjectIds(List.of(1L, 2L));
        ArgumentCaptor<LambdaQueryWrapper> captor3 = queryCaptor();
        verify(costRecordMapper, org.mockito.Mockito.times(2)).selectList(captor3.capture());
        assertThat(captor3.getAllValues().get(1).getSqlSelect()).isEqualTo("project_id,amount");
        assertThat(captor3.getAllValues().get(1).getSqlSegment()).contains("project_id IN").contains("del_flag =");
    }

    @Test
    @DisplayName("costRecord updateById：patch 仅非 null 列写库（红冲场景 remark 为 null 不覆盖）")
    void costRecord_增量更新非null口径() {
        when(costRecordMapper.update(any(), any())).thenReturn(1);
        PmCostRecord patch = new PmCostRecord();
        patch.setId(9L);
        patch.setAmount(java.math.BigDecimal.valueOf(-3));
        costRecordRepository.updateById(patch);
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper> captor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(costRecordMapper).update(any(), captor.capture());
        String sql = captor.getValue().getSqlSet();
        assertThat(sql).contains("amount=").doesNotContain("remark=").contains("update_by=");
    }

    // ---------- pm_issue ----------

    @Test
    @DisplayName("issue selectPageByProject：16 列裁剪排除 description + status/priority 可选；searchTopByKeywords 不查 count 且 and-or 括组保留")
    @SuppressWarnings("unchecked")
    void issue_分页与检索() {
        when(issueMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(emptyPage());
        issueRepository.selectPageByProject(1, 10, 100L, null, null);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(issueMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSelect()).isEqualTo("id,project_id,issue_code,title,issue_type,priority,"
                + "reporter_id,reporter_name,owner_id,owner_name,target_date,escalation_path,status,risk_id,version,create_time");
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).doesNotContain("priority").contains("ORDER BY create_time DESC").contains("del_flag =");

        issueRepository.searchTopByKeywords(List.of(1L), "越权", 10);
        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(issueMapper, org.mockito.Mockito.times(2)).selectPage(pageCaptor.capture(), captor2.capture());
        assertThat(pageCaptor.getAllValues().get(1).searchCount()).isFalse();
        assertThat(captor2.getAllValues().get(1).getSqlSegment())
                .contains("project_id IN").contains("(title LIKE").contains("OR description LIKE")
                .contains("ORDER BY update_time DESC").contains("del_flag =");
        assertThat(issueRepository.searchTopByKeywords(List.of(), "kw", 10)).isEmpty();
        assertThat(issueRepository.countByKeywords(List.of(), "kw")).isZero();
    }

    @Test
    @DisplayName("issue selectOverdueUnfinished：status IN + target_date IS NOT NULL + 早于今日；updateWithVersion 乐观锁 WHERE version")
    @SuppressWarnings("unchecked")
    void issue_升级扫描与乐观锁() {
        when(issueMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        issueRepository.selectOverdueUnfinished(LocalDate.of(2026, 12, 1));
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(issueMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("status IN").contains("target_date IS NOT NULL").contains("target_date <")
                .contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("open", "in_progress");

        when(issueMapper.update(any(), any())).thenReturn(0);
        org.flowengine.pm.domain.model.entity.PmIssue patch = new org.flowengine.pm.domain.model.entity.PmIssue();
        patch.setId(3L);
        patch.setStatus("closed");
        issueRepository.updateWithVersion(patch, 4);
        ArgumentCaptor<com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper> ucaptor =
                ArgumentCaptor.forClass(com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper.class);
        verify(issueMapper).update(any(), ucaptor.capture());
        assertThat(ucaptor.getValue().getSqlSegment()).contains("id =").contains("version =")
                .contains("del_flag =");
        assertThat(ucaptor.getValue().getSqlSet()).contains("status=").contains("version = version + 1");
    }

    // ---------- pm_milestone ----------

    @Test
    @DisplayName("milestone selectPageByProject：14 列裁剪排除 description + planned_date ASC；selectUpcomingWithin 空 IN 短路 + actual_date IS NULL")
    @SuppressWarnings("unchecked")
    void milestone_分页与到期窗口() {
        when(milestoneMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(emptyPage());
        milestoneRepository.selectPageByProject(1, 10, 100L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(milestoneMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSelect()).isEqualTo("id,project_id,name,planned_date,actual_date,"
                + "owner_id,owner_name,deliverable,acceptor_id,acceptor_name,acceptance_status,task_id,version,create_time");
        assertThat(captor.getValue().getSqlSegment()).contains("ORDER BY planned_date ASC").contains("del_flag =");

        assertThat(milestoneRepository.selectUpcomingWithin(List.of(), LocalDate.now(), LocalDate.now())).isEmpty();
        when(milestoneMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        milestoneRepository.selectUpcomingWithin(List.of(1L), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(milestoneMapper).selectList(captor2.capture());
        assertThat(captor2.getValue().getSqlSegment()).contains("project_id IN")
                .contains("planned_date >=").contains("planned_date <=").contains("actual_date IS NULL")
                .contains("ORDER BY planned_date ASC").contains("del_flag =");
    }

    // ---------- pm_risk ----------

    @Test
    @DisplayName("risk selectPageByProject：17 列裁剪排除 trigger_condition；selectTopRed 双等值 + score/create_time 双降序 + LIMIT")
    @SuppressWarnings("unchecked")
    void risk_分页与高分扫描() {
        when(riskMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(emptyPage());
        riskRepository.selectPageByProject(1, 10, 100L, "open", "");
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(riskMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSelect()).isEqualTo("id,project_id,risk_code,description,category,"
                + "probability,impact,score,level,strategy,owner_id,owner_name,response_task_id,status,issue_id,version,create_time");
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("status =").doesNotContain("level =").contains("del_flag =");

        when(riskMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        riskRepository.selectTopRed(20);
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(riskMapper).selectList(captor2.capture());
        assertThat(captor2.getValue().getSqlSegment()).contains("level =").contains("status =")
                .contains("ORDER BY score DESC,create_time DESC").contains("LIMIT 20").contains("del_flag =");
        assertThat(captor2.getValue().getParamNameValuePairs().values()).contains("red", "open");
    }

    @Test
    @DisplayName("risk selectListByProject 全列（不排除长文本）；countOpenByProject 与区间取数")
    @SuppressWarnings("unchecked")
    void risk_导出与计数() {
        when(riskMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        riskRepository.selectListByProject(100L, null, null);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(riskMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSelect()).isNull();
        assertThat(captor.getValue().getSqlSegment()).contains("project_id =")
                .contains("ORDER BY create_time DESC").contains("del_flag =");

        riskRepository.selectCreatedBetweenByProject(100L,
                LocalDateTime.of(2026, 11, 23, 0, 0), LocalDateTime.of(2026, 11, 30, 0, 0));
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(riskMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSegment()).contains("create_time >=").contains("create_time <");

        when(riskMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(5L);
        assertThat(riskRepository.countOpenByProject(100L)).isEqualTo(5L);
        assertThat(riskRepository.countByProjectIdsLikeDescription(List.of(), "kw")).isZero();
    }

    @Test
    @DisplayName("risk searchTopByProjectIds：7 列摘要 + description LIKE + update_time DESC + 不查 count；insert 雪花 ID 回写")
    @SuppressWarnings("unchecked")
    void risk_检索与回写() {
        when(riskMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(emptyPage());
        riskRepository.searchTopByProjectIds(List.of(1L), "延期", 10);
        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(riskMapper).selectPage(pageCaptor.capture(), captor.capture());
        assertThat(pageCaptor.getValue().searchCount()).isFalse();
        assertThat(captor.getValue().getSqlSelect())
                .isEqualTo("id,project_id,risk_code,description,level,status,update_time");
        assertThat(captor.getValue().getSqlSegment()).contains("project_id IN").contains("description LIKE")
                .contains("ORDER BY update_time DESC").contains("del_flag =");

        when(riskMapper.insert(any(PmRiskPO.class))).thenAnswer(inv -> {
            ((PmRiskPO) inv.getArgument(0)).setId(601L);
            return 1;
        });
        org.flowengine.pm.domain.model.entity.PmRisk risk = new org.flowengine.pm.domain.model.entity.PmRisk();
        risk.setProjectId(100L);
        riskRepository.insert(risk);
        assertThat(risk.getId()).isEqualTo(601L);
    }

    // ---------- pm_worklog ----------

    @Test
    @DisplayName("worklog selectPageByFilter：全空可选条件不追加 + work_date/create_time 双降序；带值逐条追加")
    @SuppressWarnings("unchecked")
    void worklog_分页可选条件() {
        when(worklogMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(emptyPage());
        worklogRepository.selectPageByFilter(1, 10, null, null, 2L, "", null, null);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(worklogMapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        // work_date 仅出现在排序（恒有），谓词侧全空应不追加 project_id/task_id/status/区间
        assertThat(sql).doesNotContain("project_id").doesNotContain("task_id").doesNotContain("status =")
                .doesNotContain("work_date >=").doesNotContain("work_date <=").contains("user_id =")
                .contains("ORDER BY work_date DESC,create_time DESC").contains("del_flag =");

        worklogRepository.selectPageByFilter(1, 10, 100L, 5L, 2L, "approved",
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(worklogMapper, org.mockito.Mockito.times(2)).selectPage(any(Page.class), captor2.capture());
        String full = captor2.getAllValues().get(1).getSqlSegment();
        assertThat(full).contains("project_id =").contains("task_id =").contains("status =")
                .contains("work_date >=").contains("work_date <=");
    }

    @Test
    @DisplayName("worklog 取数列裁剪：dayCount/stats 列集逐字，excludeId 可选 ne；红冲计数 red_flush_of + status <>")
    @SuppressWarnings("unchecked")
    void worklog_列裁剪与红冲计数() {
        when(worklogMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        worklogRepository.selectDayCountHours(2L, LocalDate.of(2026, 12, 1), List.of("draft", "submitted", "approved"), null);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(worklogMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSelect()).isEqualTo("hours");
        assertThat(captor.getValue().getSqlSegment()).contains("status IN").doesNotContain("id <>").contains("del_flag =");

        worklogRepository.selectDayCountHours(2L, LocalDate.of(2026, 12, 1), List.of("draft"), 77L);
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(worklogMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSegment()).contains("id <>");

        worklogRepository.selectStatsRows(100L, null, null);
        ArgumentCaptor<LambdaQueryWrapper> captor3 = queryCaptor();
        verify(worklogMapper, org.mockito.Mockito.times(3)).selectList(captor3.capture());
        assertThat(captor3.getAllValues().get(2).getSqlSelect()).isEqualTo("user_id,user_name,work_type,hours");
        assertThat(captor3.getAllValues().get(2).getSqlSegment()).doesNotContain("work_date >=");

        worklogRepository.selectApprovedHours(100L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 7));
        ArgumentCaptor<LambdaQueryWrapper> captor4 = queryCaptor();
        verify(worklogMapper, org.mockito.Mockito.times(4)).selectList(captor4.capture());
        assertThat(captor4.getAllValues().get(3).getSqlSelect()).isEqualTo("hours");
        assertThat(captor4.getAllValues().get(3).getSqlSegment()).contains("work_date >=").contains("work_date <=");

        when(worklogMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(1L);
        assertThat(worklogRepository.countRedFlushOf(88L, "rejected")).isEqualTo(1L);
        ArgumentCaptor<LambdaQueryWrapper> captor5 = queryCaptor();
        verify(worklogMapper).selectCount(captor5.capture());
        assertThat(captor5.getValue().getSqlSegment()).contains("red_flush_of =").contains("status <>")
                .contains("del_flag =");
    }

    @Test
    @DisplayName("worklog selectSubmittedTop LIMIT 尾置 + null 不限项目；selectByTaskIds 空短路；insert 雪花 ID 回写")
    @SuppressWarnings("unchecked")
    void worklog_置顶任务取数与回写() {
        when(worklogMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        worklogRepository.selectSubmittedTop(500, null);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(worklogMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("status =").contains("LIMIT 500")
                .doesNotContain("project_id IN").contains("ORDER BY create_time DESC").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("submitted");

        assertThat(worklogRepository.selectByTaskIds(List.of())).isEmpty();
        worklogRepository.selectByTaskIds(List.of(1L, 2L));
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(worklogMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSegment()).contains("task_id IN").contains("del_flag =");

        when(worklogMapper.insert(any(PmWorklogPO.class))).thenAnswer(inv -> {
            ((PmWorklogPO) inv.getArgument(0)).setId(701L);
            return 1;
        });
        PmWorklog w = new PmWorklog();
        w.setProjectId(100L);
        worklogRepository.insert(w);
        assertThat(w.getId()).isEqualTo(701L);
    }
}

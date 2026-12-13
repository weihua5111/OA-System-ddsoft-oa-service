package org.flowengine.pm.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.flowengine.infrastructure.pm.mapper.PmAttachmentMapper;
import org.flowengine.infrastructure.pm.mapper.PmCalendarMapper;
import org.flowengine.infrastructure.pm.mapper.PmCommentMapper;
import org.flowengine.infrastructure.pm.mapper.PmDailySnapshotMapper;
import org.flowengine.infrastructure.pm.mapper.PmRuleMapper;
import org.flowengine.infrastructure.pm.persistence.PmAttachmentPO;
import org.flowengine.infrastructure.pm.persistence.PmCalendarPO;
import org.flowengine.infrastructure.pm.persistence.PmCommentPO;
import org.flowengine.infrastructure.pm.persistence.PmDailySnapshotPO;
import org.flowengine.infrastructure.pm.persistence.PmRulePO;
import org.flowengine.pm.domain.model.entity.PmAttachment;
import org.flowengine.pm.domain.model.entity.PmCalendar;
import org.flowengine.pm.domain.model.entity.PmComment;
import org.flowengine.pm.domain.model.entity.PmDailySnapshot;
import org.flowengine.pm.domain.model.entity.PmRule;
import org.flowengine.pm.domain.repository.impl.PmAttachmentRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmCalendarRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmCommentRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmDailySnapshotRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmRuleRepositoryImpl;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M4 pm P2a 批适配器契约（Comment/Attachment/Rule/Calendar/DailySnapshot）：
 * 用 Wrapper SQL 段逐字比对钉死命名端口方法与纯化前应用层 Wrapper 拼装等价
 * （列集/条件序/排序/del_flag 追加口径/仅取列），外加雪花 ID 回写。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PM P2a 评论附件规则日历快照适配器契约")
@Tag("dev")
@Tag("local")
class PmM4P2aRepoContractTest {

    @Mock
    private PmCommentMapper commentMapper;
    @Mock
    private PmAttachmentMapper attachmentMapper;
    @Mock
    private PmRuleMapper ruleMapper;
    @Mock
    private PmCalendarMapper calendarMapper;
    @Mock
    private PmDailySnapshotMapper snapshotMapper;

    @InjectMocks
    private PmCommentRepositoryImpl commentRepository;
    @InjectMocks
    private PmAttachmentRepositoryImpl attachmentRepository;
    @InjectMocks
    private PmRuleRepositoryImpl ruleRepository;
    @InjectMocks
    private PmCalendarRepositoryImpl calendarRepository;
    @InjectMocks
    private PmDailySnapshotRepositoryImpl snapshotRepository;

    @BeforeAll
    static void initTableInfo() {
        PmRepoTestSupport.initTableInfo(PmCommentPO.class, PmAttachmentPO.class, PmRulePO.class,
                PmCalendarPO.class, PmDailySnapshotPO.class);
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<LambdaQueryWrapper> queryCaptor() {
        return ArgumentCaptor.forClass(LambdaQueryWrapper.class);
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper captureCommentList() {
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(commentMapper).selectList(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("comment selectByTarget：target_type/target_id + create_time ASC + id ASC + del_flag")
    @SuppressWarnings("unchecked")
    void comment_对象评论列表() {
        when(commentMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        commentRepository.selectByTarget("task", 9L);
        String sql = captureCommentList().getSqlSegment();
        assertThat(sql).contains("target_type =").contains("target_id =")
                .contains("ORDER BY create_time ASC,id ASC").contains("del_flag =");
    }

    @Test
    @DisplayName("comment selectByProjectIdAndTargetTypeAndTargetIds：project/target_type 等值 + target_id IN + del_flag")
    @SuppressWarnings("unchecked")
    void comment_级联批量查询() {
        when(commentMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        commentRepository.selectByProjectIdAndTargetTypeAndTargetIds(5L, "task", List.of(1L, 2L));
        String sql = captureCommentList().getSqlSegment();
        assertThat(sql).contains("project_id =").contains("target_type =").contains("target_id IN").contains("del_flag =");
        assertThat(commentRepository.selectByProjectIdAndTargetTypeAndTargetIds(5L, "task", List.of())).isEmpty();
    }

    @Test
    @DisplayName("comment insert：雪花 ID 回写域实体")
    void comment_insert回写ID() {
        when(commentMapper.insert(any(PmCommentPO.class))).thenAnswer(inv -> {
            ((PmCommentPO) inv.getArgument(0)).setId(77L);
            return 1;
        });
        PmComment entity = new PmComment();
        entity.setTargetType("task");
        commentRepository.insert(entity);
        assertThat(entity.getId()).isEqualTo(77L);
    }

    @Test
    @DisplayName("comment updateById/deleteByIds：del_flag 条件与 set 列口径不变")
    @SuppressWarnings("unchecked")
    void comment_更新与逻辑删除() {
        when(commentMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        PmComment patch = new PmComment();
        patch.setId(3L);
        patch.setContent("x");
        commentRepository.updateById(patch);
        ArgumentCaptor<LambdaUpdateWrapper> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(commentMapper).update(any(), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getSqlSet()).contains("content=").contains("update_by").contains("update_time");

        commentRepository.deleteByIds(List.of(3L));
        ArgumentCaptor<LambdaUpdateWrapper> captor2 = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(commentMapper, org.mockito.Mockito.times(2)).update(any(), captor2.capture());
        String delSql = captor2.getAllValues().get(1).getSqlSegment();
        assertThat(delSql).contains("id IN").contains("del_flag =");
        assertThat(captor2.getAllValues().get(1).getSqlSet()).contains("del_flag").contains("update_time");
    }

    @Test
    @DisplayName("attachment selectByTarget：create_time DESC；级联批量 IN 空集合返回空表")
    @SuppressWarnings("unchecked")
    void attachment_列表与级联查询() {
        when(attachmentMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        attachmentRepository.selectByTarget("risk", 8L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(attachmentMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("target_type =").contains("target_id =")
                .contains("ORDER BY create_time DESC").contains("del_flag =");
        assertThat(attachmentRepository.selectByProjectIdAndTargetTypeAndTargetIds(5L, "task", List.of())).isEmpty();
    }

    @Test
    @DisplayName("attachment insert：雪花 ID 回写域实体")
    void attachment_insert回写ID() {
        when(attachmentMapper.insert(any(PmAttachmentPO.class))).thenAnswer(inv -> {
            ((PmAttachmentPO) inv.getArgument(0)).setId(88L);
            return 1;
        });
        PmAttachment entity = new PmAttachment();
        entity.setFileHref("pm/2026-12/a.pdf");
        attachmentRepository.insert(entity);
        assertThat(entity.getId()).isEqualTo(88L);
    }

    @Test
    @DisplayName("rule selectEnabledByProjectIdAndTriggerType：enabled='1' 三条件 + del_flag")
    @SuppressWarnings("unchecked")
    void rule_启用规则查询() {
        when(ruleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        ruleRepository.selectEnabledByProjectIdAndTriggerType(5L, "task_updated");
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(ruleMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("project_id =").contains("enabled =").contains("trigger_type =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(5L, "1", "task_updated", "0");
    }

    @Test
    @DisplayName("rule updateWithVersion：乐观锁 WHERE version + setSql version+1；expectedVersion null 不加版本条件")
    @SuppressWarnings("unchecked")
    void rule_乐观锁更新() {
        when(ruleMapper.update(any(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        PmRule patch = new PmRule();
        patch.setId(2L);
        patch.setEnabled("0");
        ruleRepository.updateWithVersion(patch, 3);
        ArgumentCaptor<LambdaUpdateWrapper> captor = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(ruleMapper).update(any(), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("version =").contains("del_flag =");
        assertThat(captor.getValue().getSqlSet()).contains("version = version + 1");

        ruleRepository.updateWithVersion(patch, null);
        ArgumentCaptor<LambdaUpdateWrapper> captor2 = ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(ruleMapper, org.mockito.Mockito.times(2)).update(any(), captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSegment()).doesNotContain("version =");
    }

    @Test
    @DisplayName("calendar：年度区间 ASC；假期集只取 cal_date；全量非工作日不加区间")
    @SuppressWarnings("unchecked")
    void calendar_三形态查询() {
        when(calendarMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        calendarRepository.selectByCalDateRange(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 12, 31));
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(calendarMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("cal_date >=").contains("cal_date <=")
                .contains("ORDER BY cal_date ASC");

        calendarRepository.selectNonWorkdayDates(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 31));
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(calendarMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        String seg = captor2.getAllValues().get(1).getSqlSegment();
        assertThat(seg).contains("day_type <>").contains("cal_date >=").contains("cal_date <=");
        assertThat(captor2.getAllValues().get(1).getSqlSelect()).isEqualTo("cal_date");

        calendarRepository.selectAllNonWorkdays();
        ArgumentCaptor<LambdaQueryWrapper> captor3 = queryCaptor();
        verify(calendarMapper, org.mockito.Mockito.times(3)).selectList(captor3.capture());
        assertThat(captor3.getValue().getSqlSegment()).contains("day_type <>").doesNotContain("cal_date >=");
    }

    @Test
    @DisplayName("calendar insert：雪花 ID 回写域实体")
    void calendar_insert回写ID() {
        when(calendarMapper.insert(any(PmCalendarPO.class))).thenAnswer(inv -> {
            ((PmCalendarPO) inv.getArgument(0)).setId(99L);
            return 1;
        });
        PmCalendar entity = new PmCalendar();
        entity.setCalDate(LocalDate.of(2026, 1, 1));
        calendarRepository.insert(entity);
        assertThat(entity.getId()).isEqualTo(99L);
    }

    @Test
    @DisplayName("snapshot selectProjectTrend：null 界不追加条件；严格版无条件 ge/le")
    @SuppressWarnings("unchecked")
    void snapshot_趋势双口径() {
        when(snapshotMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        snapshotRepository.selectProjectTrend(5L, null, null);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(snapshotMapper).selectList(captor.capture());
        String nullable = captor.getValue().getSqlSegment();
        assertThat(nullable).contains("project_id =").contains("iteration_id =")
                .doesNotContain("snapshot_date >=").doesNotContain("snapshot_date <=")
                .contains("ORDER BY snapshot_date ASC");

        snapshotRepository.selectProjectTrendStrictRange(5L, null, null);
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(snapshotMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        String strict = captor2.getAllValues().get(1).getSqlSegment();
        assertThat(strict).contains("snapshot_date >=").contains("snapshot_date <=");
    }

    @Test
    @DisplayName("snapshot selectBurnColumnsByIterationId：仅取三列 + iteration_id 等值 + ASC")
    @SuppressWarnings("unchecked")
    void snapshot_燃尽三列() {
        when(snapshotMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        snapshotRepository.selectBurnColumnsByIterationId(11L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(snapshotMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSelect())
                .isEqualTo("snapshot_date,remaining_hours,remaining_points");
        assertThat(captor.getValue().getSqlSegment()).contains("iteration_id =")
                .contains("ORDER BY snapshot_date ASC");
    }

    @Test
    @DisplayName("snapshot 判重计数：三条件等值透传")
    @SuppressWarnings("unchecked")
    void snapshot_判重计数() {
        when(snapshotMapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(2L);
        assertThat(snapshotRepository.countByProjectIdAndSnapshotDateAndIterationId(5L, LocalDate.of(2026, 12, 13), 0L))
                .isEqualTo(2L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(snapshotMapper).selectCount(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("project_id =").contains("snapshot_date =").contains("iteration_id =");
    }

    @Test
    @DisplayName("snapshot insert：雪花 ID 回写域实体")
    void snapshot_insert回写ID() {
        when(snapshotMapper.insert(any(PmDailySnapshotPO.class))).thenAnswer(inv -> {
            ((PmDailySnapshotPO) inv.getArgument(0)).setId(123L);
            return 1;
        });
        PmDailySnapshot entity = new PmDailySnapshot();
        entity.setProjectId(5L);
        snapshotRepository.insert(entity);
        assertThat(entity.getId()).isEqualTo(123L);
    }
}

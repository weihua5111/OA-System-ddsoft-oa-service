package org.flowengine.pm.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.infrastructure.pm.mapper.PmActivityMapper;
import org.flowengine.infrastructure.pm.mapper.PmBaselineItemMapper;
import org.flowengine.infrastructure.pm.mapper.PmBaselineMapper;
import org.flowengine.infrastructure.pm.mapper.PmBudgetItemMapper;
import org.flowengine.infrastructure.pm.mapper.PmDocumentMapper;
import org.flowengine.infrastructure.pm.mapper.PmIterationMapper;
import org.flowengine.infrastructure.pm.mapper.PmNotificationMapper;
import org.flowengine.infrastructure.pm.mapper.PmRecycleMapper;
import org.flowengine.infrastructure.pm.persistence.PmActivityPO;
import org.flowengine.infrastructure.pm.persistence.PmBaselineItemPO;
import org.flowengine.infrastructure.pm.persistence.PmBaselinePO;
import org.flowengine.infrastructure.pm.persistence.PmBudgetItemPO;
import org.flowengine.infrastructure.pm.persistence.PmDocumentPO;
import org.flowengine.infrastructure.pm.persistence.PmIterationPO;
import org.flowengine.infrastructure.pm.persistence.PmNotificationPO;
import org.flowengine.infrastructure.pm.persistence.PmRecyclePO;
import org.flowengine.pm.domain.model.entity.PmActivity;
import org.flowengine.pm.domain.model.entity.PmDocument;
import org.flowengine.pm.domain.model.entity.PmIteration;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.flowengine.pm.domain.model.entity.PmRecycle;
import org.flowengine.pm.domain.repository.impl.PmActivityRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmBaselineItemRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmBaselineRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmBudgetItemRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmDocumentRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmIterationRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmNotificationRepositoryImpl;
import org.flowengine.pm.domain.repository.impl.PmRecycleRepositoryImpl;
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

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M4 pm P2b 批适配器契约（Activity/Baseline/BaselineItem/BudgetItem/Document/Iteration/Notification/Recycle）：
 * 命名端口方法的 Wrapper SQL 段与纯化前应用层拼装逐字对齐（LIMIT/排序/仅取列/条件可选性），
 * 分页经 PageResult 回传口径不变，雪花 ID 回写域实体。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("PM P2b 活动基线预算文档迭代通知回收站适配器契约")
@Tag("dev")
@Tag("local")
class PmM4P2bRepoContractTest {

    @Mock
    private PmActivityMapper activityMapper;
    @Mock
    private PmBaselineMapper baselineMapper;
    @Mock
    private PmBaselineItemMapper baselineItemMapper;
    @Mock
    private PmBudgetItemMapper budgetItemMapper;
    @Mock
    private PmDocumentMapper documentMapper;
    @Mock
    private PmIterationMapper iterationMapper;
    @Mock
    private PmNotificationMapper notificationMapper;
    @Mock
    private PmRecycleMapper recycleMapper;

    @InjectMocks
    private PmActivityRepositoryImpl activityRepository;
    @InjectMocks
    private PmBaselineRepositoryImpl baselineRepository;
    @InjectMocks
    private PmBaselineItemRepositoryImpl baselineItemRepository;
    @InjectMocks
    private PmBudgetItemRepositoryImpl budgetItemRepository;
    @InjectMocks
    private PmDocumentRepositoryImpl documentRepository;
    @InjectMocks
    private PmIterationRepositoryImpl iterationRepository;
    @InjectMocks
    private PmNotificationRepositoryImpl notificationRepository;
    @InjectMocks
    private PmRecycleRepositoryImpl recycleRepository;

    @BeforeAll
    static void initTableInfo() {
        PmRepoTestSupport.initTableInfo(PmActivityPO.class, PmBaselinePO.class, PmBaselineItemPO.class,
                PmBudgetItemPO.class, PmDocumentPO.class, PmIterationPO.class,
                PmNotificationPO.class, PmRecyclePO.class);
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<LambdaQueryWrapper> queryCaptor() {
        return ArgumentCaptor.forClass(LambdaQueryWrapper.class);
    }

    @Test
    @DisplayName("activity selectPageByProject：可选条件不追加 + create_time/id 双降序，无 del_flag（表本无列）")
    @SuppressWarnings("unchecked")
    void activity_时间线分页() {
        Page<PmActivityPO> page = new Page<>(1, 10);
        page.setRecords(List.of());
        page.setTotal(0L);
        when(activityMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        activityRepository.selectPageByProject(1, 10, 100L, null, null);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(activityMapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("project_id =").contains("ORDER BY create_time DESC,id DESC")
                .doesNotContain("target_type").doesNotContain("del_flag");
    }

    @Test
    @DisplayName("activity selectLatest10ByProjectId：LIMIT 10 尾置；selectTaskTransitions：三条件 + ASC")
    @SuppressWarnings("unchecked")
    void activity_概览与transition() {
        when(activityMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        activityRepository.selectLatest10ByProjectId(100L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(activityMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("project_id =")
                .contains("ORDER BY create_time DESC").contains("LIMIT 10");

        activityRepository.selectTaskTransitionsByProjectId(100L);
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(activityMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSegment())
                .contains("project_id =").contains("target_type =").contains("action =")
                .contains("ORDER BY create_time ASC");
    }

    @Test
    @DisplayName("activity insert：雪花 ID 回写域实体")
    void activity_insert回写ID() {
        when(activityMapper.insert(any(PmActivityPO.class))).thenAnswer(inv -> {
            ((PmActivityPO) inv.getArgument(0)).setId(301L);
            return 1;
        });
        PmActivity a = new PmActivity();
        a.setProjectId(100L);
        activityRepository.insert(a);
        assertThat(a.getId()).isEqualTo(301L);
    }

    @Test
    @DisplayName("baseline selectLatestByProjectId：version_no DESC LIMIT 1 + del_flag；空结果返回 null")
    @SuppressWarnings("unchecked")
    void baseline_最新基线() {
        when(baselineMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(baselineRepository.selectLatestByProjectId(100L)).isNull();
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(baselineMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("project_id =")
                .contains("ORDER BY version_no DESC").contains("LIMIT 1").contains("del_flag =");
    }

    @Test
    @DisplayName("baselineItem selectIdsByBaselineIds：仅取 id 列 + IN + del_flag；selectTaskSnapshots：三列 + object_type='task'")
    @SuppressWarnings("unchecked")
    void baselineItem_列裁剪查询() {
        PmBaselineItemPO po = new PmBaselineItemPO();
        po.setId(9L);
        when(baselineItemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po));
        assertThat(baselineItemRepository.selectIdsByBaselineIds(List.of(1L))).containsExactly(9L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(baselineItemMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSelect()).isEqualTo("id");
        assertThat(captor.getValue().getSqlSegment()).contains("baseline_id IN").contains("del_flag =");

        baselineItemRepository.selectTaskSnapshotsByBaselineId(9L);
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(baselineItemMapper, org.mockito.Mockito.times(2)).selectList(captor2.capture());
        assertThat(captor2.getAllValues().get(1).getSqlSelect())
                .isEqualTo("object_id,planned_start,planned_end");
        assertThat(captor2.getAllValues().get(1).getSqlSegment())
                .contains("baseline_id =").contains("object_type =").contains("del_flag =");
    }

    @Test
    @DisplayName("budgetItem selectPlannedAmountByProjectIds：两列裁剪 + IN + del_flag")
    @SuppressWarnings("unchecked")
    void budgetItem_BAC汇总() {
        when(budgetItemMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        budgetItemRepository.selectPlannedAmountByProjectIds(List.of(1L, 2L));
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(budgetItemMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSelect()).isEqualTo("project_id,planned_amount");
        assertThat(captor.getValue().getSqlSegment()).contains("project_id IN").contains("del_flag =");
    }

    @Test
    @DisplayName("document searchTopByNameLike：六列裁剪 + LIKE + update_time DESC + 不查 count；countByDirIds 空集合短路")
    @SuppressWarnings("unchecked")
    void document_检索与目录计数() {
        Page<PmDocumentPO> page = new Page<>(1, 20, false);
        page.setRecords(List.of());
        when(documentMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        documentRepository.searchTopByNameLike(List.of(1L), "预算", 20);
        ArgumentCaptor<Page> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(documentMapper).selectPage(pageCaptor.capture(), captor.capture());
        assertThat(pageCaptor.getValue().searchCount()).isFalse();
        assertThat(captor.getValue().getSqlSelect())
                .isEqualTo("id,project_id,name,file_name,doc_type,update_time");
        assertThat(captor.getValue().getSqlSegment()).contains("project_id IN").contains("name LIKE")
                .contains("ORDER BY update_time DESC").contains("del_flag =");
        assertThat(documentRepository.countByDirIds(List.of())).isZero();
    }

    @Test
    @DisplayName("iteration selectLatestClosedTop3：status='closed' + update_time DESC + LIMIT 3 + del_flag")
    @SuppressWarnings("unchecked")
    void iteration_速率近三关闭() {
        when(iterationMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        iterationRepository.selectLatestClosedTop3ByProjectId(100L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(iterationMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("project_id =").contains("status =").contains("ORDER BY update_time DESC")
                .contains("LIMIT 3").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("closed");
    }

    @Test
    @DisplayName("iteration selectByProjectIdOrdered：start_date ASC + create_time ASC")
    @SuppressWarnings("unchecked")
    void iteration_列表排序() {
        when(iterationMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        iterationRepository.selectByProjectIdOrdered(100L);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(iterationMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("ORDER BY start_date ASC,create_time ASC")
                .contains("del_flag =");
    }

    @Test
    @DisplayName("notification selectPageByUserId：isRead 可选不追加 + create_time DESC + del_flag")
    @SuppressWarnings("unchecked")
    void notification_本人分页() {
        Page<PmNotificationPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        page.setTotal(0L);
        when(notificationMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        notificationRepository.selectPageByUserId(1, 20, 2L, "");
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(notificationMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("user_id =").doesNotContain("is_read")
                .contains("ORDER BY create_time DESC").contains("del_flag =");
    }

    @Test
    @DisplayName("notification selectSentToday：event_type IN + create_time >= 当日零点；空 IN 短路空表")
    @SuppressWarnings("unchecked")
    void notification_当日键集() {
        when(notificationMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        notificationRepository.selectSentTodayByTargetTypeAndEventTypes("task", List.of("due_soon"));
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(notificationMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("target_type =").contains("event_type IN").contains("create_time >=").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("task", "due_soon", "0");
        assertThat(notificationRepository.selectSentTodayByTargetTypeAndEventTypes("task", List.of())).isEmpty();
    }

    @Test
    @DisplayName("recycle selectPageByProjectScope：scope=null 超管不限范围；非空 project_id IN + deleted_at DESC")
    @SuppressWarnings("unchecked")
    void recycle_范围分页() {
        Page<PmRecyclePO> page = new Page<>(1, 10);
        page.setRecords(List.of());
        page.setTotal(0L);
        when(recycleMapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        recycleRepository.selectPageByProjectScope(1, 10, null, null);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(recycleMapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).doesNotContain("project_id IN").doesNotContain("project_id =");

        recycleRepository.selectPageByProjectScope(1, 10, 7L, List.of(7L, 8L));
        ArgumentCaptor<LambdaQueryWrapper> captor2 = queryCaptor();
        verify(recycleMapper, org.mockito.Mockito.times(2)).selectPage(any(Page.class), captor2.capture());
        String scoped = captor2.getAllValues().get(1).getSqlSegment();
        assertThat(scoped).contains("project_id IN").contains("project_id =")
                .contains("ORDER BY deleted_at DESC").doesNotContain("del_flag");
    }

    @Test
    @DisplayName("recycle selectDeletedBefore：deleted_at < cutoff 透传；insert 雪花 ID 回写")
    @SuppressWarnings("unchecked")
    void recycle_超期批次与回写() {
        when(recycleMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        LocalDateTime cutoff = LocalDateTime.of(2026, 11, 13, 0, 0);
        recycleRepository.selectDeletedBefore(cutoff);
        ArgumentCaptor<LambdaQueryWrapper> captor = queryCaptor();
        verify(recycleMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("deleted_at <");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(cutoff);

        when(recycleMapper.insert(any(PmRecyclePO.class))).thenAnswer(inv -> {
            ((PmRecyclePO) inv.getArgument(0)).setId(401L);
            return 1;
        });
        PmRecycle r = new PmRecycle();
        r.setProjectId(100L);
        recycleRepository.insert(r);
        assertThat(r.getId()).isEqualTo(401L);
    }
}

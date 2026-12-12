package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.incrementer.IdentifierGenerator;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmTask;
import org.flowengine.crm.domain.query.TaskQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmTaskMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmTaskPO;
import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmTaskRepositoryImpl} 适配器契约锁定（collab_task 总表口径）。
 *
 * <p>钉死：读路径三重过滤（source='CRM' + crm_del_flag='0' + del_flag=0）、
 * insert 预取雪花号 + 总表投影列全量回填（source_id=自身 id）、
 * 状态/紧要程度 → 总表九态/四档映射、updateCrmOnly 只落 CRM 列 + jsonb 显式 cast、
 * deleteById 双删除标记同步置 1、deadline ASC + id DESC、selectList 无 LIMIT（现状）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmTaskRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmTaskRepositoryImplTest {

    @Mock
    private FeCrmTaskMapper mapper;

    @Mock
    private IdentifierGenerator identifierGenerator;

    @InjectMocks
    private FeCrmTaskRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmTaskPO.class);
    }

    private static FeCrmTaskPO po(long id) {
        FeCrmTaskPO po = new FeCrmTaskPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @Test
    @DisplayName("selectById：id + source='CRM' + crm_del_flag='0' + del_flag=0 + LIMIT 1；null 入参不查库")
    @SuppressWarnings("unchecked")
    void selectById三重过滤() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(7L));
        assertThat(repository.selectById(7L).getId()).isEqualTo(7L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTaskPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("source =").contains("crm_del_flag =").contains("del_flag =")
                .contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "CRM", "0", 0);
    }

    @Test
    @DisplayName("selectByIds：null/空返回空集；按入参顺序回填；in + 三重过滤")
    @SuppressWarnings("unchecked")
    void selectByIds顺序与过滤() {
        assertThat(repository.selectByIds(null)).isEmpty();
        assertThat(repository.selectByIds(List.of())).isEmpty();
        verifyNoInteractions(mapper);

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po(2L), po(1L)));
        assertThat(repository.selectByIds(List.of(1L, 9L, 2L)))
                .extracting(FeCrmTask::getId).containsExactly(1L, 2L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTaskPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id IN").contains("source =").contains("crm_del_flag =").contains("del_flag =");
    }

    @Test
    @DisplayName("insert：无 id 先取雪花号，投影列全量回填（source_id=自身 id / 回跳地址 / 双状态），id 写回实体")
    void insert预取号与投影列() {
        when(identifierGenerator.nextId(any())).thenReturn(123456L);
        FeCrmTask entity = new FeCrmTask();
        entity.setStatus("doing");
        entity.setPriority("high");
        entity.setParticipants("[\"1001\"]");
        entity.setDelFlag("0");

        assertThat(repository.insert(entity)).isEqualTo(123456L);
        assertThat(entity.getId()).isEqualTo(123456L);

        ArgumentCaptor<FeCrmTaskPO> captor = ArgumentCaptor.forClass(FeCrmTaskPO.class);
        verify(mapper).insert(captor.capture());
        FeCrmTaskPO inserted = captor.getValue();
        assertThat(inserted.getId()).isEqualTo(123456L);
        assertThat(inserted.getCollabCategory()).isEqualTo("CRM");
        assertThat(inserted.getCollabType()).isEqualTo("task");
        assertThat(inserted.getCollabSource()).isEqualTo("CRM");
        assertThat(inserted.getCollabSourceId()).isEqualTo(123456L);
        assertThat(inserted.getCollabSourceStatus()).isEqualTo("doing");
        assertThat(inserted.getCollabSourceUrl()).isEqualTo("/crms/office/task/detail?id=123456");
        assertThat(inserted.getCollabDelFlag()).isZero();
        assertThat(inserted.getCollabStatus()).isEqualTo(3);
        assertThat(inserted.getCollabPriority()).isEqualTo(3);
        assertThat(inserted.getParticipantIds()).isEqualTo("[\"1001\"]");
    }

    @Test
    @DisplayName("insert：已有 id 不再取号，source_id 仍等于自身 id")
    void insert已有id不取号() {
        FeCrmTask entity = new FeCrmTask();
        entity.setId(77L);
        entity.setDelFlag("0");

        assertThat(repository.insert(entity)).isEqualTo(77L);

        verifyNoInteractions(identifierGenerator);
        ArgumentCaptor<FeCrmTaskPO> captor = ArgumentCaptor.forClass(FeCrmTaskPO.class);
        verify(mapper).insert(captor.capture());
        assertThat(captor.getValue().getCollabSourceId()).isEqualTo(77L);
        assertThat(captor.getValue().getCollabSourceUrl()).isEqualTo("/crms/office/task/detail?id=77");
    }

    @Test
    @DisplayName("状态映射：doing→3 / finished→6 / cancelled→8 / unfinished、timeout→7 / null 与其它→2")
    void 状态九态映射() {
        String[][] cases = {
                {"doing", "3"}, {"finished", "6"}, {"cancelled", "8"},
                {"unfinished", "7"}, {"timeout", "7"}, {null, "2"}, {"unknown", "2"}};
        for (String[] c : cases) {
            FeCrmTaskPO po = new FeCrmTaskPO();
            po.setStatus(c[0]);
            FeCrmTask entity = new FeCrmTask();
            entity.setId(1L);
            entity.setStatus(c[0]);
            entity.setDelFlag("0");
            when(mapper.updateById(any(FeCrmTaskPO.class))).thenReturn(1);
            repository.update(entity);
            ArgumentCaptor<FeCrmTaskPO> captor = ArgumentCaptor.forClass(FeCrmTaskPO.class);
            verify(mapper, org.mockito.Mockito.atLeastOnce()).updateById(captor.capture());
            List<FeCrmTaskPO> all = captor.getAllValues();
            assertThat(all.get(all.size() - 1).getCollabStatus())
                    .as("status=%s", c[0]).isEqualTo(Integer.valueOf(c[1]));
        }
    }

    @Test
    @DisplayName("紧要程度映射：重要且紧急/urgent→4，重要/high→3，low→1，null 与其它→2")
    void 紧要程度四档映射() {
        String[][] cases = {
                {"重要且紧急", "4"}, {"urgent", "4"}, {"重要", "3"}, {"high", "3"},
                {"low", "1"}, {null, "2"}, {"其它", "2"}};
        for (String[] c : cases) {
            FeCrmTask entity = new FeCrmTask();
            entity.setId(1L);
            entity.setPriority(c[0]);
            entity.setDelFlag("0");
            when(mapper.updateById(any(FeCrmTaskPO.class))).thenReturn(1);
            repository.update(entity);
            ArgumentCaptor<FeCrmTaskPO> captor = ArgumentCaptor.forClass(FeCrmTaskPO.class);
            verify(mapper, org.mockito.Mockito.atLeastOnce()).updateById(captor.capture());
            List<FeCrmTaskPO> all = captor.getAllValues();
            assertThat(all.get(all.size() - 1).getCollabPriority())
                    .as("priority=%s", c[0]).isEqualTo(Integer.valueOf(c[1]));
        }
    }

    @Test
    @DisplayName("selectPage：三重过滤 + 条件等值 + keyword 双列 OR + deadline 区间次日开区间 + deadline 升序 id 倒序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmTaskPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(12L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        TaskQuery query = new TaskQuery();
        query.setStatus("doing");
        query.setTaskType("normal");
        query.setOwnerId(1001L);
        query.setCreatorId(1002L);
        query.setBizType("customer");
        query.setBizId(3L);
        query.setDeptId(10L);
        query.setKeyword("任务");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));

        PageResult<FeCrmTask> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(12L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmTaskPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("source =").contains("crm_del_flag =").contains("del_flag =")
                .contains("crm_status =").contains("crm_task_type =").contains("owner_id =")
                .contains("creator_id =").contains("biz_type =").contains("biz_id =").contains("dept_id =")
                .contains("AND (title LIKE").contains("OR task_no LIKE")
                .contains("plan_end >=").contains("plan_end <")
                .contains("plan_end ASC").contains("id DESC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("CRM", "0", 0, "doing", "normal", 1001L, 1002L, "customer", 3L, 10L, "%任务%",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDate.of(2026, 12, 13).atStartOfDay());
    }

    @Test
    @DisplayName("现状锁定：selectList 无 LIMIT 兜底；null query 只保留三重过滤 + 排序")
    @SuppressWarnings("unchecked")
    void selectList无上限现状() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTaskPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("source =").contains("crm_del_flag =").contains("del_flag =")
                .contains("plan_end ASC").contains("id DESC").doesNotContain("LIMIT");
    }

    @Test
    @DisplayName("updateCrmOnly：null/无 id 计 0 不触库；只落 CRM 列 + jsonb cast，where 带 source 与软删")
    @SuppressWarnings("unchecked")
    void updateCrmOnly口径() {
        assertThat(repository.updateCrmOnly(null)).isZero();
        assertThat(repository.updateCrmOnly(new FeCrmTask())).isZero();
        verifyNoInteractions(mapper);

        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        FeCrmTask entity = new FeCrmTask();
        entity.setId(7L);
        entity.setStatus("finished");
        entity.setPriority("low");
        entity.setParticipants("[\"1001\"]");
        assertThat(repository.updateCrmOnly(entity)).isEqualTo(1);

        ArgumentCaptor<LambdaUpdateWrapper<FeCrmTaskPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        String sqlSet = captor.getValue().getSqlSet();
        assertThat(sqlSet).contains("crm_status=").contains("source_status=").contains("crm_priority=")
                .contains("participant_ids=").contains("update_time=")
                .contains("::jsonb");
        // 不反投影总表整型 status/priority（crm_status/source_status 含 "status=" 子串，按边界区分）
        assertThat(sqlSet).doesNotContain(",status=").doesNotContain(",priority=");
        assertThat(sqlSet).doesNotStartWith("status=").doesNotStartWith("priority=");
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("source =").contains("crm_del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains(7L, "CRM", "0", "finished", "low", "[\"1001\"]");
    }

    @Test
    @DisplayName("updateCrmOnly：可选列 null 时不 set（只刷新 update_time）")
    @SuppressWarnings("unchecked")
    void updateCrmOnly空列不set() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        FeCrmTask entity = new FeCrmTask();
        entity.setId(7L);
        repository.updateCrmOnly(entity);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmTaskPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet())
                .contains("update_time=")
                .doesNotContain("crm_status=").doesNotContain("crm_priority=")
                .doesNotContain("::jsonb");
    }

    @Test
    @DisplayName("updateBatch：null/空计 0；BaseMapperPlus 布尔口径（成功返回条数，失败 0）")
    void updateBatch布尔口径() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        verifyNoInteractions(mapper);

        FeCrmTask entity = new FeCrmTask();
        entity.setId(1L);
        entity.setDelFlag("0");
        when(mapper.updateBatchById(anyList())).thenReturn(true);
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(1);
        when(mapper.updateBatchById(anyList())).thenReturn(false);
        assertThat(repository.updateBatch(List.of(entity))).isZero();
    }

    @Test
    @DisplayName("deleteById：null 计 0；双删除标记同步置 1（crm_del_flag='1' + del_flag=1）+ update_time")
    @SuppressWarnings("unchecked")
    void deleteById双标记() {
        assertThat(repository.deleteById(null)).isZero();
        verifyNoInteractions(mapper);

        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmTaskPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet())
                .contains("crm_del_flag=").contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("source =").contains("crm_del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "CRM", "0", "1", 1);
    }

    @Test
    @DisplayName("异常原样上抛：Mapper 抛错不吞不降级")
    void 异常不吞() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectById(7L))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }
}
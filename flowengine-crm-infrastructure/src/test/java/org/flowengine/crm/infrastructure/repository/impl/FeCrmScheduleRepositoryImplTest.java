package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmSchedule;
import org.flowengine.crm.domain.query.ScheduleQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmScheduleMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmSchedulePO;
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
 * {@link FeCrmScheduleRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：日历轴 start_time ASC + id DESC、dateEnd 次日开区间、
 * selectList 无 LIMIT（现状，与多数仓储不同）、deleteById null 计 0、
 * updateBatch 走 BaseMapperPlus 布尔口径（成功返回入参条数）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmScheduleRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmScheduleRepositoryImplTest {

    @Mock
    private FeCrmScheduleMapper mapper;

    @InjectMocks
    private FeCrmScheduleRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmSchedulePO.class);
    }

    private static FeCrmSchedulePO po(long id) {
        FeCrmSchedulePO po = new FeCrmSchedulePO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @Test
    @DisplayName("selectById：id + del_flag='0' + LIMIT 1；null 入参不查库")
    @SuppressWarnings("unchecked")
    void selectById条件与空参() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(7L));
        assertThat(repository.selectById(7L).getId()).isEqualTo(7L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSchedulePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
    }

    @Test
    @DisplayName("selectByIds：null/空返回空集；按入参顺序回填，缺失跳过")
    @SuppressWarnings("unchecked")
    void selectByIds顺序() {
        assertThat(repository.selectByIds(null)).isEmpty();
        assertThat(repository.selectByIds(List.of())).isEmpty();
        verifyNoInteractions(mapper);

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po(2L), po(1L)));
        assertThat(repository.selectByIds(List.of(1L, 9L, 2L)))
                .extracting(FeCrmSchedule::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：status/owner/creator/dept 等值 + title 单 like + start_time 区间次日开区间 + 时间升序 id 倒序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmSchedulePO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(14L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        ScheduleQuery query = new ScheduleQuery();
        query.setStatus("pending");
        query.setOwnerId(1001L);
        query.setCreatorId(1002L);
        query.setDeptId(10L);
        query.setKeyword("会议");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));

        PageResult<FeCrmSchedule> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(14L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmSchedulePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("status =").contains("owner_id =")
                .contains("creator_id =").contains("dept_id =").contains("title LIKE")
                .contains("start_time >=").contains("start_time <")
                .contains("start_time ASC").contains("id DESC");
        assertThat(sql).doesNotContain("start_time <=");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "pending", 1001L, 1002L, 10L, "%会议%",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDate.of(2026, 12, 13).atStartOfDay());
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 排序（本仓储容忍 null query）")
    @SuppressWarnings("unchecked")
    void selectPage空query() {
        Page<FeCrmSchedulePO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSchedulePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("status =").doesNotContain("LIKE")
                .contains("start_time ASC").contains("id DESC");
    }

    @Test
    @DisplayName("现状锁定：selectList 无 LIMIT 兜底，只有软删 + 排序；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList无上限现状() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSchedulePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").contains("start_time ASC").contains("id DESC")
                .doesNotContain("LIMIT");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；updateBatch 布尔口径（成功返回条数，失败 0，null/空不触库）")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmSchedulePO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmSchedulePO.class).setId(88L);
            return 1;
        });
        FeCrmSchedule entity = new FeCrmSchedule();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmSchedulePO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        when(mapper.updateBatchById(anyList())).thenReturn(true);
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(1);
        when(mapper.updateBatchById(anyList())).thenReturn(false);
        assertThat(repository.updateBatch(List.of(entity))).isZero();
    }

    @Test
    @DisplayName("deleteById：null 计 0 不触库；set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById空参与逻辑删除() {
        assertThat(repository.deleteById(null)).isZero();
        verifyNoInteractions(mapper);

        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmSchedulePO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
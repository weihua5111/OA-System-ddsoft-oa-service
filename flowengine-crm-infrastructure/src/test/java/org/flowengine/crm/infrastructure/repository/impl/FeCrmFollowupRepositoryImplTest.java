package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmFollowup;
import org.flowengine.crm.domain.query.FollowupQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmFollowupMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmFollowupPO;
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
import java.time.LocalDateTime;
import java.time.LocalTime;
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
 * {@link FeCrmFollowupRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：follow_time DESC + id ASC（注意 id 是升序，与多数仓储的双倒序不同）、
 * keyword 单 like content、日期区间落 follow_time（end 补 LocalTime.MAX）、
 * selectByBiz 双参 null 兜底 + LIMIT 1000、updateBatch 的 -2 按 1 计。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmFollowupRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmFollowupRepositoryImplTest {

    @Mock
    private FeCrmFollowupMapper mapper;

    @InjectMocks
    private FeCrmFollowupRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmFollowupPO.class);
    }

    private static FeCrmFollowupPO po(long id) {
        FeCrmFollowupPO po = new FeCrmFollowupPO();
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmFollowupPO>> captor =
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
                .extracting(FeCrmFollowup::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：biz/类型/创建人/部门等值 + content 单 like + follow_time 区间 end 补 MAX + 时间倒序 id 升序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmFollowupPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(28L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        FollowupQuery query = new FollowupQuery();
        query.setBizType("customer");
        query.setBizId(3L);
        query.setFollowType("visit");
        query.setCreatorId(1001L);
        query.setDeptId(10L);
        query.setKeyword("拜访");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));

        PageResult<FeCrmFollowup> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(28L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmFollowupPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("biz_type =").contains("biz_id =")
                .contains("follow_type =").contains("creator_id =").contains("dept_id =")
                .contains("content LIKE").contains("follow_time >=").contains("follow_time <=")
                .contains("follow_time DESC").contains("id ASC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "customer", 3L, "visit", 1001L, 10L, "%拜访%",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDateTime.of(LocalDate.of(2026, 12, 12), LocalTime.MAX));
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 排序（本仓储容忍 null query）")
    @SuppressWarnings("unchecked")
    void selectPage空query() {
        Page<FeCrmFollowupPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmFollowupPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("biz_type =").doesNotContain("LIKE")
                .contains("follow_time DESC").contains("id ASC");
    }

    @Test
    @DisplayName("selectByBiz：任一参 null 返回空集不触库；biz 双等值 + 软删 + id ASC + LIMIT 1000")
    @SuppressWarnings("unchecked")
    void selectByBiz口径() {
        assertThat(repository.selectByBiz(null, 3L)).isEmpty();
        assertThat(repository.selectByBiz("customer", null)).isEmpty();
        verifyNoInteractions(mapper);

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po(1L)));
        assertThat(repository.selectByBiz("customer", 3L)).hasSize(1);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmFollowupPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("biz_type =").contains("biz_id =").contains("del_flag =")
                .contains("id ASC").contains("LIMIT 1000");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("customer", 3L, "0");
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限与异常() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmFollowupPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000")
                .contains("follow_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；updateBatch 的 -2 按 1 计，results null 计 0")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmFollowupPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmFollowupPO.class).setId(88L);
            return 1;
        });
        FeCrmFollowup entity = new FeCrmFollowup();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmFollowupPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        BatchResult mixed = new BatchResult(null, null);
        mixed.setUpdateCounts(new int[]{-2, 1});
        when(mapper.updateById(anyList())).thenReturn(List.of(mixed));
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(2);

        when(mapper.updateById(anyList())).thenReturn(null);
        assertThat(repository.updateBatch(List.of(entity))).isZero();
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmFollowupPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
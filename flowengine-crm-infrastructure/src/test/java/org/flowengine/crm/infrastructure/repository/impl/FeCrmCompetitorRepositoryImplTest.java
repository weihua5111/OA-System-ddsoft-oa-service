package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmCompetitor;
import org.flowengine.crm.domain.query.CompetitorQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmCompetitorMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCompetitorPO;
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
 * {@link FeCrmCompetitorRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：不做归属人收敛（ownerId 只是普通等值条件）、日期区间落 create_time、
 * keyword 四列 OR LIKE、create_time DESC + id DESC、LIMIT 1000、
 * selectByIds 入参顺序、updateBatch 求和、逻辑删除拼装。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmCompetitorRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmCompetitorRepositoryImplTest {

    @Mock
    private FeCrmCompetitorMapper mapper;

    @InjectMocks
    private FeCrmCompetitorRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmCompetitorPO.class);
    }

    private static FeCrmCompetitorPO po(long id) {
        FeCrmCompetitorPO po = new FeCrmCompetitorPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @Test
    @DisplayName("selectById：id + del_flag='0' + LIMIT 1；null 入参不查库；未命中 null")
    @SuppressWarnings("unchecked")
    void selectById条件与空参() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(7L));
        assertThat(repository.selectById(7L).getId()).isEqualTo(7L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCompetitorPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.selectById(8L)).isNull();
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
                .extracting(FeCrmCompetitor::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：四文本等值 + 日期区间落 create_time + keyword 四列 OR + 双倒序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmCompetitorPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(11L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        CompetitorQuery query = new CompetitorQuery();
        query.setOwnerId(1001L);
        query.setDeptId(10L);
        query.setIndustry("软件");
        query.setScale("large");
        query.setProvince("浙江");
        query.setCity("杭州");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setKeyword("对手");

        PageResult<FeCrmCompetitor> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(11L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmCompetitorPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("owner_id =").contains("dept_id =")
                .contains("industry =").contains("scale =").contains("province =").contains("city =")
                .contains("create_time >=").contains("create_time <=")
                .contains("AND (competitor_no LIKE").contains("OR competitor_name LIKE")
                .contains("OR industry LIKE").contains("OR city LIKE")
                .contains("create_time DESC").contains("id DESC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 1001L, 10L, "软件", "large", "浙江", "杭州",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDateTime.of(LocalDate.of(2026, 12, 12), LocalTime.MAX), "%对手%");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双倒序")
    @SuppressWarnings("unchecked")
    void selectPage空query() {
        Page<FeCrmCompetitorPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCompetitorPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("industry =").doesNotContain("LIKE")
                .contains("create_time DESC").contains("id DESC");
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限与异常() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCompetitorPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("insert：回填 id；update：影响行数透传")
    void insert与update() {
        when(mapper.insert(any(FeCrmCompetitorPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmCompetitorPO.class).setId(88L);
            return 1;
        });
        FeCrmCompetitor entity = new FeCrmCompetitor();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmCompetitorPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);
    }

    @Test
    @DisplayName("updateBatch：null/空返回 0；updateCounts 求和，null 计 0")
    void updateBatch求和() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        verifyNoInteractions(mapper);

        BatchResult withCounts = new BatchResult(null, null);
        withCounts.setUpdateCounts(new int[]{2, 2});
        BatchResult nullCounts = new BatchResult(null, null);
        when(mapper.updateById(anyList())).thenReturn(List.of(withCounts, nullCounts));
        FeCrmCompetitor e1 = new FeCrmCompetitor();
        e1.setId(1L);
        assertThat(repository.updateBatch(List.of(e1))).isEqualTo(4);

        BatchResult noInfo = new BatchResult(null, null);
        noInfo.setUpdateCounts(new int[]{-2, 2, -2});
        when(mapper.updateById(anyList())).thenReturn(List.of(noInfo));
        assertThat(repository.updateBatch(List.of(e1))).isEqualTo(4);
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmCompetitorPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
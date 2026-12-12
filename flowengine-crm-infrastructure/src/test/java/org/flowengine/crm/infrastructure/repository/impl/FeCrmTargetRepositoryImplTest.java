package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmTarget;
import org.flowengine.crm.domain.query.TargetQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmTargetMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmTargetPO;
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
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmTargetRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：归属人收敛的共享分支（includeSharedScope=true 时放行部门/公司目标）、
 * targetScope 落 scope 列、日期区间落 create_time（end 补 LocalTime.MAX）、
 * create_time DESC + id DESC、LIMIT 1000、updateBatch 求和。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmTargetRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmTargetRepositoryImplTest {

    @Mock
    private FeCrmTargetMapper mapper;

    @InjectMocks
    private FeCrmTargetRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmTargetPO.class);
    }

    private static FeCrmTargetPO po(long id) {
        FeCrmTargetPO po = new FeCrmTargetPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmTargetPO> capturePageWrapper(TargetQuery query) {
        Page<FeCrmTargetPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        // 直接取最后一次 selectPage 调用的实参，避免跨多次 verify 的 captor 累积歧义
        return (LambdaQueryWrapper<FeCrmTargetPO>) org.mockito.Mockito.mockingDetails(mapper)
                .getInvocations().stream()
                .filter(inv -> "selectPage".equals(inv.getMethod().getName()))
                .reduce((first, second) -> second).orElseThrow().getArgument(1);
    }

    @Test
    @DisplayName("selectById：id + del_flag='0' + LIMIT 1；null 入参不查库")
    @SuppressWarnings("unchecked")
    void selectById条件与空参() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(7L));
        assertThat(repository.selectById(7L).getId()).isEqualTo(7L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTargetPO>> captor =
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
                .extracting(FeCrmTarget::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：targetScope 落 scope + 期次等值 + 日期区间 end 补 MAX + keyword 双列 OR + 双倒序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmTargetPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(19L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        TargetQuery query = new TargetQuery();
        query.setTargetScope("member");
        query.setMetric("amount");
        query.setPeriod("month");
        query.setYear(2026);
        query.setMonth(12);
        query.setDeptId(10L);
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setKeyword("目标");

        PageResult<FeCrmTarget> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(19L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmTargetPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("scope =").contains("metric =")
                .contains("period =").contains("year =").contains("month =").contains("dept_id =")
                .contains("create_time >=").contains("create_time <=")
                .contains("AND (target_no LIKE").contains("OR target_name LIKE")
                .contains("create_time DESC").contains("id DESC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "member", "amount", "month", 2026, 12, 10L,
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDateTime.of(LocalDate.of(2026, 12, 12), LocalTime.MAX), "%目标%");
    }

    @Test
    @DisplayName("归属人收敛：ownerId 单独传只等值；includeSharedScope=true 放行部门/公司目标（OR scope IN）")
    void 归属人共享分支() {
        TargetQuery mine = new TargetQuery();
        mine.setOwnerId(1001L);
        LambdaQueryWrapper<FeCrmTargetPO> mineWrapper = capturePageWrapper(mine);
        assertThat(mineWrapper.getSqlSegment()).contains("owner_id =").doesNotContain("scope IN");

        TargetQuery shared = new TargetQuery();
        shared.setOwnerId(1001L);
        shared.setIncludeSharedScope(true);
        LambdaQueryWrapper<FeCrmTargetPO> sharedWrapper = capturePageWrapper(shared);
        assertThat(sharedWrapper.getSqlSegment()).contains("AND (owner_id =").contains("OR scope IN");
        assertThat(sharedWrapper.getParamNameValuePairs().values()).contains(1001L, "dept", "company");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双倒序，不追加归属人条件")
    void selectPage空query() {
        assertThat(capturePageWrapper(null).getSqlSegment())
                .contains("del_flag =").doesNotContain("owner_id =").doesNotContain("LIKE")
                .contains("create_time DESC").contains("id DESC");
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限与异常() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTargetPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；updateBatch 求和（null 计 0）")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmTargetPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmTargetPO.class).setId(88L);
            return 1;
        });
        FeCrmTarget entity = new FeCrmTarget();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmTargetPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        BatchResult withCounts = new BatchResult(null, null);
        withCounts.setUpdateCounts(new int[]{1, 2});
        when(mapper.updateById(anyList())).thenReturn(List.of(withCounts));
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(3);

        BatchResult noInfo = new BatchResult(null, null);
        noInfo.setUpdateCounts(new int[]{-2, 2, -2});
        when(mapper.updateById(anyList())).thenReturn(List.of(noInfo));
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(4);
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmTargetPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
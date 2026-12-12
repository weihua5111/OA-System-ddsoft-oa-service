package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmRefund;
import org.flowengine.crm.domain.query.RefundQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmRefundMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmRefundPO;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmRefundRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：日期区间落 refund_date、申请时间区间直传、退款方式等值、keyword 三列 OR。
 *
 * <p>updateBatch 走注入 mapper 批量 updateById，返回真实影响行数
 * （CrmBatchSupport 口径：SUCCESS_NO_INFO(-2) 按 1 计）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmRefundRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmRefundRepositoryImplTest {

    @Mock
    private FeCrmRefundMapper mapper;

    @InjectMocks
    private FeCrmRefundRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmRefundPO.class);
    }

    private static FeCrmRefundPO po(long id) {
        FeCrmRefundPO po = new FeCrmRefundPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmRefundPO> lastPageWrapper(RefundQuery query) {
        Page<FeCrmRefundPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmRefundPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmRefundPO>> captor =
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
                .extracting(FeCrmRefund::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：refund_date 区间 + 申请时间直传 + 方式等值 + keyword 三列 OR + 分页透传")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmRefundPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(23L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        RefundQuery query = new RefundQuery();
        query.setCustomerId(3L);
        query.setOrderId(5L);
        query.setOwnerId(1001L);
        query.setStatus("approved");
        query.setDeptId(10L);
        query.setMethod("bank");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setApplyTimeStart(LocalDateTime.of(2026, 12, 1, 0, 0));
        query.setApplyTimeEnd(LocalDateTime.of(2026, 12, 12, 0, 0));
        query.setKeyword("TK");

        PageResult<FeCrmRefund> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(23L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmRefundPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("customer_id =").contains("order_id =")
                .contains("owner_id =").contains("status =").contains("dept_id =").contains("method =")
                .contains("refund_date >=").contains("refund_date <=")
                .contains("apply_time >=").contains("apply_time <=")
                .contains("AND (refund_no LIKE").contains("OR customer_name LIKE").contains("OR order_no LIKE");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 3L, 5L, 1001L, "approved", 10L, "bank",
                        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12), "%TK%");
    }

    @Test
    @DisplayName("分页与列表默认排序统一：均为 refund_date 倒序 + id 升序；列表带 LIMIT 1000")
    @SuppressWarnings("unchecked")
    void 分页与列表默认排序统一() {
        assertThat(lastPageWrapper(new RefundQuery()).getSqlSegment())
                .contains("refund_date DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(new RefundQuery());
        ArgumentCaptor<LambdaQueryWrapper<FeCrmRefundPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("refund_date DESC").contains("id ASC").contains("LIMIT 1000")
                .doesNotContain("create_time DESC");
    }

    @Test
    @DisplayName("排序白名单：refundNo asc 命中；白名单外回落 refund_date DESC")
    void 排序白名单口径() {
        RefundQuery sorted = new RefundQuery();
        sorted.setOrderBy("refundNo");
        sorted.setOrderDirection("asc");
        assertThat(lastPageWrapper(sorted).getSqlSegment())
                .contains("refund_no ASC").contains("id ASC").doesNotContain("refund_date DESC");

        RefundQuery illegal = new RefundQuery();
        illegal.setOrderBy("hack");
        assertThat(lastPageWrapper(illegal).getSqlSegment())
                .contains("refund_date DESC").contains("id ASC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmRefundPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmRefundPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("refund_date DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmRefundPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("refund_date DESC").contains("id ASC").contains("LIMIT 1000");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；异常不吞")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmRefundPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmRefundPO.class).setId(88L);
            return 1;
        });
        FeCrmRefund entity = new FeCrmRefund();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmRefundPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        when(mapper.updateById(any(FeCrmRefundPO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("updateBatch：走注入 mapper 批量 updateById，返回真实影响行数；-2 按 1 计；null/空计 0 不触库")
    void updateBatch真实影响行数() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        verifyNoInteractions(mapper);

        FeCrmRefund e1 = new FeCrmRefund();
        e1.setId(1L);
        BatchResult noInfo = new BatchResult(null, null);
        noInfo.setUpdateCounts(new int[]{-2});
        when(mapper.updateById(anyList())).thenReturn(List.of(noInfo));
        assertThat(repository.updateBatch(List.of(e1))).isEqualTo(1);

        BatchResult mixed = new BatchResult(null, null);
        mixed.setUpdateCounts(new int[]{-2, 2});
        when(mapper.updateById(anyList())).thenReturn(List.of(mixed));
        assertThat(repository.updateBatch(List.of(e1))).isEqualTo(3);

        when(mapper.updateById(anyList())).thenReturn(null);
        assertThat(repository.updateBatch(List.of(e1))).isZero();
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmRefundPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
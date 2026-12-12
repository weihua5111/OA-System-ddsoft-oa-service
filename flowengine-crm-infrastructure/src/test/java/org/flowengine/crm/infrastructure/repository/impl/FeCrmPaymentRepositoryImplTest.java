package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmPayment;
import org.flowengine.crm.domain.query.PaymentQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmPaymentMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmPaymentPO;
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
 * {@link FeCrmPaymentRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：日期区间落 payment_date（财务主时间轴）、申请/审批时间区间直传、
 * 逾期订单集合 in 收窄、排除逾期集合时显式放行 order_id 为空的行（OR IS NULL）、
 * 置顶 is_top DESC 先于用户排序、updateTopFlag 只改一列。
 *
 * <p>updateBatch 走注入 mapper 批量 updateById，返回真实影响行数
 * （CrmBatchSupport 口径：SUCCESS_NO_INFO(-2) 按 1 计）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmPaymentRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmPaymentRepositoryImplTest {

    @Mock
    private FeCrmPaymentMapper mapper;

    @InjectMocks
    private FeCrmPaymentRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmPaymentPO.class);
    }

    private static FeCrmPaymentPO po(long id) {
        FeCrmPaymentPO po = new FeCrmPaymentPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmPaymentPO> lastPageWrapper(PaymentQuery query) {
        Page<FeCrmPaymentPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmPaymentPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmPaymentPO>> captor =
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
                .extracting(FeCrmPayment::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：payment_date 区间 + 申请/审批时间直传 + 期次/类型等值 + keyword 三列 OR + 置顶最先")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmPaymentPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(29L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        PaymentQuery query = new PaymentQuery();
        query.setCustomerId(3L);
        query.setOrderId(5L);
        query.setOrderIds(List.of(5L, 6L));
        query.setOwnerId(1001L);
        query.setStatus("approved");
        query.setMethod("bank");
        query.setDeptId(10L);
        query.setPeriod(1);
        query.setPaymentType("normal");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setApplyTimeStart(LocalDateTime.of(2026, 12, 1, 0, 0));
        query.setApplyTimeEnd(LocalDateTime.of(2026, 12, 12, 0, 0));
        query.setApproveTimeStart(LocalDateTime.of(2026, 12, 2, 0, 0));
        query.setApproveTimeEnd(LocalDateTime.of(2026, 12, 11, 0, 0));
        query.setKeyword("HK");

        PageResult<FeCrmPayment> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(29L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmPaymentPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("customer_id =").contains("order_id =")
                .contains("order_id IN").contains("owner_id =").contains("status =").contains("method =")
                .contains("dept_id =").contains("period =").contains("payment_type =")
                .contains("payment_date >=").contains("payment_date <=")
                .contains("apply_time >=").contains("apply_time <=")
                .contains("approve_time >=").contains("approve_time <=")
                .contains("AND (payment_no LIKE").contains("OR customer_name LIKE").contains("OR order_no LIKE")
                .contains("is_top DESC").contains("payment_date DESC").contains("id ASC");
        assertThat(sql.indexOf("is_top DESC")).isLessThan(sql.indexOf("payment_date DESC"));
    }

    @Test
    @DisplayName("逾期集合：overdueOrderIds 走 in；excludeOverdueOrderIds 显式放行 order_id 为空（OR IS NULL + NOT IN）")
    void 逾期集合口径() {
        PaymentQuery include = new PaymentQuery();
        include.setOverdueOrderIds(List.of(5L, 6L));
        LambdaQueryWrapper<FeCrmPaymentPO> includeWrapper = lastPageWrapper(include);
        assertThat(includeWrapper.getSqlSegment()).contains("order_id IN");
        assertThat(includeWrapper.getParamNameValuePairs().values()).contains(5L, 6L);

        PaymentQuery exclude = new PaymentQuery();
        exclude.setExcludeOverdueOrderIds(List.of(7L, 8L));
        LambdaQueryWrapper<FeCrmPaymentPO> excludeWrapper = lastPageWrapper(exclude);
        assertThat(excludeWrapper.getSqlSegment())
                .contains("AND (order_id IS NULL").contains("OR order_id NOT IN");
        assertThat(excludeWrapper.getParamNameValuePairs().values()).contains(7L, 8L);
    }

    @Test
    @DisplayName("分页与列表默认排序统一：均为 payment_date 倒序 + id 升序；列表带 LIMIT 1000")
    @SuppressWarnings("unchecked")
    void 分页与列表默认排序统一() {
        assertThat(lastPageWrapper(new PaymentQuery()).getSqlSegment())
                .contains("is_top DESC").contains("payment_date DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(new PaymentQuery());
        ArgumentCaptor<LambdaQueryWrapper<FeCrmPaymentPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("payment_date DESC").contains("id ASC").contains("LIMIT 1000")
                .doesNotContain("create_time DESC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmPaymentPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmPaymentPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("is_top DESC").contains("payment_date DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmPaymentPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("is_top DESC").contains("payment_date DESC").contains("id ASC").contains("LIMIT 1000");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；异常不吞")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmPaymentPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmPaymentPO.class).setId(88L);
            return 1;
        });
        FeCrmPayment entity = new FeCrmPayment();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmPaymentPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        when(mapper.updateById(any(FeCrmPaymentPO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("updateBatch：走注入 mapper 批量 updateById，返回真实影响行数；-2 按 1 计；null/空计 0 不触库")
    void updateBatch真实影响行数() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        verifyNoInteractions(mapper);

        FeCrmPayment e1 = new FeCrmPayment();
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
    @DisplayName("updateTopFlag：null/空计 0；只 set is_top + in ids + 软删；deleteById 逻辑删除拼装")
    @SuppressWarnings("unchecked")
    void updateTopFlag与逻辑删除() {
        assertThat(repository.updateTopFlag(null, "1")).isZero();
        assertThat(repository.updateTopFlag(List.of(), "1")).isZero();
        verifyNoInteractions(mapper);

        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(2);
        assertThat(repository.updateTopFlag(List.of(1L, 2L), "1")).isEqualTo(2);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmPaymentPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("is_top=").doesNotContain("del_flag=");
        assertThat(captor.getValue().getSqlSegment()).contains("id IN").contains("del_flag =");

        assertThat(repository.deleteById(7L)).isEqualTo(2);
    }
}
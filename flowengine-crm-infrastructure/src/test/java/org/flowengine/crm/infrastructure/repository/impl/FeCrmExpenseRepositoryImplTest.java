package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import org.flowengine.crm.domain.entity.FeCrmExpense;
import org.flowengine.crm.domain.query.ExpenseQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmExpenseMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmExpensePO;
import org.flowengine.domain.model.common.PageResult;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.MockedStatic;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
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
 * {@link FeCrmExpenseRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：日期区间落 expense_date、expenseName 专用 like 与 keyword 独立、
 * keyword 三列 OR、排序白名单。
 *
 * <p><b>现状锁定（只报不修）</b>：updateBatch 走静态 Db.updateBatchById，
 * 成功返回「入参条数」而不是实际影响行数。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmExpenseRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmExpenseRepositoryImplTest {

    @Mock
    private FeCrmExpenseMapper mapper;

    @InjectMocks
    private FeCrmExpenseRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmExpensePO.class);
    }

    private static FeCrmExpensePO po(long id) {
        FeCrmExpensePO po = new FeCrmExpensePO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmExpensePO> lastPageWrapper(ExpenseQuery query) {
        Page<FeCrmExpensePO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmExpensePO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmExpensePO>> captor =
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
                .extracting(FeCrmExpense::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：四 id 等值 + expense_date 区间直传 + expenseName 专用 like + keyword 三列 OR")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmExpensePO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(26L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        ExpenseQuery query = new ExpenseQuery();
        query.setCustomerId(3L);
        query.setOpportunityId(4L);
        query.setOrderId(5L);
        query.setOwnerId(1001L);
        query.setStatus("approved");
        query.setExpenseType("travel");
        query.setDeptId(10L);
        query.setExpenseName("打车");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setKeyword("FY");

        PageResult<FeCrmExpense> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(26L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmExpensePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("customer_id =").contains("opportunity_id =")
                .contains("order_id =").contains("owner_id =").contains("status =")
                .contains("expense_type =").contains("dept_id =").contains("expense_name LIKE")
                .contains("expense_date >=").contains("expense_date <=")
                .contains("AND (expense_no LIKE").contains("OR customer_name LIKE")
                .contains("OR opportunity_name LIKE");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 3L, 4L, 5L, 1001L, "approved", "travel", 10L, "%打车%",
                        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12), "%FY%");
    }

    @Test
    @DisplayName("分页与列表默认排序统一：均为 expense_date 倒序 + id 升序；列表带 LIMIT 1000")
    @SuppressWarnings("unchecked")
    void 分页与列表默认排序统一() {
        assertThat(lastPageWrapper(new ExpenseQuery()).getSqlSegment())
                .contains("expense_date DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(new ExpenseQuery());
        ArgumentCaptor<LambdaQueryWrapper<FeCrmExpensePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("expense_date DESC").contains("id ASC").contains("LIMIT 1000")
                .doesNotContain("create_time DESC");
    }

    @Test
    @DisplayName("排序白名单：amount desc 命中；白名单外回落 expense_date DESC")
    void 排序白名单口径() {
        ExpenseQuery sorted = new ExpenseQuery();
        sorted.setOrderBy("amount");
        sorted.setOrderDirection("desc");
        assertThat(lastPageWrapper(sorted).getSqlSegment())
                .contains("amount DESC").contains("id ASC").doesNotContain("expense_date DESC");

        ExpenseQuery illegal = new ExpenseQuery();
        illegal.setOrderBy("hack");
        assertThat(lastPageWrapper(illegal).getSqlSegment())
                .contains("expense_date DESC").contains("id ASC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmExpensePO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmExpensePO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("expense_date DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmExpensePO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("expense_date DESC").contains("id ASC").contains("LIMIT 1000");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；异常不吞")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmExpensePO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmExpensePO.class).setId(88L);
            return 1;
        });
        FeCrmExpense entity = new FeCrmExpense();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmExpensePO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        when(mapper.updateById(any(FeCrmExpensePO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("现状锁定：updateBatch 走静态 Db —— 成功返回入参条数（非影响行数），失败返回 0，null/空不触 Db")
    void updateBatch静态Db口径() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        verifyNoInteractions(mapper);

        FeCrmExpense e1 = new FeCrmExpense();
        e1.setId(1L);
        FeCrmExpense e2 = new FeCrmExpense();
        e2.setId(2L);
        try (MockedStatic<Db> db = Mockito.mockStatic(Db.class)) {
            db.when(() -> Db.updateBatchById(anyList())).thenReturn(true);
            assertThat(repository.updateBatch(List.of(e1, e2))).isEqualTo(2);
            db.when(() -> Db.updateBatchById(anyList())).thenReturn(false);
            assertThat(repository.updateBatch(List.of(e1, e2))).isZero();
        }
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmExpensePO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
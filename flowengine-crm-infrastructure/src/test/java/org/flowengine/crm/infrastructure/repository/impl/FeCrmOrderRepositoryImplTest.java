package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmOrder;
import org.flowengine.crm.domain.query.OrderQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmOrderMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmOrderPO;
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
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmOrderRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：签单日期（order_date 直传 LocalDate）与创建时间（createTimeStart/End
 * 补 00:00 / 23:59:59）两轴分离、三状态等值、keyword 三列 OR、置顶先于用户排序、
 * LIMIT 200、updateBatch 求和、updateTopFlag 单列。
 *
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmOrderRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmOrderRepositoryImplTest {

    @Mock
    private FeCrmOrderMapper mapper;

    @InjectMocks
    private FeCrmOrderRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmOrderPO.class);
    }

    private static FeCrmOrderPO po(long id) {
        FeCrmOrderPO po = new FeCrmOrderPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmOrderPO> lastPageWrapper(OrderQuery query) {
        Page<FeCrmOrderPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmOrderPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmOrderPO>> captor =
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
                .extracting(FeCrmOrder::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：签单日期直传 + 创建时间补 23:59:59 + 三状态等值 + keyword 三列 OR + 置顶最先")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmOrderPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(38L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        OrderQuery query = new OrderQuery();
        query.setOwnerId(1001L);
        query.setDeptId(10L);
        query.setCustomerId(3L);
        query.setOpportunityId(4L);
        query.setOrderStatus("approved");
        query.setPayStatus("paid");
        query.setDeliveryStatus("delivered");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setCreateTimeStart(LocalDate.of(2026, 11, 1));
        query.setCreateTimeEnd(LocalDate.of(2026, 11, 30));
        query.setKeyword("DD");

        PageResult<FeCrmOrder> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(38L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmOrderPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("owner_id =").contains("dept_id =")
                .contains("customer_id =").contains("opportunity_id =")
                .contains("order_status =").contains("pay_status =").contains("delivery_status =")
                .contains("order_date >=").contains("order_date <=")
                .contains("create_time >=").contains("create_time <=")
                .contains("AND (order_no LIKE").contains("OR order_name LIKE").contains("OR customer_name LIKE")
                .contains("is_top DESC").contains("create_time DESC").contains("id ASC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 1001L, 10L, 3L, 4L, "approved", "paid", "delivered",
                        LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 12),
                        LocalDate.of(2026, 11, 1).atStartOfDay(),
                        LocalDate.of(2026, 11, 30).atTime(23, 59, 59), "%DD%");
    }

    @Test
    @DisplayName("排序白名单：orderDate desc 命中；白名单外回落 create_time DESC")
    void 排序白名单口径() {
        OrderQuery sorted = new OrderQuery();
        sorted.setOrderBy("orderDate");
        sorted.setOrderDirection("desc");
        assertThat(lastPageWrapper(sorted).getSqlSegment())
                .contains("order_date DESC").contains("id ASC").doesNotContain("create_time DESC");

        OrderQuery illegal = new OrderQuery();
        illegal.setOrderBy("hack");
        assertThat(lastPageWrapper(illegal).getSqlSegment())
                .contains("is_top DESC").contains("create_time DESC").contains("id ASC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmOrderPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmOrderPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("is_top DESC").contains("create_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmOrderPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("is_top DESC").contains("create_time DESC").contains("id ASC").contains("LIMIT 200");
    }

    @Test
    @DisplayName("selectList：LIMIT 200（订单口径）；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限200() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(new OrderQuery())).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmOrderPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 200");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(new OrderQuery()))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；updateBatch 求和（null 计 0）")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmOrderPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmOrderPO.class).setId(88L);
            return 1;
        });
        FeCrmOrder entity = new FeCrmOrder();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmOrderPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        BatchResult withCounts = new BatchResult(null, null);
        withCounts.setUpdateCounts(new int[]{1, 2});
        BatchResult nullCounts = new BatchResult(null, null);
        when(mapper.updateById(anyList())).thenReturn(List.of(withCounts, nullCounts));
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(3);

        BatchResult noInfo = new BatchResult(null, null);
        noInfo.setUpdateCounts(new int[]{-2, 2, -2});
        when(mapper.updateById(anyList())).thenReturn(List.of(noInfo));
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(4);
    }

    @Test
    @DisplayName("updateTopFlag：只 set is_top + in + 软删；deleteById 逻辑删除拼装")
    @SuppressWarnings("unchecked")
    void 置顶与逻辑删除() {
        assertThat(repository.updateTopFlag(null, "1")).isZero();
        assertThat(repository.updateTopFlag(List.of(), "1")).isZero();
        verifyNoInteractions(mapper);

        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(2);
        assertThat(repository.updateTopFlag(List.of(1L, 2L), "1")).isEqualTo(2);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmOrderPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("is_top=").doesNotContain("del_flag=");
        assertThat(captor.getValue().getSqlSegment()).contains("id IN").contains("del_flag =");

        assertThat(repository.deleteById(7L)).isEqualTo(2);
    }
}
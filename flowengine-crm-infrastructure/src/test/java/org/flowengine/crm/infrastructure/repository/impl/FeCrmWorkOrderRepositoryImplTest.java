package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmWorkOrder;
import org.flowengine.crm.domain.query.WorkOrderQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkOrderMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkOrderPO;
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
 * {@link FeCrmWorkOrderRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：visibleToId 数据范围（creator OR handler 括号包住）与 handlerId 显式筛选分离、
 * create_time 区间次日开区间、排序白名单（默认 create_time DESC + id ASC）、
 * selectList LIMIT 200 兜底、deleteById null 计 0、updateBatch 布尔口径。
 *
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmWorkOrderRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmWorkOrderRepositoryImplTest {

    @Mock
    private FeCrmWorkOrderMapper mapper;

    @InjectMocks
    private FeCrmWorkOrderRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmWorkOrderPO.class);
    }

    private static FeCrmWorkOrderPO po(long id) {
        FeCrmWorkOrderPO po = new FeCrmWorkOrderPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmWorkOrderPO> lastPageWrapper(WorkOrderQuery query) {
        Page<FeCrmWorkOrderPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmWorkOrderPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmWorkOrderPO>> captor =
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
                .extracting(FeCrmWorkOrder::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：visibleToId 走 creator OR handler 括号；handlerId 显式等值独立；时间区间次日开区间")
    @SuppressWarnings("unchecked")
    void selectPage数据范围与显式筛选() {
        Page<FeCrmWorkOrderPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(18L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        WorkOrderQuery query = new WorkOrderQuery();
        query.setStatus("processing");
        query.setOrderType("consult");
        query.setPriority("high");
        query.setCustomerId(3L);
        query.setCreatorId(1002L);
        query.setDeptId(10L);
        query.setVisibleToId(1001L);
        query.setHandlerId(1003L);
        query.setKeyword("工单");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));

        PageResult<FeCrmWorkOrder> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(18L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmWorkOrderPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("status =").contains("order_type =")
                .contains("priority =").contains("customer_id =").contains("creator_id =").contains("dept_id =")
                .contains("AND (creator_id =").contains("OR handler_id =")
                .contains("handler_id =")
                .contains("AND (title LIKE").contains("OR order_no LIKE")
                .contains("create_time >=").contains("create_time <")
                .contains("create_time DESC").contains("id ASC");
        assertThat(sql).doesNotContain("create_time <=");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "processing", "consult", "high", 3L, 1002L, 10L, 1001L, 1003L, "%工单%",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDate.of(2026, 12, 13).atStartOfDay());
    }

    @Test
    @DisplayName("排序白名单：finishTime desc 命中；白名单外回落 create_time DESC + id ASC")
    void 排序白名单口径() {
        WorkOrderQuery sorted = new WorkOrderQuery();
        sorted.setOrderBy("finishTime");
        sorted.setOrderDirection("desc");
        assertThat(lastPageWrapper(sorted).getSqlSegment())
                .contains("finish_time DESC").contains("id ASC").doesNotContain("create_time DESC");

        WorkOrderQuery illegal = new WorkOrderQuery();
        illegal.setOrderBy("hack");
        assertThat(lastPageWrapper(illegal).getSqlSegment())
                .contains("create_time DESC").contains("id ASC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmWorkOrderPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmWorkOrderPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("create_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmWorkOrderPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("create_time DESC").contains("id ASC").contains("LIMIT 200");
    }

    @Test
    @DisplayName("selectList：LIMIT 200 兜底；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限兜底() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(new WorkOrderQuery())).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmWorkOrderPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 200")
                .contains("create_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(new WorkOrderQuery()))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；updateBatch 布尔口径（成功返回条数，失败 0）")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmWorkOrderPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmWorkOrderPO.class).setId(88L);
            return 1;
        });
        FeCrmWorkOrder entity = new FeCrmWorkOrder();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmWorkOrderPO.class))).thenReturn(2);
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
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmWorkOrderPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
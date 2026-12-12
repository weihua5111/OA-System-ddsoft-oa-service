package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmCustomerOwnership;
import org.flowengine.crm.domain.query.CustomerOwnershipQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmCustomerOwnershipMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCustomerOwnershipPO;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmCustomerOwnershipRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：流水只增不改（无 update/delete 入口）、insert null 返回 null、
 * 列表 LIMIT 500、operate_time DESC + id DESC 双倒序、可选条件按 null/空白跳过。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmCustomerOwnershipRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmCustomerOwnershipRepositoryImplTest {

    @Mock
    private FeCrmCustomerOwnershipMapper mapper;

    @InjectMocks
    private FeCrmCustomerOwnershipRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmCustomerOwnershipPO.class);
    }

    @Test
    @DisplayName("insert：null 实体返回 null 不触库；正常插入回填 id")
    void insert空参与回填() {
        assertThat(repository.insert(null)).isNull();
        verifyNoInteractions(mapper);

        when(mapper.insert(any(FeCrmCustomerOwnershipPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmCustomerOwnershipPO.class).setId(66L);
            return 1;
        });
        FeCrmCustomerOwnership entity = new FeCrmCustomerOwnership();
        entity.setCustomerId(3L);
        assertThat(repository.insert(entity)).isEqualTo(66L);
        assertThat(entity.getId()).isEqualTo(66L);
        ArgumentCaptor<FeCrmCustomerOwnershipPO> captor = ArgumentCaptor.forClass(FeCrmCustomerOwnershipPO.class);
        verify(mapper).insert(captor.capture());
        assertThat(captor.getValue().getCustomerId()).isEqualTo(3L);
    }

    @Test
    @DisplayName("selectPage：全条件拼装（customer_id/action_type/时间区间）+ 双倒序 + 分页透传")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        FeCrmCustomerOwnershipPO po = new FeCrmCustomerOwnershipPO();
        po.setId(1L);
        Page<FeCrmCustomerOwnershipPO> page = new Page<>(3, 15);
        page.setRecords(List.of(po));
        page.setTotal(99L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 12, 23, 59);
        CustomerOwnershipQuery query = new CustomerOwnershipQuery();
        query.setCustomerId(3L);
        query.setActionType("transfer");
        query.setTimeStart(start);
        query.setTimeEnd(end);

        PageResult<FeCrmCustomerOwnership> result = repository.selectPage(3, 15, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(99L);
        assertThat(result.getPageNum()).isEqualTo(3);
        assertThat(result.getPageSize()).isEqualTo(15);

        ArgumentCaptor<Page<FeCrmCustomerOwnershipPO>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerOwnershipPO>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(3);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(15);
        String sql = wrapperCaptor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("customer_id =").contains("action_type =")
                .contains("operate_time >=").contains("operate_time <=")
                .contains("operate_time DESC").contains("id DESC");
        assertThat(wrapperCaptor.getValue().getParamNameValuePairs().values())
                .contains("0", 3L, "transfer", start, end);
    }

    @Test
    @DisplayName("selectPage：query 为 null 只保留软删 + 双倒序；空白 actionType 不追加")
    @SuppressWarnings("unchecked")
    void selectPage空query() {
        Page<FeCrmCustomerOwnershipPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        CustomerOwnershipQuery query = new CustomerOwnershipQuery();
        query.setActionType("  ");
        repository.selectPage(1, 20, query);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerOwnershipPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("customer_id =").doesNotContain("action_type =")
                .contains("operate_time DESC").contains("id DESC");
    }

    @Test
    @DisplayName("selectList：同一份条件 + LIMIT 500 兜底；null query 走默认排序")
    @SuppressWarnings("unchecked")
    void selectList上限500() {
        FeCrmCustomerOwnershipPO po = new FeCrmCustomerOwnershipPO();
        po.setId(2L);
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po));

        List<FeCrmCustomerOwnership> rows = repository.selectList(null);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getId()).isEqualTo(2L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCustomerOwnershipPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").contains("operate_time DESC").contains("id DESC")
                .contains("LIMIT 500");
    }

    @Test
    @DisplayName("异常原样上抛：Mapper 抛错不吞不降级")
    void 异常不吞() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }
}
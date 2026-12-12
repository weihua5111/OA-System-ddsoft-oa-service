package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmApproval;
import org.flowengine.crm.domain.query.ApprovalQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmApprovalMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmApprovalPO;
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

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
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
 * {@link FeCrmApprovalRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：申请/审批双时间区间各落各列（end 补 LocalTime.MAX）、
 * 办公申请单筛选位「等值位 eq / 文本位 like」、keyword 双列 OR、
 * 排序白名单（默认 apply_time DESC + id ASC）、LIMIT 200、updateBatch 求和。
 *
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmApprovalRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmApprovalRepositoryImplTest {

    @Mock
    private FeCrmApprovalMapper mapper;

    @InjectMocks
    private FeCrmApprovalRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmApprovalPO.class);
    }

    private static FeCrmApprovalPO po(long id) {
        FeCrmApprovalPO po = new FeCrmApprovalPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmApprovalPO> lastPageWrapper(ApprovalQuery query) {
        Page<FeCrmApprovalPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmApprovalPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmApprovalPO>> captor =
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
                .extracting(FeCrmApproval::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：双时间区间各落各列 + 办公筛选位 eq/like 口径 + keyword 双列 OR + 默认 apply_time 倒序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmApprovalPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(35L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        ApprovalQuery query = new ApprovalQuery();
        query.setDeptId(10L);
        query.setBizId(3L);
        query.setApplicantId(1001L);
        query.setCurrentApproverId(1002L);
        query.setBizType("order");
        query.setStatus("approving");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setApproveDateStart(LocalDate.of(2026, 12, 2));
        query.setApproveDateEnd(LocalDate.of(2026, 12, 11));
        query.setKeyword("SP");
        query.setLeaveType("年假");
        query.setLeaveDays(new BigDecimal("1.5"));
        query.setLeaveReason("回家");
        query.setTravelDays(new BigDecimal("2"));
        query.setTravelReason("出差");
        query.setLoanType("备用金");
        query.setUrgency("high");
        query.setInstructContent("尽快");
        query.setVisitCustomer("客户A");

        PageResult<FeCrmApproval> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(35L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmApprovalPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("dept_id =").contains("biz_id =")
                .contains("applicant_id =").contains("current_approver_id =")
                .contains("biz_type =").contains("status =")
                .contains("apply_time >=").contains("apply_time <=")
                .contains("approve_time >=").contains("approve_time <=")
                .contains("AND (serial_no LIKE").contains("OR biz_name LIKE")
                .contains("leave_type =").contains("leave_days =").contains("leave_reason LIKE")
                .contains("travel_days =").contains("travel_reason LIKE")
                .contains("loan_type =").contains("urgency =")
                .contains("instruct_content LIKE").contains("visit_customer LIKE")
                .contains("apply_time DESC").contains("id ASC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 10L, 3L, 1001L, 1002L, "order", "approving",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDateTime.of(LocalDate.of(2026, 12, 12), LocalTime.MAX),
                        LocalDate.of(2026, 12, 2).atStartOfDay(),
                        LocalDateTime.of(LocalDate.of(2026, 12, 11), LocalTime.MAX),
                        "%SP%", "年假", new BigDecimal("1.5"), "%回家%",
                        new BigDecimal("2"), "%出差%", "备用金", "high", "%尽快%", "%客户A%");
    }

    @Test
    @DisplayName("排序白名单：bizAmount desc 命中；白名单外回落 apply_time DESC + id ASC")
    void 排序白名单口径() {
        ApprovalQuery sorted = new ApprovalQuery();
        sorted.setOrderBy("bizAmount");
        sorted.setOrderDirection("desc");
        assertThat(lastPageWrapper(sorted).getSqlSegment())
                .contains("biz_amount DESC").contains("id ASC").doesNotContain("apply_time DESC");

        ApprovalQuery illegal = new ApprovalQuery();
        illegal.setOrderBy("hack");
        assertThat(lastPageWrapper(illegal).getSqlSegment())
                .contains("apply_time DESC").contains("id ASC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmApprovalPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmApprovalPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("apply_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmApprovalPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("apply_time DESC").contains("id ASC").contains("LIMIT 200");
    }

    @Test
    @DisplayName("selectList：LIMIT 200（审批单口径与其它列表的 1000 不同）")
    @SuppressWarnings("unchecked")
    void selectList上限200() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(new ApprovalQuery())).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmApprovalPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 200");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；updateBatch 求和（null 计 0）；异常不吞")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmApprovalPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmApprovalPO.class).setId(88L);
            return 1;
        });
        FeCrmApproval entity = new FeCrmApproval();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmApprovalPO.class))).thenReturn(2);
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

        when(mapper.updateById(any(FeCrmApprovalPO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmApprovalPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
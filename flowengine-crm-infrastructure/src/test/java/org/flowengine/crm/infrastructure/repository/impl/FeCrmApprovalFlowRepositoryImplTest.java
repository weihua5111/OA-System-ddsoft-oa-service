package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.flowengine.crm.domain.entity.FeCrmApprovalFlow;
import org.flowengine.crm.domain.query.ApprovalFlowQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmApprovalFlowMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmApprovalFlowPO;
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
 * {@link FeCrmApprovalFlowRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：步序取「最大 step_no + 1」而不是 count、审批级只数四种动作、
 * 轨迹三键升序 + LIMIT 500、null 入参兜底为 1、异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmApprovalFlowRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmApprovalFlowRepositoryImplTest {

    @Mock
    private FeCrmApprovalFlowMapper mapper;

    @InjectMocks
    private FeCrmApprovalFlowRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmApprovalFlowPO.class);
    }

    @Test
    @DisplayName("insert：转 PO 委托并回填 id")
    void insert回填id() {
        when(mapper.insert(any(FeCrmApprovalFlowPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmApprovalFlowPO.class).setId(33L);
            return 1;
        });
        FeCrmApprovalFlow entity = new FeCrmApprovalFlow();
        entity.setBizType("order");
        entity.setBizId(3L);
        assertThat(repository.insert(entity)).isEqualTo(33L);
        assertThat(entity.getId()).isEqualTo(33L);
        ArgumentCaptor<FeCrmApprovalFlowPO> captor = ArgumentCaptor.forClass(FeCrmApprovalFlowPO.class);
        verify(mapper).insert(captor.capture());
        assertThat(captor.getValue().getBizType()).isEqualTo("order");
        assertThat(captor.getValue().getBizId()).isEqualTo(3L);
    }

    @Test
    @DisplayName("selectList：全条件 + step_no/operate_time/id 三升序 + LIMIT 500")
    @SuppressWarnings("unchecked")
    void selectList全条件与排序() {
        FeCrmApprovalFlowPO po = new FeCrmApprovalFlowPO();
        po.setId(1L);
        po.setStepNo(2);
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po));

        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 12, 0, 0);
        ApprovalFlowQuery query = new ApprovalFlowQuery();
        query.setApprovalId(5L);
        query.setBizId(3L);
        query.setBizType("order");
        query.setAction("approve");
        query.setTimeStart(start);
        query.setTimeEnd(end);

        List<FeCrmApprovalFlow> rows = repository.selectList(query);

        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getStepNo()).isEqualTo(2);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmApprovalFlowPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("approval_id =").contains("biz_id =")
                .contains("biz_type =").contains("action =")
                .contains("operate_time >=").contains("operate_time <=")
                .contains("step_no ASC").contains("operate_time ASC").contains("id ASC")
                .contains("LIMIT 500");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 5L, 3L, "order", "approve", start, end);
    }

    @Test
    @DisplayName("selectList：null query 只保留软删 + 三升序 + LIMIT 500")
    @SuppressWarnings("unchecked")
    void selectList空query() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmApprovalFlowPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("approval_id =")
                .contains("step_no ASC").contains("LIMIT 500");
    }

    @Test
    @DisplayName("nextStepNo：null 入参兜底 1 不触库；无记录/stepNo 为 null 兜底 1")
    void nextStepNo兜底口径() {
        assertThat(repository.nextStepNo(null, 3L)).isEqualTo(1);
        assertThat(repository.nextStepNo("order", null)).isEqualTo(1);
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(null);
        assertThat(repository.nextStepNo("order", 3L)).isEqualTo(1);

        FeCrmApprovalFlowPO po = new FeCrmApprovalFlowPO();
        po.setStepNo(null);
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po);
        assertThat(repository.nextStepNo("order", 3L)).isEqualTo(1);
    }

    @Test
    @DisplayName("nextStepNo：取最大 step_no 倒序一行 + 1（不是 count），软删过滤")
    @SuppressWarnings("unchecked")
    void nextStepNo最大值加一() {
        FeCrmApprovalFlowPO po = new FeCrmApprovalFlowPO();
        po.setStepNo(4);
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po);

        assertThat(repository.nextStepNo("order", 3L)).isEqualTo(5);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmApprovalFlowPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").contains("biz_type =").contains("biz_id =")
                .contains("step_no DESC").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("0", "order", 3L);
    }

    @Test
    @DisplayName("nextApprovalLevel：null 兜底 1；只数 approve/reject/return/transfer 四动作 + 1")
    @SuppressWarnings("unchecked")
    void nextApprovalLevel动作白名单() {
        assertThat(repository.nextApprovalLevel(null)).isEqualTo(1);
        verifyNoInteractions(mapper);

        when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenReturn(3L);
        assertThat(repository.nextApprovalLevel(5L)).isEqualTo(4);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmApprovalFlowPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectCount(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").contains("approval_id =").contains("action IN");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 5L, "approve", "reject", "return", "transfer");
    }

    @Test
    @DisplayName("异常原样上抛：selectCount 抛错不吞不降级")
    void 异常不吞() {
        when(mapper.selectCount(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.nextApprovalLevel(5L))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }
}
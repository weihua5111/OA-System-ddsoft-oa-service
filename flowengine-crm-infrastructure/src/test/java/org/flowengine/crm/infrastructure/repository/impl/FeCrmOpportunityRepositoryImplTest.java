package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmOpportunity;
import org.flowengine.crm.domain.query.OpportunityQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmOpportunityMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmOpportunityPO;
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
 * {@link FeCrmOpportunityRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：获取日期落 create_time 而预计签单落 expected_close_date（两轴不混用）、
 * 金额/赢率/最后跟进/下次跟进四组区间、keyword 三列 OR、置顶先于用户排序、
 * LIMIT 200、updateBatch 求和（null 计 0）、updateTopFlag 单列。
 *
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmOpportunityRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmOpportunityRepositoryImplTest {

    @Mock
    private FeCrmOpportunityMapper mapper;

    @InjectMocks
    private FeCrmOpportunityRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmOpportunityPO.class);
    }

    private static FeCrmOpportunityPO po(long id) {
        FeCrmOpportunityPO po = new FeCrmOpportunityPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmOpportunityPO> lastPageWrapper(OpportunityQuery query) {
        Page<FeCrmOpportunityPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmOpportunityPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmOpportunityPO>> captor =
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
                .extracting(FeCrmOpportunity::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：双日期轴 + 四组区间 + 来源/分类/类型等值 + keyword 三列 OR + 置顶最先")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmOpportunityPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(36L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        OpportunityQuery query = new OpportunityQuery();
        query.setOwnerId(1001L);
        query.setDeptId(10L);
        query.setCustomerId(3L);
        query.setStage("negotiation");
        query.setStatus("active");
        query.setSource("web");
        query.setCategory("new");
        query.setOppType("normal");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setExpectedCloseStart(LocalDate.of(2026, 12, 20));
        query.setExpectedCloseEnd(LocalDate.of(2026, 12, 31));
        query.setAmountMin(new BigDecimal("100"));
        query.setAmountMax(new BigDecimal("999"));
        query.setProbabilityMin(10);
        query.setProbabilityMax(90);
        query.setLastFollowupStart(LocalDateTime.of(2026, 12, 1, 0, 0));
        query.setLastFollowupEnd(LocalDateTime.of(2026, 12, 12, 0, 0));
        query.setNextFollowupStart(LocalDateTime.of(2026, 12, 13, 0, 0));
        query.setNextFollowupEnd(LocalDateTime.of(2026, 12, 20, 0, 0));
        query.setKeyword("商机");

        PageResult<FeCrmOpportunity> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(36L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmOpportunityPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("owner_id =").contains("dept_id =")
                .contains("customer_id =").contains("stage =").contains("status =")
                .contains("source =").contains("category =").contains("opp_type =")
                .contains("create_time >=").contains("create_time <=")
                .contains("expected_close_date >=").contains("expected_close_date <=")
                .contains("amount >=").contains("amount <=")
                .contains("probability >=").contains("probability <=")
                .contains("last_followup_time >=").contains("last_followup_time <=")
                .contains("next_followup_time >=").contains("next_followup_time <=")
                .contains("AND (opp_no LIKE").contains("OR opp_name LIKE").contains("OR customer_name LIKE")
                .contains("is_top DESC").contains("create_time DESC").contains("id ASC");
        assertThat(sql.indexOf("is_top DESC")).isLessThan(sql.indexOf("create_time DESC"));
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 1001L, 10L, 3L, "negotiation", "active", "web", "new", "normal",
                        new BigDecimal("100"), new BigDecimal("999"), 10, 90, "%商机%");
    }

    @Test
    @DisplayName("排序白名单：expectedCloseDate asc 命中；白名单外回落 create_time DESC")
    void 排序白名单口径() {
        OpportunityQuery sorted = new OpportunityQuery();
        sorted.setOrderBy("expectedCloseDate");
        sorted.setOrderDirection("asc");
        assertThat(lastPageWrapper(sorted).getSqlSegment())
                .contains("expected_close_date ASC").contains("id ASC")
                .doesNotContain("create_time DESC");

        OpportunityQuery illegal = new OpportunityQuery();
        illegal.setOrderBy("hack");
        assertThat(lastPageWrapper(illegal).getSqlSegment())
                .contains("is_top DESC").contains("create_time DESC").contains("id ASC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmOpportunityPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmOpportunityPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("is_top DESC").contains("create_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmOpportunityPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("is_top DESC").contains("create_time DESC").contains("id ASC").contains("LIMIT 200");
    }

    @Test
    @DisplayName("selectList：LIMIT 200（商机口径）；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限200() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(new OpportunityQuery())).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmOpportunityPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 200");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(new OpportunityQuery()))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；updateBatch 求和（null 计 0）")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmOpportunityPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmOpportunityPO.class).setId(88L);
            return 1;
        });
        FeCrmOpportunity entity = new FeCrmOpportunity();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmOpportunityPO.class))).thenReturn(2);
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
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmOpportunityPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("is_top=").doesNotContain("del_flag=");
        assertThat(captor.getValue().getSqlSegment()).contains("id IN").contains("del_flag =");

        assertThat(repository.deleteById(7L)).isEqualTo(2);
    }
}
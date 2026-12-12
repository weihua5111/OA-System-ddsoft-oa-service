package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmReimbursement;
import org.flowengine.crm.domain.query.ReimbursementQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmReimbursementMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmReimbursementPO;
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
 * {@link FeCrmReimbursementRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：apply_time 是 timestamp，dateEnd 用「次日 00:00 开区间 lt」而不是 23:59:59
 * （防毫秒精度漏单）、keyword 双列 OR。
 *
 * <p>updateBatch 走注入 mapper 批量 updateById，返回真实影响行数
 * （CrmBatchSupport 口径：SUCCESS_NO_INFO(-2) 按 1 计）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmReimbursementRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmReimbursementRepositoryImplTest {

    @Mock
    private FeCrmReimbursementMapper mapper;

    @InjectMocks
    private FeCrmReimbursementRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmReimbursementPO.class);
    }

    private static FeCrmReimbursementPO po(long id) {
        FeCrmReimbursementPO po = new FeCrmReimbursementPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmReimbursementPO> lastPageWrapper(ReimbursementQuery query) {
        Page<FeCrmReimbursementPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmReimbursementPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmReimbursementPO>> captor =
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
                .extracting(FeCrmReimbursement::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：dateEnd 次日开区间 lt（不是 le 23:59:59）+ keyword 双列 OR + 分页透传")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmReimbursementPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(20L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        ReimbursementQuery query = new ReimbursementQuery();
        query.setApplicantId(1001L);
        query.setDeptId(10L);
        query.setStatus("approved");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setKeyword("BX");

        PageResult<FeCrmReimbursement> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(20L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmReimbursementPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("applicant_id =").contains("dept_id =")
                .contains("status =").contains("apply_time >=").contains("apply_time <")
                .contains("AND (reimbursement_no LIKE").contains("OR applicant_name LIKE");
        assertThat(sql).doesNotContain("apply_time <=");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 1001L, 10L, "approved",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDate.of(2026, 12, 13).atStartOfDay(), "%BX%");
    }

    @Test
    @DisplayName("分页与列表默认排序统一：均为 apply_time 倒序 + id 升序；列表带 LIMIT 1000")
    @SuppressWarnings("unchecked")
    void 分页与列表默认排序统一() {
        assertThat(lastPageWrapper(new ReimbursementQuery()).getSqlSegment())
                .contains("apply_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(new ReimbursementQuery());
        ArgumentCaptor<LambdaQueryWrapper<FeCrmReimbursementPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("apply_time DESC").contains("id ASC").contains("LIMIT 1000")
                .doesNotContain("create_time DESC");
    }

    @Test
    @DisplayName("排序白名单：amount desc 命中；白名单外回落 apply_time DESC")
    void 排序白名单口径() {
        ReimbursementQuery sorted = new ReimbursementQuery();
        sorted.setOrderBy("amount");
        sorted.setOrderDirection("desc");
        assertThat(lastPageWrapper(sorted).getSqlSegment())
                .contains("amount DESC").contains("id ASC").doesNotContain("apply_time DESC");

        ReimbursementQuery illegal = new ReimbursementQuery();
        illegal.setOrderBy("hack");
        assertThat(lastPageWrapper(illegal).getSqlSegment())
                .contains("apply_time DESC").contains("id ASC");
    }

    @Test
    @DisplayName("null query：selectPage/selectList 走默认条件与默认排序，不再抛 NPE")
    @SuppressWarnings("unchecked")
    void nullQuery走默认口径() {
        Page<FeCrmReimbursementPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmReimbursementPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("apply_time DESC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        repository.selectList(null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmReimbursementPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment())
                .contains("del_flag =").contains("apply_time DESC").contains("id ASC").contains("LIMIT 1000");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；异常不吞")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmReimbursementPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmReimbursementPO.class).setId(88L);
            return 1;
        });
        FeCrmReimbursement entity = new FeCrmReimbursement();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmReimbursementPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        when(mapper.updateById(any(FeCrmReimbursementPO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("updateBatch：走注入 mapper 批量 updateById，返回真实影响行数；-2 按 1 计；null/空计 0 不触库")
    void updateBatch真实影响行数() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        verifyNoInteractions(mapper);

        FeCrmReimbursement e1 = new FeCrmReimbursement();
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
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmReimbursementPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
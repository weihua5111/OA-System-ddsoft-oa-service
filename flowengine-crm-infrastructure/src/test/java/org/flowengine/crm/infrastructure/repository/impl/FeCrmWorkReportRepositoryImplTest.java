package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmWorkReport;
import org.flowengine.crm.domain.query.WorkReportQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmWorkReportMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmWorkReportPO;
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
 * {@link FeCrmWorkReportRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：ownerId 与 submitterId 同落 submitter_id 且 ownerId 优先、
 * recipientId「提交给我的」等值、excludeOwnerId「我下属的」ne、
 * submit_time 区间次日开区间 + 双倒序、selectList 无 LIMIT（现状）、
 * deleteById null 计 0、updateBatch 布尔口径。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmWorkReportRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmWorkReportRepositoryImplTest {

    @Mock
    private FeCrmWorkReportMapper mapper;

    @InjectMocks
    private FeCrmWorkReportRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmWorkReportPO.class);
    }

    private static FeCrmWorkReportPO po(long id) {
        FeCrmWorkReportPO po = new FeCrmWorkReportPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmWorkReportPO> lastPageWrapper(WorkReportQuery query) {
        Page<FeCrmWorkReportPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        return (LambdaQueryWrapper<FeCrmWorkReportPO>) mockingDetails(mapper).getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmWorkReportPO>> captor =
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
                .extracting(FeCrmWorkReport::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：status/type/dept 等值 + recipient 等值 + exclude ne + submit_time 区间次日开区间 + 双倒序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmWorkReportPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(16L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        WorkReportQuery query = new WorkReportQuery();
        query.setStatus("submitted");
        query.setReportType("weekly");
        query.setDeptId(10L);
        query.setSubmitterId(1001L);
        query.setRecipientId(1002L);
        query.setExcludeOwnerId(1003L);
        query.setKeyword("周报");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));

        PageResult<FeCrmWorkReport> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(16L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmWorkReportPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("status =").contains("report_type =")
                .contains("dept_id =").contains("submitter_id =").contains("recipient_id =")
                .contains("submitter_id <>")
                .contains("AND (title LIKE").contains("OR report_no LIKE")
                .contains("submit_time >=").contains("submit_time <")
                .contains("submit_time DESC").contains("id DESC");
        assertThat(sql).doesNotContain("submit_time <=");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "submitted", "weekly", 10L, 1001L, 1002L, 1003L, "%周报%",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDate.of(2026, 12, 13).atStartOfDay());
    }

    @Test
    @DisplayName("ownerId 优先：与 submitterId 同传时只按 ownerId 落 submitter_id 一次")
    void ownerId优先口径() {
        WorkReportQuery query = new WorkReportQuery();
        query.setOwnerId(1001L);
        query.setSubmitterId(9999L);
        LambdaQueryWrapper<FeCrmWorkReportPO> wrapper = lastPageWrapper(query);
        // MP 的参数绑定是惰性的：必须先渲染 SQL 片段，paramNameValuePairs 才有值
        String sql = wrapper.getSqlSegment();
        assertThat(wrapper.getParamNameValuePairs().values()).contains(1001L).doesNotContain(9999L);
        assertThat(sql.indexOf("submitter_id =")).isEqualTo(sql.lastIndexOf("submitter_id ="));
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双倒序（本仓储容忍 null query）")
    void selectPage空query() {
        assertThat(lastPageWrapper(null).getSqlSegment())
                .contains("del_flag =").doesNotContain("status =").doesNotContain("LIKE")
                .contains("submit_time DESC").contains("id DESC");
    }

    @Test
    @DisplayName("现状锁定：selectList 无 LIMIT 兜底；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList无上限现状() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmWorkReportPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).doesNotContain("LIMIT")
                .contains("submit_time DESC").contains("id DESC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；updateBatch 布尔口径（成功返回条数，失败 0）")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmWorkReportPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmWorkReportPO.class).setId(88L);
            return 1;
        });
        FeCrmWorkReport entity = new FeCrmWorkReport();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmWorkReportPO.class))).thenReturn(2);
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
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmWorkReportPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
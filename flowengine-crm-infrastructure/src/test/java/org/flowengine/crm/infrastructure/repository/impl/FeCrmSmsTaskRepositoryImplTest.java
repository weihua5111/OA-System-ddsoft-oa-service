package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmSmsTask;
import org.flowengine.crm.domain.query.SmsTaskQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmSmsTaskMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmSmsTaskPO;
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
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmSmsTaskRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：审核状态四值翻译（与邮件群发同口径）、日期区间落 create_time
 * 且 dateEnd 次日开区间、keyword 双列 OR、create_time DESC + id DESC、
 * LIMIT 1000、updateBatch 求和、逻辑删除拼装。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmSmsTaskRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmSmsTaskRepositoryImplTest {

    @Mock
    private FeCrmSmsTaskMapper mapper;

    @InjectMocks
    private FeCrmSmsTaskRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmSmsTaskPO.class);
    }

    private static FeCrmSmsTaskPO po(long id) {
        FeCrmSmsTaskPO po = new FeCrmSmsTaskPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @SuppressWarnings("unchecked")
    private LambdaQueryWrapper<FeCrmSmsTaskPO> capturePageWrapper(SmsTaskQuery query) {
        Page<FeCrmSmsTaskPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, query);
        // 直接取最后一次 selectPage 调用的实参，避免跨多次 verify 的 captor 累积歧义
        return (LambdaQueryWrapper<FeCrmSmsTaskPO>) org.mockito.Mockito.mockingDetails(mapper)
                .getInvocations().stream()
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsTaskPO>> captor =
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
                .extracting(FeCrmSmsTask::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：等值条件 + dateEnd 次日开区间 + keyword 双列 OR + 双倒序 + 分页透传")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmSmsTaskPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(17L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        SmsTaskQuery query = new SmsTaskQuery();
        query.setStatus("sent");
        query.setCreatorId(1001L);
        query.setDeptId(10L);
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setKeyword("促销");

        PageResult<FeCrmSmsTask> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(17L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsTaskPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("status =").contains("creator_id =")
                .contains("dept_id =").contains("create_time >=").contains("create_time <")
                .contains("AND (task_no LIKE").contains("OR task_name LIKE")
                .contains("create_time DESC").contains("id DESC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "sent", 1001L, 10L,
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDate.of(2026, 12, 13).atStartOfDay(), "%促销%");
    }

    @Test
    @DisplayName("auditStatus 四值翻译：all 排除 draft / pending 等值 / approved 双态 in / rejected 等值 / 未知不追加")
    void auditStatus翻译口径() {
        SmsTaskQuery all = new SmsTaskQuery();
        all.setAuditStatus("all");
        LambdaQueryWrapper<FeCrmSmsTaskPO> allWrapper = capturePageWrapper(all);
        assertThat(allWrapper.getSqlSegment()).contains("status <>");
        assertThat(allWrapper.getParamNameValuePairs().values()).contains("draft");

        SmsTaskQuery pending = new SmsTaskQuery();
        pending.setAuditStatus("pending");
        LambdaQueryWrapper<FeCrmSmsTaskPO> pendingWrapper = capturePageWrapper(pending);
        assertThat(pendingWrapper.getSqlSegment()).contains("status =");
        assertThat(pendingWrapper.getParamNameValuePairs().values()).contains("pending_audit");

        SmsTaskQuery approved = new SmsTaskQuery();
        approved.setAuditStatus("approved");
        LambdaQueryWrapper<FeCrmSmsTaskPO> approvedWrapper = capturePageWrapper(approved);
        assertThat(approvedWrapper.getSqlSegment()).contains("status IN");
        assertThat(approvedWrapper.getParamNameValuePairs().values()).contains("pending_send", "sent");

        SmsTaskQuery rejected = new SmsTaskQuery();
        rejected.setAuditStatus("rejected");
        LambdaQueryWrapper<FeCrmSmsTaskPO> rejectedWrapper = capturePageWrapper(rejected);
        // MP 的参数绑定是惰性的：必须先渲染 SQL 片段，paramNameValuePairs 才有值
        assertThat(rejectedWrapper.getSqlSegment()).contains("status =");
        assertThat(rejectedWrapper.getParamNameValuePairs().values()).contains("audit_failed");

        SmsTaskQuery unknown = new SmsTaskQuery();
        unknown.setAuditStatus("unknown");
        assertThat(capturePageWrapper(unknown).getSqlSegment())
                .doesNotContain("status =").doesNotContain("status <>").doesNotContain("status IN");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双倒序")
    void selectPage空query() {
        assertThat(capturePageWrapper(null).getSqlSegment())
                .contains("del_flag =").doesNotContain("status =").doesNotContain("LIKE")
                .contains("create_time DESC").contains("id DESC");
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限与异常() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsTaskPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；updateBatch 求和（null 计 0）")
    void 写路径透传() {
        when(mapper.insert(any(FeCrmSmsTaskPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmSmsTaskPO.class).setId(88L);
            return 1;
        });
        FeCrmSmsTask entity = new FeCrmSmsTask();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmSmsTaskPO.class))).thenReturn(2);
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
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmSmsTaskPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
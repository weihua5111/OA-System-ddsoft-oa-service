package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmCallRecord;
import org.flowengine.crm.domain.query.CallRecordQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmCallRecordMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCallRecordPO;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmCallRecordRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：ownerId 命中 caller_id（主叫人即归属人）、日期区间落 call_time
 * 且 dateEnd 用「次日 00:00 开区间（lt）」、keyword 四列 OR、
 * call_time DESC + id DESC、LIMIT 1000、updateBatch 求和、逻辑删除拼装。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmCallRecordRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmCallRecordRepositoryImplTest {

    @Mock
    private FeCrmCallRecordMapper mapper;

    @InjectMocks
    private FeCrmCallRecordRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmCallRecordPO.class);
    }

    private static FeCrmCallRecordPO po(long id) {
        FeCrmCallRecordPO po = new FeCrmCallRecordPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    @Test
    @DisplayName("selectById：id + del_flag='0' + LIMIT 1；null 入参不查库")
    @SuppressWarnings("unchecked")
    void selectById条件与空参() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(7L));
        assertThat(repository.selectById(7L).getId()).isEqualTo(7L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCallRecordPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0");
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
                .extracting(FeCrmCallRecord::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：ownerId 落 caller_id + dateEnd 次日开区间 lt + keyword 四列 OR + 双倒序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmCallRecordPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(15L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        CallRecordQuery query = new CallRecordQuery();
        query.setBizType("customer");
        query.setBizId(3L);
        query.setDirection("out");
        query.setStatus("connected");
        query.setOwnerId(1001L);
        query.setDeptId(10L);
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setKeyword("139");

        PageResult<FeCrmCallRecord> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(15L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmCallRecordPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("biz_type =").contains("biz_id =")
                .contains("direction =").contains("status =").contains("caller_id =").contains("dept_id =")
                .contains("call_time >=").contains("call_time <")
                .contains("AND (call_no LIKE").contains("OR biz_name LIKE")
                .contains("OR caller_name LIKE").contains("OR callee_phone LIKE")
                .contains("call_time DESC").contains("id DESC");
        assertThat(sql).doesNotContain("call_time <=");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "customer", 3L, "out", "connected", 1001L, 10L,
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDate.of(2026, 12, 13).atStartOfDay(), "%139%");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双倒序")
    @SuppressWarnings("unchecked")
    void selectPage空query() {
        Page<FeCrmCallRecordPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCallRecordPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("caller_id =").doesNotContain("LIKE")
                .contains("call_time DESC").contains("id DESC");
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限与异常() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCallRecordPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("insert：回填 id；update：影响行数透传")
    void insert与update() {
        when(mapper.insert(any(FeCrmCallRecordPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmCallRecordPO.class).setId(88L);
            return 1;
        });
        FeCrmCallRecord entity = new FeCrmCallRecord();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmCallRecordPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);
    }

    @Test
    @DisplayName("updateBatch：null/空返回 0；updateCounts 求和，null 计 0")
    void updateBatch求和() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        verifyNoInteractions(mapper);

        BatchResult withCounts = new BatchResult(null, null);
        withCounts.setUpdateCounts(new int[]{1, 1});
        when(mapper.updateById(anyList())).thenReturn(List.of(withCounts));
        FeCrmCallRecord e1 = new FeCrmCallRecord();
        e1.setId(1L);
        assertThat(repository.updateBatch(List.of(e1))).isEqualTo(2);

        BatchResult noInfo = new BatchResult(null, null);
        noInfo.setUpdateCounts(new int[]{-2, 2, -2});
        when(mapper.updateById(anyList())).thenReturn(List.of(noInfo));
        assertThat(repository.updateBatch(List.of(e1))).isEqualTo(4);
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmCallRecordPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
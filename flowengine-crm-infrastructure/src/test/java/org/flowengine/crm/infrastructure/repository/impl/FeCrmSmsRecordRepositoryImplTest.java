package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmSmsRecord;
import org.flowengine.crm.domain.query.SmsRecordQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmSmsRecordMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmSmsRecordPO;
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
 * {@link FeCrmSmsRecordRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：日期区间落 send_time（业务时刻）且 dateEnd 次日开区间、
 * keyword 双列 OR（receiver_phone/biz_name）、send_time DESC + id DESC、
 * LIMIT 1000、updateBatch 求和、逻辑删除拼装。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmSmsRecordRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmSmsRecordRepositoryImplTest {

    @Mock
    private FeCrmSmsRecordMapper mapper;

    @InjectMocks
    private FeCrmSmsRecordRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmSmsRecordPO.class);
    }

    private static FeCrmSmsRecordPO po(long id) {
        FeCrmSmsRecordPO po = new FeCrmSmsRecordPO();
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsRecordPO>> captor =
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
                .extracting(FeCrmSmsRecord::getId).containsExactly(1L, 2L);
    }

    @Test
    @DisplayName("selectPage：biz/status/creator/dept 等值 + send_time 区间次日开区间 + keyword 双列 OR + 双倒序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmSmsRecordPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(16L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        SmsRecordQuery query = new SmsRecordQuery();
        query.setBizType("customer");
        query.setBizId(3L);
        query.setStatus("sent");
        query.setCreatorId(1001L);
        query.setDeptId(10L);
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setKeyword("139");

        PageResult<FeCrmSmsRecord> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(16L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsRecordPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("biz_type =").contains("biz_id =")
                .contains("status =").contains("creator_id =").contains("dept_id =")
                .contains("send_time >=").contains("send_time <")
                .contains("AND (receiver_phone LIKE").contains("OR biz_name LIKE")
                .contains("send_time DESC").contains("id DESC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "customer", 3L, "sent", 1001L, 10L,
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDate.of(2026, 12, 13).atStartOfDay(), "%139%");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双倒序")
    @SuppressWarnings("unchecked")
    void selectPage空query() {
        Page<FeCrmSmsRecordPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsRecordPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("biz_type =").doesNotContain("LIKE")
                .contains("send_time DESC").contains("id DESC");
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限与异常() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsRecordPO>> captor =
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
        when(mapper.insert(any(FeCrmSmsRecordPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmSmsRecordPO.class).setId(88L);
            return 1;
        });
        FeCrmSmsRecord entity = new FeCrmSmsRecord();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmSmsRecordPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        BatchResult withCounts = new BatchResult(null, null);
        withCounts.setUpdateCounts(new int[]{1, 1});
        when(mapper.updateById(anyList())).thenReturn(List.of(withCounts));
        assertThat(repository.updateBatch(List.of(entity))).isEqualTo(2);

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
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmSmsRecordPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.executor.BatchResult;
import org.flowengine.crm.domain.entity.FeCrmCampaign;
import org.flowengine.crm.domain.query.CampaignQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmCampaignMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCampaignPO;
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
import java.time.LocalDateTime;
import java.time.LocalTime;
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
 * {@link FeCrmCampaignRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：selectByIds 按入参顺序回填且缺失跳过、日期区间落在 start_time
 * （dateEnd 补到 LocalTime.MAX）、start_time DESC + id DESC、LIMIT 1000、
 * updateBatch 逐批 updateCounts 求和（null 计 0）、逻辑删除拼装。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmCampaignRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmCampaignRepositoryImplTest {

    @Mock
    private FeCrmCampaignMapper mapper;

    @InjectMocks
    private FeCrmCampaignRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmCampaignPO.class);
    }

    private static FeCrmCampaignPO po(long id) {
        FeCrmCampaignPO po = new FeCrmCampaignPO();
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCampaignPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0");
    }

    @Test
    @DisplayName("selectByIds：null/空返回空集不触库；按入参顺序回填，缺失 id 跳过；in + 软删")
    @SuppressWarnings("unchecked")
    void selectByIds顺序与空参() {
        assertThat(repository.selectByIds(null)).isEmpty();
        assertThat(repository.selectByIds(List.of())).isEmpty();
        verifyNoInteractions(mapper);

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po(2L), po(1L)));
        List<FeCrmCampaign> rows = repository.selectByIds(List.of(1L, 9L, 2L));
        assertThat(rows).extracting(FeCrmCampaign::getId).containsExactly(1L, 2L);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmCampaignPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("id IN").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(1L, 9L, 2L, "0");
    }

    @Test
    @DisplayName("selectPage：日期区间落 start_time（end 补 LocalTime.MAX）+ keyword 双列 OR + 双倒序 + 分页透传")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmCampaignPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(21L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        CampaignQuery query = new CampaignQuery();
        query.setOwnerId(1001L);
        query.setDeptId(10L);
        query.setStatus("active");
        query.setCampaignType("sms");
        query.setDateStart(LocalDate.of(2026, 12, 1));
        query.setDateEnd(LocalDate.of(2026, 12, 12));
        query.setKeyword("双十一");

        PageResult<FeCrmCampaign> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(21L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmCampaignPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("owner_id =").contains("dept_id =")
                .contains("status =").contains("campaign_type =")
                .contains("start_time >=").contains("start_time <=")
                .contains("AND (campaign_no LIKE").contains("OR campaign_name LIKE")
                .contains("start_time DESC").contains("id DESC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 1001L, 10L, "active", "sms",
                        LocalDate.of(2026, 12, 1).atStartOfDay(),
                        LocalDateTime.of(LocalDate.of(2026, 12, 12), LocalTime.MAX), "%双十一%");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双倒序")
    @SuppressWarnings("unchecked")
    void selectPage空query() {
        Page<FeCrmCampaignPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCampaignPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("owner_id =").doesNotContain("LIKE")
                .contains("start_time DESC").contains("id DESC");
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限与异常() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCampaignPO>> captor =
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
        when(mapper.insert(any(FeCrmCampaignPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmCampaignPO.class).setId(88L);
            return 1;
        });
        FeCrmCampaign entity = new FeCrmCampaign();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmCampaignPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);
    }

    @Test
    @DisplayName("updateBatch：null/空返回 0 不触库；updateCounts 求和，null 计 0")
    void updateBatch求和口径() {
        assertThat(repository.updateBatch(null)).isZero();
        assertThat(repository.updateBatch(List.of())).isZero();
        verifyNoInteractions(mapper);

        BatchResult withCounts = new BatchResult(null, null);
        withCounts.setUpdateCounts(new int[]{1, 2});
        BatchResult nullCounts = new BatchResult(null, null);
        when(mapper.updateById(anyList())).thenReturn(List.of(withCounts, nullCounts));

        FeCrmCampaign e1 = new FeCrmCampaign();
        e1.setId(1L);
        FeCrmCampaign e2 = new FeCrmCampaign();
        e2.setId(2L);
        assertThat(repository.updateBatch(List.of(e1, e2))).isEqualTo(3);

        BatchResult noInfo = new BatchResult(null, null);
        noInfo.setUpdateCounts(new int[]{-2, 2, -2});
        when(mapper.updateById(anyList())).thenReturn(List.of(noInfo));
        assertThat(repository.updateBatch(List.of(e1, e2))).isEqualTo(4);
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmCampaignPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
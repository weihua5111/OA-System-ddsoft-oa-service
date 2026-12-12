package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmCampaignLog;
import org.flowengine.crm.domain.query.CampaignLogQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmCampaignLogMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmCampaignLogPO;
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
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmCampaignLogRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：流水倒序口径（create_time DESC + id DESC）、campaignId 可选条件、
 * 分页四元组透传、逻辑删除 UPDATE 的 set/where 拼装、null 语义与异常不吞。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmCampaignLogRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmCampaignLogRepositoryImplTest {

    @Mock
    private FeCrmCampaignLogMapper mapper;

    @InjectMocks
    private FeCrmCampaignLogRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmCampaignLogPO.class);
    }

    @Test
    @DisplayName("selectById：id + del_flag='0' + LIMIT 1；null 入参不查库")
    @SuppressWarnings("unchecked")
    void selectById条件与空参() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        FeCrmCampaignLogPO po = new FeCrmCampaignLogPO();
        po.setId(7L);
        po.setCampaignId(3L);
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po);
        FeCrmCampaignLog domain = repository.selectById(7L);
        assertThat(domain.getId()).isEqualTo(7L);
        assertThat(domain.getCampaignId()).isEqualTo(3L);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmCampaignLogPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0");
    }

    @Test
    @DisplayName("selectPage：campaignId 条件 + 双倒序，Page 页码/页量与 total 原样透传")
    @SuppressWarnings("unchecked")
    void selectPage条件与分页口径() {
        FeCrmCampaignLogPO po = new FeCrmCampaignLogPO();
        po.setId(1L);
        Page<FeCrmCampaignLogPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po));
        page.setTotal(42L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        PageResult<FeCrmCampaignLog> result =
                repository.selectPage(2, 10, new CampaignLogQuery().setCampaignId(3L));

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getRows().get(0).getId()).isEqualTo(1L);
        assertThat(result.getTotal()).isEqualTo(42L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<Page<FeCrmCampaignLogPO>> pageCaptor = ArgumentCaptor.forClass(Page.class);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmCampaignLogPO>> wrapperCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(pageCaptor.capture(), wrapperCaptor.capture());
        assertThat(pageCaptor.getValue().getCurrent()).isEqualTo(2);
        assertThat(pageCaptor.getValue().getSize()).isEqualTo(10);
        String sql = wrapperCaptor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("campaign_id =")
                .contains("ORDER BY").contains("create_time DESC").contains("id DESC");
        assertThat(wrapperCaptor.getValue().getParamNameValuePairs().values()).contains("0", 3L);
    }

    @Test
    @DisplayName("selectPage：query 为 null / campaignId 为 null 时只保留软删条件与排序")
    @SuppressWarnings("unchecked")
    void selectPage可选条件() {
        Page<FeCrmCampaignLogPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        repository.selectPage(1, 20, null);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmCampaignLogPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("campaign_id =")
                .contains("create_time DESC").contains("id DESC");
    }

    @Test
    @DisplayName("insert：转 PO 委托并回填 id；异常原样上抛")
    void insert回填与异常() {
        when(mapper.insert(any(FeCrmCampaignLogPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmCampaignLogPO.class).setId(88L);
            return 1;
        });
        FeCrmCampaignLog entity = new FeCrmCampaignLog();
        entity.setCampaignId(3L);
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.insert(any(FeCrmCampaignLogPO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.insert(new FeCrmCampaignLog()))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("deleteById：逻辑删除 UPDATE —— set del_flag='1'+update_time，where id+del_flag='0'，entity 传 null")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除拼装() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);

        assertThat(repository.deleteById(7L)).isEqualTo(1);

        ArgumentCaptor<LambdaUpdateWrapper<FeCrmCampaignLogPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        LambdaUpdateWrapper<FeCrmCampaignLogPO> wrapper = captor.getValue();
        assertThat(wrapper.getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(wrapper.getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(wrapper.getParamNameValuePairs().values()).contains(7L, "0", "1");
        assertThat(wrapper.getParamNameValuePairs().values())
                .anyMatch(v -> v instanceof LocalDateTime);
    }
}
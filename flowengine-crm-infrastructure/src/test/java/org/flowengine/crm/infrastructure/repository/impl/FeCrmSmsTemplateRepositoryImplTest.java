package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmSmsTemplate;
import org.flowengine.crm.domain.query.SmsTemplateQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmSmsTemplateMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmSmsTemplatePO;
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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmSmsTemplateRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：countByCategoryIds 聚合口径、createById 落 create_by、
 * keyword 只模糊 template_content（与邮件模板的标题口径不同）、
 * create_time DESC 单键排序、LIMIT 1000。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmSmsTemplateRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmSmsTemplateRepositoryImplTest {

    @Mock
    private FeCrmSmsTemplateMapper mapper;

    @InjectMocks
    private FeCrmSmsTemplateRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmSmsTemplatePO.class);
    }

    @Test
    @DisplayName("selectById：id + del_flag='0' + LIMIT 1；null 入参不查库")
    @SuppressWarnings("unchecked")
    void selectById条件与空参() {
        assertThat(repository.selectById(null)).isNull();
        verifyNoInteractions(mapper);

        FeCrmSmsTemplatePO po = new FeCrmSmsTemplatePO();
        po.setId(7L);
        po.setDelFlag("0");
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po);
        assertThat(repository.selectById(7L).getId()).isEqualTo(7L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsTemplatePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
    }

    @Test
    @DisplayName("selectPage：categoryId/createById 等值 + 时间区间直传 + keyword 模糊内容 + create_time 倒序")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        FeCrmSmsTemplatePO po = new FeCrmSmsTemplatePO();
        po.setId(1L);
        Page<FeCrmSmsTemplatePO> page = new Page<>(2, 10);
        page.setRecords(List.of(po));
        page.setTotal(8L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        LocalDateTime start = LocalDateTime.of(2026, 12, 1, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 12, 23, 59);
        SmsTemplateQuery query = new SmsTemplateQuery();
        query.setCategoryId(5L);
        query.setCreateById(1001L);
        query.setDateStart(start);
        query.setDateEnd(end);
        query.setKeyword("优惠");

        PageResult<FeCrmSmsTemplate> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(8L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsTemplatePO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("category_id =").contains("create_by =")
                .contains("create_time >=").contains("create_time <=")
                .contains("template_content LIKE").contains("create_time DESC");
        assertThat(sql).doesNotContain("id DESC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 5L, 1001L, start, end, "%优惠%");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + create_time 倒序；selectList LIMIT 1000")
    @SuppressWarnings("unchecked")
    void selectPage空query与列表上限() {
        Page<FeCrmSmsTemplatePO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsTemplatePO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("category_id =").doesNotContain("LIKE")
                .contains("create_time DESC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmSmsTemplatePO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment()).contains("LIMIT 1000");
    }

    @Test
    @DisplayName("countByCategoryIds：null/空返回空 Map 不触库；select 两列 + groupBy，Number 转 long，null 行跳过")
    @SuppressWarnings("unchecked")
    void countByCategoryIds聚合口径() {
        assertThat(repository.countByCategoryIds(null)).isEmpty();
        assertThat(repository.countByCategoryIds(List.of())).isEmpty();
        verifyNoInteractions(mapper);

        java.util.Map<String, Object> nullRow = new java.util.HashMap<>();
        nullRow.put("category_id", 7L);
        nullRow.put("cnt", null);
        when(mapper.selectMaps(any(QueryWrapper.class))).thenReturn(List.of(
                Map.of("category_id", 5L, "cnt", 3),
                Map.of("category_id", 6L, "cnt", 2L),
                nullRow));

        Map<Long, Long> counts = repository.countByCategoryIds(List.of(5L, 6L, 7L));

        assertThat(counts).containsExactly(
                org.assertj.core.api.Assertions.entry(5L, 3L),
                org.assertj.core.api.Assertions.entry(6L, 2L));
        ArgumentCaptor<QueryWrapper<FeCrmSmsTemplatePO>> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(mapper).selectMaps(captor.capture());
        QueryWrapper<FeCrmSmsTemplatePO> wrapper = captor.getValue();
        assertThat(wrapper.getSqlSelect()).contains("category_id").contains("COUNT(1) AS cnt");
        assertThat(wrapper.getSqlSegment()).contains("del_flag =").contains("category_id IN")
                .contains("GROUP BY category_id");
        assertThat(wrapper.getParamNameValuePairs().values()).contains("0", 5L, 6L, 7L);
    }

    @Test
    @DisplayName("insert：回填 id；update：影响行数透传；异常原样上抛")
    void 写路径透传与异常() {
        when(mapper.insert(any(FeCrmSmsTemplatePO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmSmsTemplatePO.class).setId(88L);
            return 1;
        });
        FeCrmSmsTemplate entity = new FeCrmSmsTemplate();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmSmsTemplatePO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        when(mapper.updateById(any(FeCrmSmsTemplatePO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmSmsTemplatePO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
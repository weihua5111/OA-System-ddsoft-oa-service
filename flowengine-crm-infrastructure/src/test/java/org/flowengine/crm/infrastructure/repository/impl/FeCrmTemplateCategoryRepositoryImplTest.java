package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmTemplateCategory;
import org.flowengine.crm.domain.query.TemplateCategoryQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmTemplateCategoryMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmTemplateCategoryPO;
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

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link FeCrmTemplateCategoryRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：selectByName 的 categoryType 可选等值、selectByIds 按入参顺序回填
 * （多数派口径：缺失 id 跳过、重复 id 取首条）、
 * sort_order ASC + id ASC、LIMIT 500、逻辑删除拼装。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmTemplateCategoryRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmTemplateCategoryRepositoryImplTest {

    @Mock
    private FeCrmTemplateCategoryMapper mapper;

    @InjectMocks
    private FeCrmTemplateCategoryRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmTemplateCategoryPO.class);
    }

    private static FeCrmTemplateCategoryPO po(long id) {
        FeCrmTemplateCategoryPO po = new FeCrmTemplateCategoryPO();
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTemplateCategoryPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
    }

    @Test
    @DisplayName("selectByName：名称空白返回 null 不触库；categoryType 空白不追加等值；软删 + LIMIT 1")
    @SuppressWarnings("unchecked")
    void selectByName可选类型() {
        assertThat(repository.selectByName(" ", "sms")).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(3L));
        assertThat(repository.selectByName("节日", null).getId()).isEqualTo(3L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTemplateCategoryPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("category_name =").contains("del_flag =").contains("LIMIT 1")
                .doesNotContain("category_type =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("节日", "0");
    }

    @Test
    @DisplayName("selectByName：categoryType 非空时追加等值条件")
    @SuppressWarnings("unchecked")
    void selectByName带类型() {
        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(3L));
        repository.selectByName("节日", "sms");
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTemplateCategoryPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("category_type =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("sms");
    }

    @Test
    @DisplayName("selectPage：类型/启用等值 + keyword 模糊名称 + sort_order/id 双升序 + 分页透传")
    @SuppressWarnings("unchecked")
    void selectPage全条件() {
        Page<FeCrmTemplateCategoryPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(6L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        TemplateCategoryQuery query = new TemplateCategoryQuery();
        query.setCategoryType("sms");
        query.setEnabled("1");
        query.setKeyword("节日");

        PageResult<FeCrmTemplateCategory> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(6L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmTemplateCategoryPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("category_type =").contains("enabled =")
                .contains("category_name LIKE").contains("sort_order ASC").contains("id ASC");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", "sms", "1", "%节日%");
    }

    @Test
    @DisplayName("selectPage：null query 只保留软删 + 双升序；selectList LIMIT 500")
    @SuppressWarnings("unchecked")
    void selectPage空query与列表上限() {
        Page<FeCrmTemplateCategoryPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);
        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTemplateCategoryPO>> pageCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), pageCaptor.capture());
        assertThat(pageCaptor.getValue().getSqlSegment())
                .contains("del_flag =").doesNotContain("category_type =").doesNotContain("LIKE")
                .contains("sort_order ASC").contains("id ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTemplateCategoryPO>> listCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(listCaptor.capture());
        assertThat(listCaptor.getValue().getSqlSegment()).contains("LIMIT 500");
    }

    @Test
    @DisplayName("selectByIds：null/空返回空集；按入参顺序回填（多数派口径），缺失 id 跳过；in + 软删")
    @SuppressWarnings("unchecked")
    void selectByIds返回顺序口径() {
        assertThat(repository.selectByIds(null)).isEmpty();
        assertThat(repository.selectByIds(List.of())).isEmpty();
        verifyNoInteractions(mapper);

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(po(2L), po(1L), po(2L)));
        assertThat(repository.selectByIds(List.of(1L, 2L)))
                .extracting(FeCrmTemplateCategory::getId).containsExactly(1L, 2L);
        assertThat(repository.selectByIds(List.of(2L, 9L, 1L)))
                .extracting(FeCrmTemplateCategory::getId).containsExactly(2L, 1L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmTemplateCategoryPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper, times(2)).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("id IN").contains("del_flag =");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；异常原样上抛")
    void 写路径透传与异常() {
        when(mapper.insert(any(FeCrmTemplateCategoryPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmTemplateCategoryPO.class).setId(88L);
            return 1;
        });
        FeCrmTemplateCategory entity = new FeCrmTemplateCategory();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmTemplateCategoryPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        when(mapper.updateById(any(FeCrmTemplateCategoryPO.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.update(entity))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("deleteById：set del_flag='1'+update_time，where id+del_flag='0'")
    @SuppressWarnings("unchecked")
    void deleteById逻辑删除() {
        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmTemplateCategoryPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
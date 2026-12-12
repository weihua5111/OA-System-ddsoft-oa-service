package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.crm.domain.entity.FeCrmProduct;
import org.flowengine.crm.domain.entity.FeCrmProductCategory;
import org.flowengine.crm.domain.query.ProductQuery;
import org.flowengine.crm.infrastructure.mapper.FeCrmProductCategoryMapper;
import org.flowengine.crm.infrastructure.mapper.FeCrmProductMapper;
import org.flowengine.crm.infrastructure.persistence.FeCrmProductCategoryPO;
import org.flowengine.crm.infrastructure.persistence.FeCrmProductPO;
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
 * {@link FeCrmProductRepositoryImpl} 适配器契约锁定。
 *
 * <p>钉死：双 Mapper 分工（产品 / 分类）、categoryIds 优先于 categoryId、
 * 分类树三升序 + LIMIT 500、selectCategoriesByIds 按入参顺序回填（多数派口径）、
 * product_no 升序、selectByProductNo 入参 trim（对齐联系人/客户判重口径）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("FeCrmProductRepositoryImpl 适配器契约")
@Tag("dev")
@Tag("local")
class FeCrmProductRepositoryImplTest {

    @Mock
    private FeCrmProductMapper mapper;

    @Mock
    private FeCrmProductCategoryMapper categoryMapper;

    @InjectMocks
    private FeCrmProductRepositoryImpl repository;

    @BeforeAll
    static void initTableInfo() {
        CrmiRepoTestSupport.initTableInfo(FeCrmProductPO.class, FeCrmProductCategoryPO.class);
    }

    private static FeCrmProductPO po(long id) {
        FeCrmProductPO po = new FeCrmProductPO();
        po.setId(id);
        po.setDelFlag("0");
        return po;
    }

    private static FeCrmProductCategoryPO categoryPo(long id) {
        FeCrmProductCategoryPO po = new FeCrmProductCategoryPO();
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
        ArgumentCaptor<LambdaQueryWrapper<FeCrmProductPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("id =").contains("del_flag =").contains("LIMIT 1");
    }

    @Test
    @DisplayName("selectByProductNo：空白返回 null 不触库；入参 trim 后等值（对齐判重口径）+ LIMIT 1")
    @SuppressWarnings("unchecked")
    void selectByProductNo口径() {
        assertThat(repository.selectByProductNo(" ")).isNull();
        verifyNoInteractions(mapper);

        when(mapper.selectOne(any(LambdaQueryWrapper.class))).thenReturn(po(3L));
        assertThat(repository.selectByProductNo(" P-001 ").getId()).isEqualTo(3L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmProductPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectOne(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("product_no =").contains("del_flag =").contains("LIMIT 1");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains("P-001", "0");
    }

    @Test
    @DisplayName("selectPage：categoryIds 非空走 in 且不再等值 categoryId；keyword 双列 OR；product_no 升序")
    @SuppressWarnings("unchecked")
    void selectPage分类优先() {
        Page<FeCrmProductPO> page = new Page<>(2, 10);
        page.setRecords(List.of(po(1L)));
        page.setTotal(40L);
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        ProductQuery query = new ProductQuery();
        query.setCategoryId(9L);
        query.setCategoryIds(List.of(5L, 6L));
        query.setStatus("on");
        query.setKeyword("产品");

        PageResult<FeCrmProduct> result = repository.selectPage(2, 10, query);

        assertThat(result.getRows()).hasSize(1);
        assertThat(result.getTotal()).isEqualTo(40L);
        assertThat(result.getPageNum()).isEqualTo(2);
        assertThat(result.getPageSize()).isEqualTo(10);

        ArgumentCaptor<LambdaQueryWrapper<FeCrmProductPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertThat(sql).contains("del_flag =").contains("category_id IN").contains("status =")
                .contains("AND (product_no LIKE").contains("OR product_name LIKE")
                .contains("product_no ASC");
        assertThat(sql).doesNotContain("category_id =");
        assertThat(captor.getValue().getParamNameValuePairs().values())
                .contains("0", 5L, 6L, "on", "%产品%");
    }

    @Test
    @DisplayName("selectPage：categoryIds 空时回落 categoryId 等值；null query 只保留软删 + product_no 升序")
    @SuppressWarnings("unchecked")
    void selectPage分类回落() {
        Page<FeCrmProductPO> page = new Page<>(1, 20);
        page.setRecords(List.of());
        when(mapper.selectPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(page);

        ProductQuery query = new ProductQuery();
        query.setCategoryId(9L);
        repository.selectPage(1, 20, query);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmProductPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectPage(any(Page.class), captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("category_id =").doesNotContain("category_id IN");

        repository.selectPage(1, 20, null);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmProductPO>> nullCaptor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper, org.mockito.Mockito.times(2)).selectPage(any(Page.class), nullCaptor.capture());
        assertThat(nullCaptor.getAllValues().get(1).getSqlSegment())
                .contains("del_flag =").doesNotContain("category_id").doesNotContain("LIKE")
                .contains("product_no ASC");
    }

    @Test
    @DisplayName("selectList：LIMIT 1000；异常原样上抛")
    @SuppressWarnings("unchecked")
    void selectList上限与异常() {
        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of());
        assertThat(repository.selectList(null)).isEmpty();
        ArgumentCaptor<LambdaQueryWrapper<FeCrmProductPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(mapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("LIMIT 1000").contains("product_no ASC");

        when(mapper.selectList(any(LambdaQueryWrapper.class))).thenThrow(new RuntimeException("db down"));
        assertThatThrownBy(() -> repository.selectList(null))
                .isInstanceOf(RuntimeException.class).hasMessage("db down");
    }

    @Test
    @DisplayName("selectCategories：走 categoryMapper，软删 + 层级/排序/id 三升序 + LIMIT 500")
    @SuppressWarnings("unchecked")
    void selectCategories分类树口径() {
        when(categoryMapper.selectList(any(LambdaQueryWrapper.class))).thenReturn(List.of(categoryPo(1L)));
        List<FeCrmProductCategory> rows = repository.selectCategories();
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).getId()).isEqualTo(1L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmProductCategoryPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(categoryMapper).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment())
                .contains("del_flag =").contains("category_level ASC").contains("sort_order ASC")
                .contains("id ASC").contains("LIMIT 500");
        verifyNoInteractions(mapper);
    }

    @Test
    @DisplayName("selectCategoriesByIds：null/空返回空集；按入参顺序回填（多数派口径），缺失 id 跳过；in + 软删")
    @SuppressWarnings("unchecked")
    void selectCategoriesByIds顺序口径() {
        assertThat(repository.selectCategoriesByIds(null)).isEmpty();
        assertThat(repository.selectCategoriesByIds(List.of())).isEmpty();
        verifyNoInteractions(categoryMapper);

        when(categoryMapper.selectList(any(LambdaQueryWrapper.class)))
                .thenReturn(List.of(categoryPo(2L), categoryPo(1L), categoryPo(2L)));
        assertThat(repository.selectCategoriesByIds(List.of(1L, 2L)))
                .extracting(FeCrmProductCategory::getId).containsExactly(1L, 2L);
        assertThat(repository.selectCategoriesByIds(List.of(2L, 9L, 1L)))
                .extracting(FeCrmProductCategory::getId).containsExactly(2L, 1L);
        ArgumentCaptor<LambdaQueryWrapper<FeCrmProductCategoryPO>> captor =
                ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(categoryMapper, times(2)).selectList(captor.capture());
        assertThat(captor.getValue().getSqlSegment()).contains("id IN").contains("del_flag =");
    }

    @Test
    @DisplayName("insert：回填 id；update：透传；deleteById 逻辑删除拼装")
    @SuppressWarnings("unchecked")
    void 写路径与逻辑删除() {
        when(mapper.insert(any(FeCrmProductPO.class))).thenAnswer(inv -> {
            inv.getArgument(0, FeCrmProductPO.class).setId(88L);
            return 1;
        });
        FeCrmProduct entity = new FeCrmProduct();
        entity.setDelFlag("0");
        assertThat(repository.insert(entity)).isEqualTo(88L);
        assertThat(entity.getId()).isEqualTo(88L);

        when(mapper.updateById(any(FeCrmProductPO.class))).thenReturn(2);
        assertThat(repository.update(entity)).isEqualTo(2);

        when(mapper.update(isNull(), any(LambdaUpdateWrapper.class))).thenReturn(1);
        assertThat(repository.deleteById(7L)).isEqualTo(1);
        ArgumentCaptor<LambdaUpdateWrapper<FeCrmProductPO>> captor =
                ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), captor.capture());
        assertThat(captor.getValue().getSqlSet()).contains("del_flag=").contains("update_time=");
        assertThat(captor.getValue().getSqlSegment()).contains("id =").contains("del_flag =");
        assertThat(captor.getValue().getParamNameValuePairs().values()).contains(7L, "0", "1");
    }
}
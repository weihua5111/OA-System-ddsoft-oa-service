package org.flowengine.workflow.infrastructure.adapter;

import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.infrastructure.workflow.mapper.CategoryMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link CategoryRepositoryAdapter} 第五批新增方法的委托契约测试
 * （ProcessDefinitionApplicationService 注入端口化）。
 *
 * <p>钉死：findByIds 走 BaseMapper.selectBatchIds 按主键批量查（与按业务 UUID 的
 * findByCategoryIds 键不同源）、集合原样透传、PO→领域逐字段转换、null 返回空列表。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("CategoryRepositoryAdapter 委托契约（第五批）")
@Tag("dev")
class CategoryRepositoryAdapterBatch5Test {

    @Mock
    private CategoryMapper categoryMapper;

    @InjectMocks
    private CategoryRepositoryAdapter adapter;

    @Test
    @DisplayName("findByIds：selectBatchIds 集合原样转交，PO→领域逐字段")
    void findByIds薄委托与字段映射() {
        CategoryPO po = new CategoryPO();
        po.setId(7L);
        po.setCategoryName("分类A");
        po.setCategoryCode("CODE");
        po.setParentId("0");
        po.setSort(3);
        po.setStatus(1);
        Set<Long> ids = Set.of(7L);
        when(categoryMapper.selectBatchIds(ids)).thenReturn(List.of(po));

        List<Category> categories = adapter.findByIds(ids);

        assertThat(categories).hasSize(1);
        Category c = categories.get(0);
        assertThat(c.getId()).isEqualTo(7L);
        assertThat(c.getCategoryName()).isEqualTo("分类A");
        assertThat(c.getCategoryCode()).isEqualTo("CODE");
        assertThat(c.getParentId()).isEqualTo("0");
        assertThat(c.getSort()).isEqualTo(3);
        assertThat(c.getStatus()).isEqualTo(1);
        verify(categoryMapper).selectBatchIds(ids);
        verifyNoMoreInteractions(categoryMapper);
    }

    @Test
    @DisplayName("findByIds：Mapper 返回 null 时返回空列表（与既有批量查询口径一致）")
    void findByIds_null返回空列表() {
        when(categoryMapper.selectBatchIds(Set.of(7L))).thenReturn(null);

        assertThat(adapter.findByIds(Set.of(7L))).isEmpty();
    }
}
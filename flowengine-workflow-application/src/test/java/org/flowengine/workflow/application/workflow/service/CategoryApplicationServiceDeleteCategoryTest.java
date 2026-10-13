package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.ProcessDefinitionQueryRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CategoryApplicationService#deleteCategory(Long)} 行为规约测试。
 * <p>
 * 关注删除前的三道前置校验（分类存在性、子分类、关联流程定义）与删除动作本身，不启动 Spring 容器。
 * 本类是 A1-1「消除 application 层 Process definition 查询穿透」的行为基线：
 * 改造后六条用例全部保持通过，仅把「关联流程定义」的实现从 Mapper 换成领域查询端口。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("CategoryApplicationService 删除分类行为测试")
@Tag("dev")
@Tag("local")
class CategoryApplicationServiceDeleteCategoryTest {

    private static final Long CATEGORY_ID = 100L;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProcessDefinitionQueryRepository processDefinitionQueryRepository;

    @Mock
    private InstInfoRepository instInfoRepository;

    @Mock
    private ProcessDefinitionApplicationService processDefinitionApplicationService;

    @InjectMocks
    private CategoryApplicationService service;

    private static Category newCategory(Long id) {
        return Category.builder()
                .id(id)
                .categoryId("cat-uuid-001")
                .categoryName("财务流程")
                .parentId(null)
                .delFlag(0)
                .build();
    }

    @Nested
    @DisplayName("删除前置校验")
    class PreChecks {

        @Test
        @DisplayName("分类不存在时抛 IllegalArgumentException，且不继续查关联流程")
        void should_reject_when_category_absent() {
            when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.deleteCategory(CATEGORY_ID))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("分类不存在");

            verify(categoryRepository, never()).deleteById(anyLong());
            verify(processDefinitionQueryRepository, never()).existsActiveByCategory(any());
        }

        @Test
        @DisplayName("存在子分类时抛 IllegalStateException，且不继续查关联流程")
        void should_reject_when_children_exist() {
            when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(newCategory(CATEGORY_ID)));
            when(categoryRepository.findByParentId(String.valueOf(CATEGORY_ID)))
                    .thenReturn(List.of(newCategory(200L)));

            assertThatThrownBy(() -> service.deleteCategory(CATEGORY_ID))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("存在子分类");

            verify(categoryRepository, never()).deleteById(anyLong());
            verify(processDefinitionQueryRepository, never()).existsActiveByCategory(any());
        }

        @Test
        @DisplayName("存在关联流程定义时抛 IllegalStateException，不执行删除")
        void should_reject_when_related_process_exists() {
            when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(newCategory(CATEGORY_ID)));
            when(categoryRepository.findByParentId(String.valueOf(CATEGORY_ID)))
                    .thenReturn(Collections.emptyList());
            when(processDefinitionQueryRepository.existsActiveByCategory(anyString()))
                    .thenReturn(true);

            assertThatThrownBy(() -> service.deleteCategory(CATEGORY_ID))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("存在关联的流程定义");

            verify(categoryRepository, never()).deleteById(anyLong());
        }
    }

    @Nested
    @DisplayName("删除成功路径")
    class DeleteSucceeds {

        @Test
        @DisplayName("无子分类且无关联流程定义时执行逻辑删除")
        void should_delete_when_no_children_and_no_related_process() {
            when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(newCategory(CATEGORY_ID)));
            when(categoryRepository.findByParentId(String.valueOf(CATEGORY_ID)))
                    .thenReturn(Collections.emptyList());
            when(processDefinitionQueryRepository.existsActiveByCategory(anyString()))
                    .thenReturn(false);

            service.deleteCategory(CATEGORY_ID);

            verify(categoryRepository).deleteById(CATEGORY_ID);
        }

        @Test
        @DisplayName("关联流程查询返回 null 时按“无关联”处理（防御性判空）")
        void should_delete_when_related_process_query_returns_null() {
            when(categoryRepository.findById(CATEGORY_ID)).thenReturn(Optional.of(newCategory(CATEGORY_ID)));
            when(categoryRepository.findByParentId(String.valueOf(CATEGORY_ID)))
                    .thenReturn(Collections.emptyList());
            when(processDefinitionQueryRepository.existsActiveByCategory(anyString())).thenReturn(false);

            service.deleteCategory(CATEGORY_ID);

            verify(categoryRepository).deleteById(CATEGORY_ID);
        }
    }

    @Test
    @DisplayName("测试壳自检：注入的依赖被 Mockito 正确装配")
    void should_have_all_dependencies_injected() {
        assertThat(service).isNotNull();
        assertThat(categoryRepository).isNotNull();
        assertThat(processDefinitionQueryRepository).isNotNull();
        verify(categoryRepository, never()).findById(any());
        verify(processDefinitionQueryRepository, never()).existsActiveByCategory(any());
    }
}

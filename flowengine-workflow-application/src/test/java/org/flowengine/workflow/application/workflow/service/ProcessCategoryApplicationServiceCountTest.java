package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.ProcessDefinitionCategoryRepository;
import org.flowengine.workflow.domain.workflow.vo.CategoryTreeNodeVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@Tag("dev")
@ExtendWith(MockitoExtension.class)
@DisplayName("ProcessCategoryApplicationService 分类树计数")
class ProcessCategoryApplicationServiceCountTest {

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProcessDefinitionCategoryRepository processDefinitionCategoryRepository;

    @Mock
    private InstInfoRepository instInfoRepository;

    @InjectMocks
    private ProcessCategoryApplicationService service;

    @BeforeEach
    void setUp() {
        // 故意用非父子顺序，确认汇总不依赖数据库返回顺序。
        when(categoryRepository.findAllIncludingNullDelFlag()).thenReturn(List.of(
                category(3L, "叶节点", "2"),
                category(1L, "根节点", null),
                category(2L, "子节点", "1")));
        when(processDefinitionCategoryRepository.findAllWithoutCondition()).thenReturn(List.of(
                definition("3"), definition("3"), definition("2")));
        when(instInfoRepository.countAll()).thenReturn(9L);
        when(instInfoRepository.countDoneByStarter("user-1")).thenReturn(6L);
    }

    @Test
    @DisplayName("多层父节点一次性聚合 primary 与 secondary 计数")
    void should_aggregate_each_descendant_once_for_both_count_types() {
        List<CategoryTreeNodeVO> tree = service.getInstCategoryTree("user-1", null, null);

        CategoryTreeNodeVO root = tree.getFirst();
        CategoryTreeNodeVO child = root.children().getFirst();
        CategoryTreeNodeVO leaf = child.children().getFirst();

        assertThat(root.instNum()).isEqualTo(9L);
        assertThat(root.dealInstNum()).isEqualTo(6L);
        assertThat(child.instNum()).isEqualTo(9L);
        assertThat(child.dealInstNum()).isEqualTo(6L);
        assertThat(leaf.instNum()).isEqualTo(6L);
        assertThat(leaf.dealInstNum()).isEqualTo(4L);
    }

    @Test
    @DisplayName("无本地及后代计数时保持零且树正常返回")
    void should_keep_zero_counts_when_no_definitions_exist() {
        when(processDefinitionCategoryRepository.findAllWithoutCondition()).thenReturn(List.of());
        when(instInfoRepository.countAll()).thenReturn(0L);
        when(instInfoRepository.countDoneByStarter("user-1")).thenReturn(0L);

        List<CategoryTreeNodeVO> tree = service.getInstCategoryTree("user-1", null, null);

        assertThat(tree).hasSize(1);
        assertThat(tree.getFirst().instNum()).isZero();
        assertThat(tree.getFirst().dealInstNum()).isZero();
        assertThat(tree.getFirst().children().getFirst().children().getFirst().instNum()).isZero();
    }

    private static Category category(Long id, String name, String parentId) {
        return Category.builder()
                .id(id)
                .categoryName(name)
                .parentId(parentId)
                .sort(0)
                .delFlag(0)
                .build();
    }

    private static ProcessDefinitionVersion definition(String categoryId) {
        return ProcessDefinitionVersion.builder()
                .categoryId(categoryId)
                .delFlag(0)
                .build();
    }
}

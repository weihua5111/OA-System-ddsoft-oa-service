package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.ProcessDefinitionQueryRepository;
import org.junit.jupiter.api.BeforeEach;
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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link CategoryApplicationService} 三个分类树计数的行为规约测试。
 * <p>
 * 本类是 A1-2「把两个 count 从 Mapper 迁到查询端口」改造前的存量行为基线：
 * 改造后这些用例必须全部保持通过，仅把数据获取方式从 Mapper 换成领域查询端口。
 *
 * <p><b>被测行为（A1-2 改造后的口径）</b>：
 * <ul>
 *   <li>{@code getApplyCategoryTree}：用端口返回的分类计数原样建树，端口给空则 count=0</li>
 *   <li>{@code getAllFlowCategoryTree}：与 apply 完全同一份数据（源码中直接 return countDeployByCategory）</li>
 *   <li>{@code getMonitorCategoryTree}：端口返回的每个分类都填同一个实例总数（countNotDeleted，源码现状）</li>
 *   <li>端口抛异常时降级：count 置 0、树仍能构建（不抛给调用方）</li>
 *   <li>子分类的 count 会累加到父节点（合计口径）</li>
 * </ul>
 *
 * <p><b>已知盲区</b>：{@code del_flag} / {@code suspension_state} 的筛选与分组计数发生在
 * infrastructure 的 adapter 里，本类 mock 掉端口后无法覆盖，那部分由 adapter 侧的单测覆盖。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("CategoryApplicationService 分类树计数行为测试")
@Tag("dev")
@Tag("local")
class CategoryApplicationServiceCountTest {

    private static final Long CAT_A = 1L;
    private static final Long CAT_B = 2L;

    @Mock
    private CategoryRepository categoryRepository;

    @Mock
    private ProcessDefinitionQueryRepository processDefinitionQueryRepository;

    @Mock
    private InstInfoRepository instInfoRepository;

    @InjectMocks
    private CategoryApplicationService service;

    @BeforeEach
    void setUp() {
        when(categoryRepository.findAllActive()).thenReturn(List.of(
                category(CAT_A, "财务", null),
                category(CAT_B, "人事", null)));
    }

    private static Category category(Long id, String name, String parentId) {
        return Category.builder()
                .id(id)
                .categoryId("cat-" + id)
                .categoryName(name)
                .parentId(parentId)
                .sort(0)          // buildTreeMapWithCount 按 sort 排序，null 会 NPE
                .delFlag(0)
                .status(1)
                .build();
    }

    /** 从树里按分类ID取出 count 字段。 */
    @SuppressWarnings("unchecked")
    private static Object countOf(List<Map<String, Object>> tree, Long categoryId) {
        for (Map<String, Object> node : tree) {
            if (String.valueOf(categoryId).equals(String.valueOf(node.get("id")))) {
                return node.get("count");
            }
        }
        return null;
    }

    @Nested
    @DisplayName("getApplyCategoryTree：已部署流程数")
    class ApplyTreeCounts {

        @Test
        @DisplayName("端口返回的每个分类计数原样进入树")
        void should_use_port_counts() {
            when(processDefinitionQueryRepository.countDeployedGroupByCategory())
                    .thenReturn(Map.of("1", 3L, "2", 1L));

            List<Map<String, Object>> tree = service.getApplyCategoryTree();

            assertThat(countOf(tree, CAT_A)).isEqualTo(3L);
            assertThat(countOf(tree, CAT_B)).isEqualTo(1L);
        }

        @Test
        @DisplayName("端口返回空 map 时 count 置 0")
        void should_attach_zero_when_port_returns_empty() {
            when(processDefinitionQueryRepository.countDeployedGroupByCategory())
                    .thenReturn(Map.of());

            List<Map<String, Object>> tree = service.getApplyCategoryTree();

            assertThat(tree).hasSize(2);
            assertThat(countOf(tree, CAT_A)).isEqualTo(0L);
        }

        @Test
        @DisplayName("端口抛异常时降级：树仍返回、count 置 0、不抛给调用方")
        void should_degrade_when_port_fails() {
            when(processDefinitionQueryRepository.countDeployedGroupByCategory())
                    .thenThrow(new RuntimeException("db down"));

            List<Map<String, Object>> tree = service.getApplyCategoryTree();

            assertThat(tree).hasSize(2);
            assertThat(countOf(tree, CAT_A)).isEqualTo(0L);
        }

        @Test
        @DisplayName("子分类的 count 会累加到父节点（合计口径）")
        void should_sum_children_counts_into_parent() {
            when(categoryRepository.findAllActive()).thenReturn(List.of(
                    category(CAT_A, "财务", null),
                    category(CAT_B, "人事", "1")));
            when(processDefinitionQueryRepository.countDeployedGroupByCategory())
                    .thenReturn(Map.of("2", 1L));

            List<Map<String, Object>> tree = service.getApplyCategoryTree();

            assertThat(countOf(tree, CAT_A)).isEqualTo(1L);
        }
    }

    @Nested
    @DisplayName("getAllFlowCategoryTree：与 apply 同一份数据")
    class AllFlowTreeCounts {

        @Test
        @DisplayName("与 getApplyCategoryTree 口径一致（源码直接复用同一统计方法）")
        void should_share_deploy_counts_with_apply_tree() {
            when(processDefinitionQueryRepository.countDeployedGroupByCategory())
                    .thenReturn(Map.of("1", 1L, "2", 1L));

            List<Map<String, Object>> tree = service.getAllFlowCategoryTree();

            assertThat(countOf(tree, CAT_A)).isEqualTo(1L);
            assertThat(countOf(tree, CAT_B)).isEqualTo(1L);
        }
    }

    @Nested
    @DisplayName("getMonitorCategoryTree：实例数")
    class MonitorTreeCounts {

        @Test
        @DisplayName("每个有流程定义的分类都填同一个实例总数（固化源码现状）")
        void should_fill_same_instance_total_for_each_category() {
            when(processDefinitionQueryRepository.countActiveGroupByCategory())
                    .thenReturn(Map.of("1", 1L, "2", 1L));
            when(instInfoRepository.countNotDeleted()).thenReturn(7L);

            List<Map<String, Object>> tree = service.getMonitorCategoryTree();

            assertThat(countOf(tree, CAT_A)).isEqualTo(7L);
            assertThat(countOf(tree, CAT_B)).isEqualTo(7L);
        }

        @Test
        @DisplayName("查询抛异常时降级：count 置 0 且不查实例数")
        void should_degrade_when_query_fails() {
            when(processDefinitionQueryRepository.countActiveGroupByCategory())
                    .thenThrow(new RuntimeException("db down"));

            List<Map<String, Object>> tree = service.getMonitorCategoryTree();

            assertThat(tree).hasSize(2);
            assertThat(countOf(tree, CAT_A)).isEqualTo(0L);
            verify(instInfoRepository, never()).countNotDeleted();
        }
    }
}

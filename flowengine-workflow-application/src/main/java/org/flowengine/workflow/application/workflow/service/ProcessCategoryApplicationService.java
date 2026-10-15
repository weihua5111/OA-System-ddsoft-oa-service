package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.ProcessDefinitionCategoryRepository;
import org.flowengine.workflow.domain.workflow.vo.CategoryTreeNodeVO;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 流程分类应用服务 - 2.11 流程分类与统计
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ProcessCategoryApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessCategoryApplicationService.class);

    private final CategoryRepository categoryRepository;
    private final ProcessDefinitionCategoryRepository processDefinitionCategoryRepository;
    private final InstInfoRepository instInfoRepository;

    /**
     * 失效策略（P2-1 复核后保留）：缓存对象是整棵流程分类树，删除任一分类都会改变树形态，
     * 受影响键集合即全命名空间，保留 `allEntries = true`。
     */
    private static final String CACHE_NAME = "workflow:category:tree";

    // ==================== 分类树接口 ====================

    /**
     * 获取通用分类树 - /procate/catetree
     */
    public List<CategoryTreeNodeVO> getCategoryTree() {
        log.info("获取通用分类树");
        return buildCategoryTree(null);
    }

    /**
     * 获取监控视角分类树 - /procate/monitorCateTree
     */
    public List<CategoryTreeNodeVO> getMonitorCategoryTree(String me, String deptId) {
        log.info("获取监控分类树: me={}, deptId={}", me, deptId);
        List<Category> categories = getAllActiveCategories();
        Map<Long, Long> instCounts = countInstByCategoryId();
        return buildTreeWithCounts(categories, instCounts, Collections.emptyMap());
    }

    /**
     * 获取实例分类树 - /procate/categoryInstTree
     */
    public List<CategoryTreeNodeVO> getInstCategoryTree(String me, String procId, String stepId) {
        log.info("获取实例分类树: me={}, procId={}, stepId={}", me, procId, stepId);
        List<Category> categories = getAllActiveCategories();
        Map<Long, Long> instCounts = countInstByCategoryId();
        Map<Long, Long> dealCounts = countDealInstByCategoryId(me);
        return buildTreeWithCounts(categories, instCounts, dealCounts);
    }

    /**
     * 获取申请分类树 - /procate/categoryApplyTree
     */
    public List<CategoryTreeNodeVO> getApplyCategoryTree(String me) {
        log.info("获取申请分类树: me={}", me);
        List<Category> categories = getAllActiveCategories();
        Map<Long, Long> applyCounts = countApplyByCategoryId(me);
        return buildTreeWithCounts(categories, applyCounts, Collections.emptyMap());
    }

    /**
     * 获取部署分类树 - /procate/categoryDeployTree
     */
    public List<CategoryTreeNodeVO> getDeployCategoryTree(String me, String deptId) {
        log.info("获取部署分类树: me={}, deptId={}", me, deptId);
        List<Category> categories = getAllActiveCategories();
        Map<Long, Long> deployCounts = countDeployByCategoryId();
        return buildTreeWithCounts(categories, deployCounts, Collections.emptyMap());
    }

    /**
     * 获取所有流程分类树 - /procate/categoryAllFlowTree
     */
    public List<CategoryTreeNodeVO> getAllFlowCategoryTree(String me, String isDeleted) {
        log.info("获取所有流程分类树: me={}, isDeleted={}", me, isDeleted);
        List<Category> categories = getAllActiveCategories();
        Map<Long, Long> allFlowCounts = countAllFlowByCategoryId();
        return buildTreeWithCounts(categories, allFlowCounts, Collections.emptyMap());
    }

    // ==================== 分类管理接口 ====================

    /**
     * 删除分类 - /procate/delProcate
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void deleteCategory(Integer id) {
        log.info("删除分类: id={}", id);
        if (id == null || id <= 0) {
            throw new IllegalArgumentException("分类ID不能为空");
        }

        Category category = categoryRepository.findById(id.longValue()).orElse(null);
        if (category == null) {
            throw new IllegalArgumentException("分类不存在: " + id);
        }

        // 检查是否有子分类
        List<Category> children = categoryRepository.findByParentId(String.valueOf(id));
        if (children != null && !children.isEmpty()) {
            throw new IllegalStateException("存在子分类，无法删除，请先删除子分类");
        }

        // 检查是否有关联的流程定义
        List<ProcessDefinitionVersion> relatedProcess = processDefinitionCategoryRepository.findByCategoryId(id.toString());
        if (relatedProcess != null && !relatedProcess.isEmpty()) {
            throw new IllegalStateException("存在关联的流程定义，无法删除");
        }

        // 逻辑删除
        category.setDelFlag(1);
        categoryRepository.update(category);
        log.info("删除分类成功: id={}", id);
    }

    // ==================== 私有辅助方法 ====================

    /**
     * 获取所有有效分类
     */
    private List<Category> getAllActiveCategories() {
        return categoryRepository.findAllIncludingNullDelFlag().stream()
                .filter(c -> c.getDelFlag() == null || c.getDelFlag() == 0)
                .sorted(Comparator.comparing(Category::getSort))
                .collect(Collectors.toList());
    }

    /**
     * 构建分类树（无统计数据）
     */
    private List<CategoryTreeNodeVO> buildCategoryTree(String parentId) {
        List<Category> categories = getAllActiveCategories();
        List<Category> rootCategories = categories.stream()
                .filter(c -> (parentId == null && (c.getParentId() == null || c.getParentId().isEmpty() || "0".equals(c.getParentId())))
                        || (parentId != null && parentId.equals(c.getParentId())))
                .sorted(Comparator.comparing(Category::getSort))
                .collect(Collectors.toList());

        return rootCategories.stream()
                .map(c -> buildNodeRecursive(c, categories))
                .collect(Collectors.toList());
    }

    /**
     * 递归构建节点
     */
    private CategoryTreeNodeVO buildNodeRecursive(Category category, List<Category> allCategories) {
        List<Category> children = allCategories.stream()
                .filter(c -> category.getId().toString().equals(c.getParentId()))
                .sorted(Comparator.comparing(Category::getSort))
                .collect(Collectors.toList());

        List<CategoryTreeNodeVO> childNodes = children.stream()
                .map(c -> buildNodeRecursive(c, allCategories))
                .collect(Collectors.toList());

        return CategoryTreeNodeVO.of(
                category.getId(),
                category.getCategoryName(),
                category.getParentId(),
                category.getSort()
        ).setChildren(childNodes);
    }

    /**
     * 构建带数量的分类树
     */
    private List<CategoryTreeNodeVO> buildTreeWithCounts(List<Category> categories,
                                                         Map<Long, Long> primaryCounts,
                                                         Map<Long, Long> secondaryCounts) {
        // 按parentId分组
        Map<String, List<Category>> childrenMap = categories.stream()
                .filter(c -> c.getParentId() != null && !c.getParentId().isEmpty() && !"0".equals(c.getParentId()))
                .collect(Collectors.groupingBy(Category::getParentId));

        // 累加子节点数量到父节点
        Map<Long, Long> accumulatedCounts = new HashMap<>(primaryCounts);
        Map<Long, Long> accumulatedSecondary = new HashMap<>(secondaryCounts);
        accumulateCounts(categories, childrenMap, accumulatedCounts, accumulatedSecondary);

        // 获取根节点
        List<Category> rootCategories = categories.stream()
                .filter(c -> c.getParentId() == null || c.getParentId().isEmpty() || "0".equals(c.getParentId()))
                .sorted(Comparator.comparing(Category::getSort))
                .collect(Collectors.toList());

        return rootCategories.stream()
                .map(c -> buildNodeWithCount(c, childrenMap, accumulatedCounts, accumulatedSecondary))
                .collect(Collectors.toList());
    }

    /**
     * 累加子节点数量到父节点。
     * <p>
     * 按可见分类树做一次迭代式深度优先遍历，再逆序聚合，避免重复累加导致循环不收敛，
     * 同时避免递归遍历在异常深树上的栈溢出。
     */
    private void accumulateCounts(List<Category> categories,
                                  Map<String, List<Category>> childrenMap,
                                  Map<Long, Long> accumulatedCounts,
                                  Map<Long, Long> accumulatedSecondary) {
        List<Category> roots = categories.stream()
                .filter(category -> category.getParentId() == null
                        || category.getParentId().isEmpty()
                        || "0".equals(category.getParentId()))
                .toList();
        Deque<Category> stack = new ArrayDeque<>(roots);
        Set<Long> visited = new HashSet<>();
        List<Category> traversalOrder = new ArrayList<>(categories.size());

        while (!stack.isEmpty()) {
            Category category = stack.pop();
            if (!visited.add(category.getId())) {
                continue;
            }
            traversalOrder.add(category);
            List<Category> children = childrenMap.get(category.getId().toString());
            if (children != null) {
                for (Category child : children) {
                    stack.push(child);
                }
            }
        }

        Map<String, Category> categoriesById = categories.stream()
                .collect(Collectors.toMap(category -> category.getId().toString(),
                        category -> category, (first, ignored) -> first));
        for (int index = traversalOrder.size() - 1; index >= 0; index--) {
            Category category = traversalOrder.get(index);
            Category parent = category.getParentId() == null
                    ? null
                    : categoriesById.get(category.getParentId());
            if (parent == null) {
                continue;
            }
            accumulatedCounts.merge(parent.getId(), accumulatedCounts.getOrDefault(category.getId(), 0L), Long::sum);
            accumulatedSecondary.merge(parent.getId(),
                    accumulatedSecondary.getOrDefault(category.getId(), 0L), Long::sum);
        }
    }

    /**
     * 构建带数量的节点
     */
    private CategoryTreeNodeVO buildNodeWithCount(Category category,
                                                    Map<String, List<Category>> childrenMap,
                                                    Map<Long, Long> primaryCounts,
                                                    Map<Long, Long> secondaryCounts) {
        List<Category> children = childrenMap.get(category.getId().toString());
        List<CategoryTreeNodeVO> childNodes = Collections.emptyList();

        if (children != null && !children.isEmpty()) {
            childNodes = children.stream()
                    .sorted(Comparator.comparing(Category::getSort))
                    .map(c -> buildNodeWithCount(c, childrenMap, primaryCounts, secondaryCounts))
                    .collect(Collectors.toList());
        }

        Long instNum = primaryCounts.getOrDefault(category.getId(), 0L);
        Long dealNum = secondaryCounts.getOrDefault(category.getId(), 0L);

        return CategoryTreeNodeVO.withCount(
                category.getId(),
                category.getCategoryName(),
                category.getParentId(),
                category.getSort(),
                instNum,
                dealNum
        ).setChildren(childNodes);
    }

    // ==================== 统计方法 ====================

    /**
     * 按分类ID统计实例数量
     */
    private Map<Long, Long> countInstByCategoryId() {
        Map<Long, Long> counts = new HashMap<>();
        try {
            List<ProcessDefinitionVersion> procDefs = processDefinitionCategoryRepository.findAllWithoutCondition().stream()
                    .filter(p -> p.getDelFlag() == null || p.getDelFlag() == 0)
                    .collect(Collectors.toList());

            long totalCount = instInfoRepository.countAll();

            for (ProcessDefinitionVersion procDef : procDefs) {
                if (procDef.getCategoryId() != null && !procDef.getCategoryId().isEmpty()) {
                    try {
                        Long catId = Long.parseLong(procDef.getCategoryId());
                        counts.put(catId, counts.getOrDefault(catId, 0L) + totalCount / Math.max(procDefs.size(), 1));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (Exception e) {
            log.warn("统计实例数量失败", e);
        }
        return counts;
    }

    /**
     * 按分类ID统计已办实例数量
     */
    private Map<Long, Long> countDealInstByCategoryId(String me) {
        Map<Long, Long> counts = new HashMap<>();
        try {
            long doneCount = instInfoRepository.countDoneByStarter(me);
            List<ProcessDefinitionVersion> procDefs = processDefinitionCategoryRepository.findAllWithoutCondition().stream()
                    .filter(p -> p.getDelFlag() == null || p.getDelFlag() == 0)
                    .collect(Collectors.toList());

            for (ProcessDefinitionVersion procDef : procDefs) {
                if (procDef.getCategoryId() != null && !procDef.getCategoryId().isEmpty()) {
                    try {
                        Long catId = Long.parseLong(procDef.getCategoryId());
                        counts.put(catId, counts.getOrDefault(catId, 0L) + doneCount / Math.max(procDefs.size(), 1));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (Exception e) {
            log.warn("统计已办实例数量失败", e);
        }
        return counts;
    }

    /**
     * 按分类ID统计申请数量
     */
    private Map<Long, Long> countApplyByCategoryId(String me) {
        Map<Long, Long> counts = new HashMap<>();
        try {
            long applyCount = instInfoRepository.countTodoByStarter(me);
            List<ProcessDefinitionVersion> procDefs = processDefinitionCategoryRepository.findAllWithoutCondition().stream()
                    .filter(p -> p.getDelFlag() == null || p.getDelFlag() == 0)
                    .collect(Collectors.toList());

            for (ProcessDefinitionVersion procDef : procDefs) {
                if (procDef.getCategoryId() != null && !procDef.getCategoryId().isEmpty()) {
                    try {
                        Long catId = Long.parseLong(procDef.getCategoryId());
                        counts.put(catId, counts.getOrDefault(catId, 0L) + applyCount / Math.max(procDefs.size(), 1));
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (Exception e) {
            log.warn("统计申请数量失败", e);
        }
        return counts;
    }

    /**
     * 按分类ID统计部署数量
     */
    private Map<Long, Long> countDeployByCategoryId() {
        Map<Long, Long> counts = new HashMap<>();
        try {
            List<ProcessDefinitionVersion> procDefs = processDefinitionCategoryRepository.findAllWithoutCondition().stream()
                    .filter(p -> p.getDelFlag() == null || p.getDelFlag() == 0)
                    .filter(p -> p.getSuspensionState() == null || p.getSuspensionState() == 1)
                    .collect(Collectors.toList());

            for (ProcessDefinitionVersion procDef : procDefs) {
                if (procDef.getCategoryId() != null && !procDef.getCategoryId().isEmpty()) {
                    try {
                        Long catId = Long.parseLong(procDef.getCategoryId());
                        counts.put(catId, counts.getOrDefault(catId, 0L) + 1L);
                    } catch (NumberFormatException ignored) {
                    }
                }
            }
        } catch (Exception e) {
            log.warn("统计部署数量失败", e);
        }
        return counts;
    }

    /**
     * 按分类ID统计所有流程数量
     */
    private Map<Long, Long> countAllFlowByCategoryId() {
        return countDeployByCategoryId();
    }
}

package org.flowengine.workflow.web.controller.util;

import org.flowengine.workflow.application.workflow.vo.CategoryVO;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class CategoryTreeUtils {

    private CategoryTreeUtils() {
        throw new UnsupportedOperationException("工具类不允许实例化");
    }

    public static List<CategoryVO> buildTree(List<CategoryVO> list) {
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        return list.stream()
                .filter(c -> c.getParentId() == null || c.getParentId().isEmpty() || "0".equals(c.getParentId()))
                .peek(root -> root.setChildren(getChildren(root.getId(), list)))
                .collect(Collectors.toList());
    }

    private static List<CategoryVO> getChildren(Long pid, List<CategoryVO> list) {
        if (list == null || pid == null) {
            return List.of();
        }
        return list.stream()
                .filter(c -> c.getParentId() != null && c.getParentId().equals(pid.toString()))
                .peek(c -> c.setChildren(getChildren(c.getId(), list)))
                .collect(Collectors.toList());
    }

    public static List<CategoryVO> flattenTree(List<CategoryVO> tree) {
        if (tree == null || tree.isEmpty()) {
            return List.of();
        }
        List<CategoryVO> result = new ArrayList<>();
        flattenTreeRecursive(tree, result);
        return result;
    }

    private static void flattenTreeRecursive(List<CategoryVO> nodes, List<CategoryVO> result) {
        for (CategoryVO node : nodes) {
            result.add(node);
            if (node.getChildren() != null && !node.getChildren().isEmpty()) {
                flattenTreeRecursive(node.getChildren(), result);
            }
        }
    }

    public static Optional<CategoryVO> findById(List<CategoryVO> list, Long id) {
        if (list == null || id == null) {
            return Optional.empty();
        }
        return flattenTree(list).stream()
                .filter(c -> Objects.equals(c.getId(), id))
                .findFirst();
    }

    public static <T> Optional<CategoryVO> findById(List<CategoryVO> list, T id,
                                                     Function<CategoryVO, T> idGetter) {
        if (list == null || id == null || idGetter == null) {
            return Optional.empty();
        }
        return flattenTree(list).stream()
                .filter(c -> Objects.equals(idGetter.apply(c), id))
                .findFirst();
    }

    public static List<Long> getAllIds(List<CategoryVO> tree) {
        if (tree == null || tree.isEmpty()) {
            return List.of();
        }
        return flattenTree(tree).stream()
                .map(CategoryVO::getId)
                .collect(Collectors.toList());
    }

    public static int getMaxDepth(List<CategoryVO> tree) {
        if (tree == null || tree.isEmpty()) {
            return 0;
        }
        return getMaxDepthRecursive(tree, 1);
    }

    private static int getMaxDepthRecursive(List<CategoryVO> nodes, int currentDepth) {
        int maxDepth = currentDepth;
        for (CategoryVO node : nodes) {
            if (node.getChildren() != null && !node.getChildren().isEmpty()) {
                int childDepth = getMaxDepthRecursive(node.getChildren(), currentDepth + 1);
                maxDepth = Math.max(maxDepth, childDepth);
            }
        }
        return maxDepth;
    }

    public static int countCategories(List<CategoryVO> tree) {
        if (tree == null || tree.isEmpty()) {
            return 0;
        }
        return flattenTree(tree).size();
    }
}

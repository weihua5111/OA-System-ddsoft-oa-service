package org.flowengine.common.core.utils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 树构建工具类
 *
 * @author 陈伟华
 * @since JDK 25
 */
public class TreeBuildUtils {

    /**
     * 构建树结构
     */
    public static <T> List<T> buildTree(List<T> list, Object rootId, java.util.function.Function<T, Object> idGetter,
                                         java.util.function.Function<T, Object> parentIdGetter,
                                         java.util.function.Supplier<List<T>> childrenGetter,
                                         java.util.function.BiConsumer<T, List<T>> childrenSetter) {
        if (list == null || list.isEmpty()) {
            return new ArrayList<>();
        }

        Map<Object, List<T>> childrenMap = new HashMap<>();
        List<T> rootList = new ArrayList<>();

        // 按父ID分组
        for (T item : list) {
            Object parentId = parentIdGetter.apply(item);
            if (parentId == null || rootId.equals(parentId)) {
                rootList.add(item);
            } else {
                childrenMap.computeIfAbsent(parentId, k -> new ArrayList<>()).add(item);
            }
        }

        // 递归设置子节点
        setChildren(rootList, childrenMap, childrenGetter, childrenSetter);

        return rootList;
    }

    private static <T> void setChildren(List<T> list, Map<Object, List<T>> childrenMap,
                                         java.util.function.Supplier<List<T>> childrenGetter,
                                         java.util.function.BiConsumer<T, List<T>> childrenSetter) {
        for (T item : list) {
            Object id = null;
            List<T> children = childrenMap.get(id);
            if (children != null && !children.isEmpty()) {
                childrenSetter.accept(item, children);
                setChildren(children, childrenMap, childrenGetter, childrenSetter);
            } else {
                childrenSetter.accept(item, new ArrayList<>());
            }
        }
    }

    /**
     * 构建树结构（简化版）
     */
    public static <T> List<T> buildTree(List<T> list, Object rootId,
                                         java.util.function.Function<T, Object> idGetter,
                                         java.util.function.Function<T, Object> parentIdGetter) {
        return buildTree(list, rootId, idGetter, parentIdGetter,
            ArrayList::new, (item, children) -> {});
    }

    /**
     * 构建多根节点树结构
     */
    public static <T> List<T> buildMultiRoot(List<T> list, List<?> rootIds,
                                              java.util.function.Function<T, Object> idGetter,
                                              java.util.function.Function<T, Object> parentIdGetter,
                                              java.util.function.Supplier<List<T>> childrenGetter,
                                              java.util.function.BiConsumer<T, List<T>> childrenSetter) {
        if (list == null || list.isEmpty()) {
            return new ArrayList<>();
        }

        Map<Object, List<T>> childrenMap = new HashMap<>();
        List<T> rootList = new ArrayList<>();

        // 按父ID分组
        for (T item : list) {
            Object parentId = parentIdGetter.apply(item);
            boolean isRoot = rootIds.stream().anyMatch(rootId -> rootId.equals(parentId));
            if (isRoot) {
                rootList.add(item);
            } else {
                childrenMap.computeIfAbsent(parentId, k -> new ArrayList<>()).add(item);
            }
        }

        // 递归设置子节点
        setChildren(rootList, childrenMap, childrenGetter, childrenSetter);

        return rootList;
    }

    /**
     * 构建多根节点树结构（简化版）
     */
    public static <T> List<T> buildMultiRoot(List<T> list, List<?> rootIds,
                                              java.util.function.Function<T, Object> idGetter,
                                              java.util.function.Function<T, Object> parentIdGetter) {
        return buildMultiRoot(list, rootIds, idGetter, parentIdGetter,
            ArrayList::new, (item, children) -> {});
    }

    /**
     * 获取所有叶子节点
     */
    public static <T> List<T> getLeafNodes(List<T> list,
                                            java.util.function.Supplier<List<T>> childrenGetter) {
        List<T> leafNodes = new ArrayList<>();
        collectLeafNodes(list, childrenGetter, leafNodes);
        return leafNodes;
    }

    private static <T> void collectLeafNodes(List<T> list,
                                              java.util.function.Supplier<List<T>> childrenGetter,
                                              List<T> leafNodes) {
        if (list == null || list.isEmpty()) {
            return;
        }
        for (T item : list) {
            List<T> children = childrenGetter.get();
            if (children == null || children.isEmpty()) {
                leafNodes.add(item);
            } else {
                collectLeafNodes(children, childrenGetter, leafNodes);
            }
        }
    }

    /**
     * 获取所有祖先节点
     */
    public static <T> List<T> getAncestors(List<T> list, T target,
                                            java.util.function.Function<T, Object> idGetter,
                                            java.util.function.Function<T, Object> parentIdGetter) {
        List<T> ancestors = new ArrayList<>();
        Map<Object, T> nodeMap = list.stream().collect(Collectors.toMap(idGetter, node -> node, (a, b) -> a));

        T current = target;
        while (current != null) {
            Object parentId = parentIdGetter.apply(current);
            if (parentId == null) {
                break;
            }
            T parent = nodeMap.get(parentId);
            if (parent != null) {
                ancestors.add(parent);
                current = parent;
            } else {
                break;
            }
        }

        return ancestors;
    }

    /**
     * 获取所有子孙节点
     */
    public static <T> List<T> getDescendants(List<T> list, T target,
                                               java.util.function.Function<T, Object> idGetter,
                                               java.util.function.Function<T, Object> parentIdGetter,
                                               java.util.function.Supplier<List<T>> childrenGetter) {
        List<T> descendants = new ArrayList<>();
        collectDescendants(target, childrenGetter, descendants);
        return descendants;
    }

    private static <T> void collectDescendants(T target,
                                                 java.util.function.Supplier<List<T>> childrenGetter,
                                                 List<T> descendants) {
        List<T> children = childrenGetter.get();
        if (children != null && !children.isEmpty()) {
            descendants.addAll(children);
            for (T child : children) {
                collectDescendants(child, childrenGetter, descendants);
            }
        }
    }

    /**
     * 获取节点深度
     */
    public static <T> int getDepth(T node, java.util.function.Function<T, Object> parentIdGetter,
                                    java.util.function.Supplier<List<T>> childrenGetter,
                                    java.util.function.Function<T, Object> idGetter,
                                    java.util.function.Function<Object, T> idToNodeGetter) {
        int depth = 0;
        T current = node;
        while (current != null) {
            Object parentId = parentIdGetter.apply(current);
            if (parentId == null) {
                break;
            }
            T parent = idToNodeGetter.apply(parentId);
            if (parent == null) {
                break;
            }
            depth++;
            current = parent;
        }
        return depth;
    }

    /**
     * 获取树高度
     */
    public static <T> int getHeight(List<T> list, java.util.function.Supplier<List<T>> childrenGetter) {
        if (list == null || list.isEmpty()) {
            return 0;
        }
        int maxHeight = 0;
        for (T node : list) {
            List<T> children = childrenGetter.get();
            int childHeight = getHeight(children, childrenGetter);
            maxHeight = Math.max(maxHeight, childHeight + 1);
        }
        return maxHeight;
    }
}

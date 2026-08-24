package org.flowengine.application.oa.menu.util;

import org.flowengine.application.oa.menu.dto.OaMenuDetailDTO;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 菜单DTO工具类
 * <p>
 * 提供菜单树相关操作，包括扁平化、构建树形结构等
 *
 * @author ChenWeihua
 */
public final class MenuTreeUtils {

    private MenuTreeUtils() {
        throw new UnsupportedOperationException("工具类不允许实例化");
    }

    /**
     * 将菜单树扁平化
     *
     * @param tree 菜单树
     * @return 扁平化的菜单列表
     */
    public static List<OaMenuDetailDTO> flattenMenuTree(List<OaMenuDetailDTO> tree) {
        if (tree == null || tree.isEmpty()) {
            return List.of();
        }

        List<OaMenuDetailDTO> result = new ArrayList<>();
        flattenMenuTreeRecursive(tree, result);
        return result;
    }

    private static void flattenMenuTreeRecursive(List<OaMenuDetailDTO> nodes,
                                                List<OaMenuDetailDTO> result) {
        for (OaMenuDetailDTO menu : nodes) {
            result.add(menu);
            if (menu.children() != null && !menu.children().isEmpty()) {
                flattenMenuTreeRecursive(menu.children(), result);
            }
        }
    }

    /**
     * 根据菜单ID列表过滤菜单树
     *
     * @param tree       菜单树
     * @param menuIds    菜单ID列表
     * @return 过滤后的菜单列表
     */
    public static List<OaMenuDetailDTO> filterByMenuIds(List<OaMenuDetailDTO> tree, List<Long> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            return List.of();
        }
        return flattenMenuTree(tree).stream()
                .filter(menu -> menuIds.contains(menu.menuId()))
                .collect(Collectors.toList());
    }

    /**
     * 根据菜单ID查找菜单
     *
     * @param tree   菜单树
     * @param menuId 菜单ID
     * @return 菜单DTO
     */
    public static Optional<OaMenuDetailDTO> findByMenuId(List<OaMenuDetailDTO> tree, Long menuId) {
        if (tree == null || menuId == null) {
            return Optional.empty();
        }
        return flattenMenuTree(tree).stream()
                .filter(menu -> Objects.equals(menu.menuId(), menuId))
                .findFirst();
    }

    /**
     * 根据ID查找菜单（泛型版本，支持自定义ID获取方式）
     *
     * @param tree       菜单树
     * @param id         要查找的ID
     * @param idGetter   ID获取函数
     * @return 菜单DTO
     */
    public static <T> Optional<OaMenuDetailDTO> findById(List<OaMenuDetailDTO> tree, T id,
                                                        Function<OaMenuDetailDTO, T> idGetter) {
        if (tree == null || id == null || idGetter == null) {
            return Optional.empty();
        }
        return flattenMenuTree(tree).stream()
                .filter(menu -> Objects.equals(idGetter.apply(menu), id))
                .findFirst();
    }

    /**
     * 获取所有菜单ID
     *
     * @param tree 菜单树
     * @return 菜单ID列表
     */
    public static List<Long> getAllMenuIds(List<OaMenuDetailDTO> tree) {
        if (tree == null || tree.isEmpty()) {
            return List.of();
        }
        return flattenMenuTree(tree).stream()
                .map(OaMenuDetailDTO::menuId)
                .collect(Collectors.toList());
    }

    /**
     * 获取菜单树的最大深度
     *
     * @param tree 菜单树
     * @return 最大深度（根节点为1）
     */
    public static int getMaxDepth(List<OaMenuDetailDTO> tree) {
        if (tree == null || tree.isEmpty()) {
            return 0;
        }
        return getMaxDepthRecursive(tree, 1);
    }

    private static int getMaxDepthRecursive(List<OaMenuDetailDTO> nodes, int currentDepth) {
        int maxDepth = currentDepth;
        for (OaMenuDetailDTO node : nodes) {
            if (node.children() != null && !node.children().isEmpty()) {
                int childDepth = getMaxDepthRecursive(node.children(), currentDepth + 1);
                maxDepth = Math.max(maxDepth, childDepth);
            }
        }
        return maxDepth;
    }

    /**
     * 统计菜单总数
     *
     * @param tree 菜单树
     * @return 菜单总数
     */
    public static int countMenus(List<OaMenuDetailDTO> tree) {
        if (tree == null || tree.isEmpty()) {
            return 0;
        }
        return flattenMenuTree(tree).size();
    }
}

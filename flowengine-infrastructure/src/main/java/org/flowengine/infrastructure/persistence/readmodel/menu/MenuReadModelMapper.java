package org.flowengine.infrastructure.persistence.readmodel.menu;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.domain.readmodel.menu.MenuQueryCondition;

import java.util.List;

/**
 * 菜单读模型 MyBatis Mapper
 * <p>
 * 所有查询方法针对读模型优化：
 * - JOIN 预填充关联数据，消除 N+1
 * - 批量查询支持
 * - 分页查询支持
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务104
 */
@Mapper
public interface MenuReadModelMapper {

    // ==================== 按 ID 查询 ====================

    org.flowengine.domain.readmodel.menu.MenuReadModel selectById(@Param("menuId") Long menuId);

    List<org.flowengine.domain.readmodel.menu.MenuReadModel> selectByIds(@Param("menuIds") List<Long> menuIds);

    // ==================== 按业务字段查询 ====================

    List<org.flowengine.domain.readmodel.menu.MenuReadModel> selectByParentId(@Param("parentId") Long parentId);

    org.flowengine.domain.readmodel.menu.MenuReadModel selectByName(@Param("menuName") String menuName);

    List<org.flowengine.domain.readmodel.menu.MenuReadModel> selectByStatus(@Param("status") String status);

    List<org.flowengine.domain.readmodel.menu.MenuReadModel> selectByTenantId(@Param("tenantId") String tenantId);

    // ==================== 树形查询 ====================

    List<org.flowengine.domain.readmodel.menu.MenuReadModel> selectByParentIdAndDescendants(@Param("menuId") Long menuId);

    List<org.flowengine.domain.readmodel.menu.MenuReadModel> selectFullTree(@Param("tenantId") String tenantId);

    List<org.flowengine.domain.readmodel.menu.MenuReadModel> selectLeafMenus(@Param("tenantId") String tenantId);

    // ==================== 权限相关查询 ====================

    List<org.flowengine.domain.readmodel.menu.MenuReadModel> selectByPerms(@Param("perms") String perms);

    List<org.flowengine.domain.readmodel.menu.MenuReadModel> selectMenuTreeByUserId(@Param("userId") Long userId);

    // ==================== 条件查询 ====================

    List<org.flowengine.domain.readmodel.menu.MenuReadModel> selectList(@Param("condition") MenuQueryCondition condition);

    long count(@Param("condition") MenuQueryCondition condition);
}

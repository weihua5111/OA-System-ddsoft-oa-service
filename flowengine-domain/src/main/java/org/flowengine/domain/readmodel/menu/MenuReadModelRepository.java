package org.flowengine.domain.readmodel.menu;

import java.util.List;
import java.util.Optional;
import org.flowengine.common.result.PageResult;

/**
 * 菜单读模型仓储接口
 *
 * @author 陈伟华
 * @note 20260410-新增：菜单读模型仓储
 */
public interface MenuReadModelRepository {

    Optional<MenuReadModel> findById(Long menuId);

    List<MenuReadModel> findByIds(List<Long> menuIds);

    List<MenuReadModel> findByParentId(Long parentId);

    List<MenuReadModel> findByName(String menuName);

    Optional<MenuReadModel> findByNameOpt(String menuName);

    List<MenuReadModel> findByStatus(String status);

    List<MenuReadModel> findByTenantId(String tenantId);

    List<MenuReadModel> findByParentIdAndDescendants(Long menuId);

    List<MenuReadModel> findFullTree(String tenantId);

    List<MenuReadModel> findLeafMenus(String tenantId);

    List<MenuReadModel> findByPerms(String perms);

    List<MenuReadModel> findByUserId(Long userId);

    PageResult<MenuReadModel> findPage(MenuQueryCondition condition, int pageNum, int pageSize);

    long count(MenuQueryCondition condition);

    List<MenuReadModel> findList(MenuQueryCondition condition);
}

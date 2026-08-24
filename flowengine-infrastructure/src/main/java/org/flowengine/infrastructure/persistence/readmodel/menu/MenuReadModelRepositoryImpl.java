package org.flowengine.infrastructure.persistence.readmodel.menu;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.result.PageResult;
import org.flowengine.domain.readmodel.menu.MenuQueryCondition;
import org.flowengine.domain.readmodel.menu.MenuReadModel;
import org.flowengine.domain.readmodel.menu.MenuReadModelRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 菜单读模型仓储实现
 * <p>
 * 20260409-新增：CQRS 读端实现，所有方法仅查询 ReadModel，不涉及任何写操作。
 *
 * @author 陈伟华
 * @since 2026-04-09 阶段B-任务104
 */
@Slf4j
@Repository("menuReadModelRepository")
@RequiredArgsConstructor
public class MenuReadModelRepositoryImpl implements MenuReadModelRepository {

    private final MenuReadModelMapper baseMapper;

    // ==================== 按 ID 查询 ====================

    @Override
    public Optional<MenuReadModel> findById(Long menuId) {
        return Optional.ofNullable(baseMapper.selectById(menuId));
    }

    @Override
    public List<MenuReadModel> findByIds(List<Long> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            return List.of();
        }
        return baseMapper.selectByIds(menuIds);
    }

    // ==================== 按业务字段查询 ====================

    @Override
    public List<MenuReadModel> findByParentId(Long parentId) {
        return baseMapper.selectByParentId(parentId);
    }

    @Override
    public List<MenuReadModel> findByName(String menuName) {
        MenuReadModel result = baseMapper.selectByName(menuName);
        return result != null ? List.of(result) : List.of();
    }

    @Override
    public Optional<MenuReadModel> findByNameOpt(String menuName) {
        return Optional.ofNullable(baseMapper.selectByName(menuName));
    }

    @Override
    public List<MenuReadModel> findByStatus(String status) {
        return baseMapper.selectByStatus(status);
    }

    @Override
    public List<MenuReadModel> findByTenantId(String tenantId) {
        return baseMapper.selectByTenantId(tenantId);
    }

    // ==================== 树形查询 ====================

    @Override
    public List<MenuReadModel> findByParentIdAndDescendants(Long menuId) {
        return baseMapper.selectByParentIdAndDescendants(menuId);
    }

    @Override
    public List<MenuReadModel> findFullTree(String tenantId) {
        return baseMapper.selectFullTree(tenantId);
    }

    @Override
    public List<MenuReadModel> findLeafMenus(String tenantId) {
        return baseMapper.selectLeafMenus(tenantId);
    }

    // ==================== 权限相关查询 ====================

    @Override
    public List<MenuReadModel> findByPerms(String perms) {
        return baseMapper.selectByPerms(perms);
    }

    @Override
    public List<MenuReadModel> findByUserId(Long userId) {
        return baseMapper.selectMenuTreeByUserId(userId);
    }

    // ==================== 分页 & 条件查询 ====================

    @Override
    public PageResult<MenuReadModel> findPage(MenuQueryCondition condition, int pageNum, int pageSize) {
        List<MenuReadModel> records = baseMapper.selectList(condition);
        long total = baseMapper.count(condition);
        return PageResult.of(records, total, pageNum, pageSize);
    }

    @Override
    public List<MenuReadModel> findList(MenuQueryCondition condition) {
        return baseMapper.selectList(condition);
    }

    @Override
    public long count(MenuQueryCondition condition) {
        return baseMapper.count(condition);
    }
}

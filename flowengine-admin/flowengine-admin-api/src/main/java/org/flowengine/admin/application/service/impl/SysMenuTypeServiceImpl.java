package org.flowengine.admin.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.service.SysMenuTypeService;
import org.flowengine.admin.domain.entity.SysMenuType;
import org.flowengine.admin.infrastructure.mapper.SysMenuTypeMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 菜单类型服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysMenuTypeServiceImpl implements SysMenuTypeService {

    private final SysMenuTypeMapper sysMenuTypeMapper;

    @Override
    public List<SysMenuType> list() {
        LambdaQueryWrapper<SysMenuType> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByAsc(SysMenuType::getOrderNum);
        return sysMenuTypeMapper.selectList(wrapper);
    }

    @Override
    public List<SysMenuType> getAllMenuTypes() {
        return list();
    }

    @Override
    // 20260527-陈伟华-设置默认菜单：移除缓存以确保数据一致性，添加id升序作为二级排序确保顺序稳定
    public List<SysMenuType> getNormalMenuTypes() {
        LambdaQueryWrapper<SysMenuType> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysMenuType::getStatus, "1")
               .orderByAsc(SysMenuType::getOrderNum)
               .orderByAsc(SysMenuType::getId);  // 20260527-二级排序确保顺序稳定
        return sysMenuTypeMapper.selectList(wrapper);
    }

    @Override
    public SysMenuType getById(Long id) {
        return sysMenuTypeMapper.selectById(id);
    }

    @Override
    public SysMenuType getMenuTypeById(Long id) {
        return getById(id);
    }

    @Override
    // 20260816-性能优化-陈伟华：默认菜单类型接口（/fe/sys/menu/type/default）在每次页面加载都会被调用，
    // 属于高频读且结果只随"默认类型变更"而变。这里将其纳入 sysMenuType 缓存（key='default'）。
    // 失效时机：所有写操作（add/update/delete/setDefault/copy）均已 @CacheEvict(allEntries=true)，
    // 并在 MenuCompatController 的兼容写接口（前端实际写路径）上补充了同类 @CacheEvict，保证"后台数据更新后缓存及时刷新"。
    @Cacheable(value = "sysMenuType", key = "'default'")
    public SysMenuType getDefaultMenuType() {
        LambdaQueryWrapper<SysMenuType> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysMenuType::getIsDefault, "1")
               .eq(SysMenuType::getStatus, "1")
               .orderByAsc(SysMenuType::getOrderNum)
               .last("LIMIT 1");
        return sysMenuTypeMapper.selectOne(wrapper);
    }

    @Override
    public SysMenuType getByCode(String code) {
        LambdaQueryWrapper<SysMenuType> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysMenuType::getCode, code);
        return sysMenuTypeMapper.selectOne(wrapper);
    }

    @Override
    public boolean checkNameUnique(String name, Long excludeId) {
        LambdaQueryWrapper<SysMenuType> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysMenuType::getName, name);
        if (excludeId != null) {
            wrapper.ne(SysMenuType::getId, excludeId);
        }
        return sysMenuTypeMapper.selectCount(wrapper) == 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public boolean addMenuType(SysMenuType menuType) {
        return sysMenuTypeMapper.insert(menuType) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public boolean updateMenuType(SysMenuType menuType) {
        return sysMenuTypeMapper.updateById(menuType) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public boolean deleteMenuType(Long id) {
        return sysMenuTypeMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public boolean deleteMenuTypes(List<Long> ids) {
        return sysMenuTypeMapper.deleteBatchIds(ids) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public boolean setDefault(Long id) {
        log.info("[setDefault] Start setting default menu type, id={}", id);

        // 20260527-使用 LambdaQueryWrapper 查询，兼容 type_id 字段名
        LambdaQueryWrapper<SysMenuType> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(SysMenuType::getId, id);
        log.info("[setDefault] SQL: SELECT * FROM sys_menu_type WHERE id = {}", id);
        SysMenuType menuType = sysMenuTypeMapper.selectOne(queryWrapper);
        log.info("[setDefault] selectOne result: {}", menuType);

        if (menuType == null) {
            // 20260527-尝试用 type_id 字段名查询（直接用SQL片段）
            log.warn("[setDefault] Menu type not found by id, trying raw SQL");
            List<SysMenuType> list = sysMenuTypeMapper.selectList(new LambdaQueryWrapper<SysMenuType>()
                .apply("type_id = {0}", id));
            log.info("[setDefault] selectList by type_id result: {}", list);
            if (list != null && !list.isEmpty()) {
                menuType = list.get(0);
            } else {
                log.warn("[setDefault] Menu type not found, id={}", id);
                return false;
            }
        }
        // 先清空所有菜单类型的默认状态
        log.info("[setDefault] Resetting all menu types is_default to 0");
        SysMenuType updateReset = new SysMenuType();
        updateReset.setIsDefault("0");
        int resetCount = sysMenuTypeMapper.update(updateReset, new LambdaQueryWrapper<SysMenuType>());
        log.info("[setDefault] Reset {} menu types", resetCount);

        // 设置新的默认
        log.info("[setDefault] Setting menu type {} is_default to 1", id);
        SysMenuType updateSet = new SysMenuType();
        updateSet.setId(id);
        updateSet.setIsDefault("1");
        int updateCount = sysMenuTypeMapper.updateById(updateSet);
        log.info("[setDefault] Update result: affected rows={}", updateCount);
        return updateCount > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(value = "sysMenuType", allEntries = true)
    public Long copyMenuType(Long sourceId, String newName) {
        SysMenuType sourceType = sysMenuTypeMapper.selectById(sourceId);
        if (sourceType == null) {
            return null;
        }

        SysMenuType newType = new SysMenuType();
        newType.setName(newName);
        newType.setCode(null);
        newType.setStatus("1");
        newType.setIsDefault("0");
        newType.setCreateBy(sourceType.getCreateBy());
        newType.setOrderNum(sourceType.getOrderNum());
        newType.setDescription(sourceType.getDescription());
        newType.setColor(sourceType.getColor());
        newType.setIconPath(sourceType.getIconPath());
        sysMenuTypeMapper.insert(newType);

        return newType.getId();
    }
}

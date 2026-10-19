package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemContextmenuConfigBo;
import org.flowengine.app.web.domain.entity.SystemContextmenuConfig;
import org.flowengine.app.web.domain.vo.SystemContextmenuConfigVo;
import org.flowengine.app.web.mapper.SystemContextmenuConfigMapper;
import org.flowengine.app.web.service.ISystemContextmenuConfigService;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 右键菜单配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemContextmenuConfigServiceImpl extends ServiceImpl<SystemContextmenuConfigMapper, SystemContextmenuConfig>
    implements ISystemContextmenuConfigService {

    @Override
    public Long create(SystemContextmenuConfigBo bo) {
        SystemContextmenuConfig entity = convertToEntity(bo);
        entity.setTenantId(StringUtils.hasText(LoginHelper.getTenantId()) ? Long.valueOf(LoginHelper.getTenantId()) : null);
        entity.setCreateUser(LoginHelper.getUserIdStr());
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(SystemContextmenuConfigBo bo) {
        if (bo.getId() == null) return false;
        SystemContextmenuConfig entity = convertToEntity(bo);
        entity.setUpdateUser(LoginHelper.getUserIdStr());
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public SystemContextmenuConfigVo get(Long id) {
        return convertToVo(baseMapper.selectById(id));
    }

    @Override
    public List<SystemContextmenuConfigVo> queryPage(SystemContextmenuConfigBo bo) {
        LambdaQueryWrapper<SystemContextmenuConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(SystemContextmenuConfig::getName, bo.getName());
        }
        wrapper.orderByDesc(SystemContextmenuConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemContextmenuConfigVo getMatched(String userId, String deptId, String roleId) {
        LambdaQueryWrapper<SystemContextmenuConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemContextmenuConfig::getEnabled, 1);
        // 作用域条件按实传参数动态拼接：原实现三个 or() 为无条件调用，
        // 任一参数缺省时拼出「AND (like ? OR )」悬空语法，SQL 直接报错
        if (StringUtils.hasText(userId) || StringUtils.hasText(deptId) || StringUtils.hasText(roleId)) {
            wrapper.and(w -> {
                boolean first = true;
                if (StringUtils.hasText(userId)) {
                    w.nested(x -> x.like(SystemContextmenuConfig::getEffectiveUser, userId));
                    first = false;
                }
                if (StringUtils.hasText(deptId)) {
                    if (!first) w.or();
                    w.nested(x -> x.like(SystemContextmenuConfig::getEffectiveDepartment, deptId));
                    first = false;
                }
                if (StringUtils.hasText(roleId)) {
                    if (!first) w.or();
                    w.nested(x -> x.like(SystemContextmenuConfig::getEffectiveRole, roleId));
                }
            });
        } else {
            // 三参数全空：原实现会拼出空括号非法 SQL。语义上无任何作用域可匹配，
            // 与前端约定一致返回 null（02 文档：接口失败返回 data=null 走前端兜底）
            return null;
        }
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    @Override
    public boolean saveOrUpdateForCurrentUser(SystemContextmenuConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemContextmenuConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemContextmenuConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemContextmenuConfig::getEnabled, 1);
        SystemContextmenuConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            copyBoToEntity(bo, existing);
            existing.setUpdateUser(String.valueOf(userId));
            return baseMapper.updateById(existing) > 0;
        } else {
            SystemContextmenuConfig entity = new SystemContextmenuConfig();
            copyBoToEntity(bo, entity);
            entity.setEffectiveUser(String.valueOf(userId));
            entity.setEnabled(1);
            entity.setTenantId(StringUtils.hasText(LoginHelper.getTenantId()) ? Long.valueOf(LoginHelper.getTenantId()) : null);
            entity.setCreateUser(String.valueOf(userId));
            return baseMapper.insert(entity) > 0;
        }
    }

    @Override
    public SystemContextmenuConfigVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemContextmenuConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemContextmenuConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemContextmenuConfig::getEnabled, 1);
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    private SystemContextmenuConfig convertToEntity(SystemContextmenuConfigBo bo) {
        SystemContextmenuConfig entity = new SystemContextmenuConfig();
        entity.setId(bo.getId());
        entity.setName(bo.getName());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setCustomContextMenu(bo.getCustomContextMenu());
        entity.setContextMenuItems(bo.getContextMenuItems() != null ? JsonUtils.toJsonString(bo.getContextMenuItems()) : null);
        entity.setCustomContextMenuItems(bo.getCustomContextMenuItems() != null ? JsonUtils.toJsonString(bo.getCustomContextMenuItems()) : null);
        entity.setExcludedPages(bo.getExcludedPages() != null ? JsonUtils.toJsonString(bo.getExcludedPages()) : null);
        return entity;
    }

    private void copyBoToEntity(SystemContextmenuConfigBo bo, SystemContextmenuConfig entity) {
        entity.setName(bo.getName());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setCustomContextMenu(bo.getCustomContextMenu());
        entity.setContextMenuItems(bo.getContextMenuItems() != null ? JsonUtils.toJsonString(bo.getContextMenuItems()) : null);
        entity.setCustomContextMenuItems(bo.getCustomContextMenuItems() != null ? JsonUtils.toJsonString(bo.getCustomContextMenuItems()) : null);
        entity.setExcludedPages(bo.getExcludedPages() != null ? JsonUtils.toJsonString(bo.getExcludedPages()) : null);
    }

    private SystemContextmenuConfigVo convertToVo(SystemContextmenuConfig entity) {
        if (entity == null) return null;
        SystemContextmenuConfigVo vo = new SystemContextmenuConfigVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setEffectiveUser(entity.getEffectiveUser());
        vo.setEffectiveDepartment(entity.getEffectiveDepartment());
        vo.setEffectiveRole(entity.getEffectiveRole());
        vo.setEnabled(entity.getEnabled());
        vo.setCustomContextMenu(entity.getCustomContextMenu());
        vo.setTenantId(entity.getTenantId());
        try {
            if (StringUtils.hasText(entity.getContextMenuItems())) {
                vo.setContextMenuItems(JsonUtils.parseObject(entity.getContextMenuItems(), Object.class));
            }
            if (StringUtils.hasText(entity.getCustomContextMenuItems())) {
                vo.setCustomContextMenuItems(JsonUtils.parseObject(entity.getCustomContextMenuItems(), Object.class));
            }
            if (StringUtils.hasText(entity.getExcludedPages())) {
                vo.setExcludedPages(JsonUtils.parseObject(entity.getExcludedPages(), Object.class));
            }
        } catch (Exception e) {
            log.trace("Failed to parse JSON fields", e);
        }
        if (entity.getCreateTime() != null) vo.setCreateTime(entity.getCreateTime().toString());
        if (entity.getUpdateTime() != null) vo.setUpdateTime(entity.getUpdateTime().toString());
        return vo;
    }

    private List<SystemContextmenuConfigVo> convertToVoList(List<SystemContextmenuConfig> list) {
        List<SystemContextmenuConfigVo> voList = new ArrayList<>();
        for (SystemContextmenuConfig e : list) {
            voList.add(convertToVo(e));
        }
        return voList;
    }
}

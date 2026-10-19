package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemBlacklistWhitelistConfigBo;
import org.flowengine.app.web.domain.entity.SystemBlacklistWhitelistConfig;
import org.flowengine.app.web.domain.vo.SystemBlacklistWhitelistConfigVo;
import org.flowengine.app.web.mapper.SystemBlacklistWhitelistConfigMapper;
import org.flowengine.app.web.service.ISystemBlacklistWhitelistConfigService;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 黑白名单配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemBlacklistWhitelistConfigServiceImpl extends ServiceImpl<SystemBlacklistWhitelistConfigMapper, SystemBlacklistWhitelistConfig>
    implements ISystemBlacklistWhitelistConfigService {

    @Override
    public Long create(SystemBlacklistWhitelistConfigBo bo) {
        SystemBlacklistWhitelistConfig entity = convertToEntity(bo);
        entity.setTenantId(StringUtils.hasText(LoginHelper.getTenantId()) ? Long.valueOf(LoginHelper.getTenantId()) : null);
        entity.setCreateUser(LoginHelper.getUserIdStr());
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(SystemBlacklistWhitelistConfigBo bo) {
        if (bo.getId() == null) return false;
        SystemBlacklistWhitelistConfig entity = convertToEntity(bo);
        entity.setUpdateUser(LoginHelper.getUserIdStr());
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public SystemBlacklistWhitelistConfigVo get(Long id) {
        return convertToVo(baseMapper.selectById(id));
    }

    @Override
    public List<SystemBlacklistWhitelistConfigVo> queryPage(SystemBlacklistWhitelistConfigBo bo) {
        LambdaQueryWrapper<SystemBlacklistWhitelistConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(SystemBlacklistWhitelistConfig::getName, bo.getName());
        }
        wrapper.orderByDesc(SystemBlacklistWhitelistConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemBlacklistWhitelistConfigVo getMatched(String userId, String deptId, String roleId) {
        LambdaQueryWrapper<SystemBlacklistWhitelistConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBlacklistWhitelistConfig::getEnabled, 1);
        // 作用域条件按实传参数动态拼接：原实现三个 or() 为无条件调用，
        // 任一参数缺省时拼出「AND (like ? OR )」悬空语法，SQL 直接报错
        if (StringUtils.hasText(userId) || StringUtils.hasText(deptId) || StringUtils.hasText(roleId)) {
            wrapper.and(w -> {
                boolean first = true;
                if (StringUtils.hasText(userId)) {
                    w.nested(x -> x.like(SystemBlacklistWhitelistConfig::getEffectiveUser, userId));
                    first = false;
                }
                if (StringUtils.hasText(deptId)) {
                    if (!first) w.or();
                    w.nested(x -> x.like(SystemBlacklistWhitelistConfig::getEffectiveDepartment, deptId));
                    first = false;
                }
                if (StringUtils.hasText(roleId)) {
                    if (!first) w.or();
                    w.nested(x -> x.like(SystemBlacklistWhitelistConfig::getEffectiveRole, roleId));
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
    public boolean saveOrUpdateForCurrentUser(SystemBlacklistWhitelistConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemBlacklistWhitelistConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBlacklistWhitelistConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemBlacklistWhitelistConfig::getEnabled, 1);
        SystemBlacklistWhitelistConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            copyBoToEntity(bo, existing);
            existing.setUpdateUser(String.valueOf(userId));
            return baseMapper.updateById(existing) > 0;
        } else {
            SystemBlacklistWhitelistConfig entity = new SystemBlacklistWhitelistConfig();
            copyBoToEntity(bo, entity);
            entity.setEffectiveUser(String.valueOf(userId));
            entity.setEnabled(1);
            entity.setTenantId(StringUtils.hasText(LoginHelper.getTenantId()) ? Long.valueOf(LoginHelper.getTenantId()) : null);
            entity.setCreateUser(String.valueOf(userId));
            return baseMapper.insert(entity) > 0;
        }
    }

    @Override
    public SystemBlacklistWhitelistConfigVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemBlacklistWhitelistConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBlacklistWhitelistConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemBlacklistWhitelistConfig::getEnabled, 1);
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    private SystemBlacklistWhitelistConfig convertToEntity(SystemBlacklistWhitelistConfigBo bo) {
        SystemBlacklistWhitelistConfig entity = new SystemBlacklistWhitelistConfig();
        entity.setId(bo.getId());
        entity.setName(bo.getName());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setBlacklist(bo.getBlacklist() != null ? JsonUtils.toJsonString(bo.getBlacklist()) : null);
        entity.setWhitelist(bo.getWhitelist() != null ? JsonUtils.toJsonString(bo.getWhitelist()) : null);
        return entity;
    }

    private void copyBoToEntity(SystemBlacklistWhitelistConfigBo bo, SystemBlacklistWhitelistConfig entity) {
        entity.setName(bo.getName());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setBlacklist(bo.getBlacklist() != null ? JsonUtils.toJsonString(bo.getBlacklist()) : null);
        entity.setWhitelist(bo.getWhitelist() != null ? JsonUtils.toJsonString(bo.getWhitelist()) : null);
    }

    private SystemBlacklistWhitelistConfigVo convertToVo(SystemBlacklistWhitelistConfig entity) {
        if (entity == null) return null;
        SystemBlacklistWhitelistConfigVo vo = new SystemBlacklistWhitelistConfigVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setEffectiveUser(entity.getEffectiveUser());
        vo.setEffectiveDepartment(entity.getEffectiveDepartment());
        vo.setEffectiveRole(entity.getEffectiveRole());
        vo.setEnabled(entity.getEnabled());
        vo.setTenantId(entity.getTenantId());
        if (StringUtils.hasText(entity.getBlacklist())) {
            try {
                vo.setBlacklist(JsonUtils.parseObject(entity.getBlacklist(), Object.class));
            } catch (Exception e) {
                vo.setBlacklist(entity.getBlacklist());
            }
        }
        if (StringUtils.hasText(entity.getWhitelist())) {
            try {
                vo.setWhitelist(JsonUtils.parseObject(entity.getWhitelist(), Object.class));
            } catch (Exception e) {
                vo.setWhitelist(entity.getWhitelist());
            }
        }
        if (entity.getCreateTime() != null) vo.setCreateTime(entity.getCreateTime().toString());
        if (entity.getUpdateTime() != null) vo.setUpdateTime(entity.getUpdateTime().toString());
        return vo;
    }

    private List<SystemBlacklistWhitelistConfigVo> convertToVoList(List<SystemBlacklistWhitelistConfig> list) {
        List<SystemBlacklistWhitelistConfigVo> voList = new ArrayList<>();
        for (SystemBlacklistWhitelistConfig entity : list) {
            voList.add(convertToVo(entity));
        }
        return voList;
    }
}

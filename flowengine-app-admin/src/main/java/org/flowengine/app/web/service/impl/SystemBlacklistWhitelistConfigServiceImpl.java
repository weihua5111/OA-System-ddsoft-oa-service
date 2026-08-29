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
        entity.setCreateUser(String.valueOf(LoginHelper.getUserId()));
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(SystemBlacklistWhitelistConfigBo bo) {
        if (bo.getId() == null) return false;
        SystemBlacklistWhitelistConfig entity = convertToEntity(bo);
        entity.setUpdateUser(String.valueOf(LoginHelper.getUserId()));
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
        wrapper.and(w -> w
            .like(StringUtils.hasText(userId), SystemBlacklistWhitelistConfig::getEffectiveUser, userId)
            .or()
            .like(StringUtils.hasText(deptId), SystemBlacklistWhitelistConfig::getEffectiveDepartment, deptId)
            .or()
            .like(StringUtils.hasText(roleId), SystemBlacklistWhitelistConfig::getEffectiveRole, roleId)
        );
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

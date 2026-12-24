package org.flowengine.system.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantIsolationGuard;
import org.flowengine.system.domain.SysConfig;
import org.flowengine.system.domain.SysConfigVersion;
import org.flowengine.system.domain.bo.SysConfigBo;
import org.flowengine.system.domain.vo.SysConfigVersionVo;
import org.flowengine.system.mapper.SysConfigMapper;
import org.flowengine.system.mapper.SysConfigVersionMapper;
import org.flowengine.system.service.ConfigGovernanceActionPort;
import org.flowengine.system.service.ISysConfigService;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/** 参数配置版本化、审计、回滚与传统/AI 双轨治理实现。 */
@Service
@RequiredArgsConstructor
public class ConfigGovernanceActionService implements ConfigGovernanceActionPort {

    private final ISysConfigService configService;
    private final SysConfigVersionMapper versionMapper;
    private final SysConfigMapper configMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void createConfig(SysConfigBo bo, boolean aiOriginated, String confirmToken) {
        requirePermission("system:config:add");
        requireAiConfirm(bo, aiOriginated, confirmToken);
        configService.insertConfig(bo);
        SysConfig created = findConfigByKey(bo.getConfigKey());
        record(created == null ? null : created.getConfigId(), bo.getConfigKey(), bo.getConfigName(),
            bo.getConfigValue(), bo.getConfigType(), "INSERT", null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateConfig(SysConfigBo bo, boolean aiOriginated, String confirmToken) {
        requirePermission("system:config:edit");
        requireAiConfirm(bo, aiOriginated, confirmToken);
        snapshot(bo.getConfigId(), "BEFORE_UPDATE", null);
        configService.updateConfig(bo);
        record(bo.getConfigId(), bo.getConfigKey(), bo.getConfigName(), bo.getConfigValue(), bo.getConfigType(), "UPDATE", null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteConfigs(List<Long> configIds) {
        requirePermission("system:config:remove");
        if (configIds != null) {
            for (Long id : configIds) {
                snapshot(id, "BEFORE_DELETE", null);
            }
        }
        configService.deleteConfigByIds(configIds);
    }

    @Override
    public List<SysConfigVersionVo> listVersions(Long configId) {
        requirePermission("system:config:query");
        return versionMapper.selectList(new LambdaQueryWrapper<SysConfigVersion>()
                .eq(SysConfigVersion::getConfigId, configId)
                .orderByDesc(SysConfigVersion::getVersionNo))
            .stream().map(v -> {
                SysConfigVersionVo vo = new SysConfigVersionVo();
                BeanUtils.copyProperties(v, vo);
                return vo;
            }).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rollback(Long versionId, boolean aiOriginated, String confirmToken) {
        requirePermission("system:config:edit");
        SysConfigVersion target = versionMapper.selectById(versionId);
        if (target == null) {
            throw new ServiceException("配置版本不存在");
        }
        SysConfigBo bo = new SysConfigBo();
        bo.setConfigId(target.getConfigId());
        bo.setConfigKey(target.getConfigKey());
        bo.setConfigName(target.getConfigName());
        bo.setConfigValue(target.getConfigValue());
        bo.setConfigType(target.getConfigType());
        requireAiConfirm(bo, aiOriginated, confirmToken);
        SysConfig current = target.getConfigId() == null
            ? findConfigByKey(target.getConfigKey())
            : configMapper.selectById(target.getConfigId());
        if (current == null) {
            configService.insertConfig(bo);
        } else {
            bo.setConfigId(current.getConfigId());
            configService.updateConfig(bo);
        }
        SysConfig after = findConfigByKey(target.getConfigKey());
        record(after == null ? target.getConfigId() : after.getConfigId(), bo.getConfigKey(), bo.getConfigName(),
            bo.getConfigValue(), bo.getConfigType(), "ROLLBACK", versionId);
    }

    private SysConfig findConfigByKey(String key) {
        return configMapper.selectOne(new LambdaQueryWrapper<SysConfig>()
            .eq(SysConfig::getConfigKey, key)
            .last("limit 1"));
    }

    private void snapshot(Long configId, String changeType, Long rollbackFrom) {
        if (configId == null) {
            return;
        }
        SysConfig current = configMapper.selectById(configId);
        if (current == null) {
            return;
        }
        record(current.getConfigId(), current.getConfigKey(), current.getConfigName(),
            current.getConfigValue(), current.getConfigType(), changeType, rollbackFrom);
    }

    private void record(Long configId, String key, String name, String value, String type, String changeType, Long rollbackFrom) {
        String tenantId = TenantIsolationGuard.requireTenantId();
        SysConfigVersion latest = versionMapper.selectOne(new LambdaQueryWrapper<SysConfigVersion>()
            .eq(SysConfigVersion::getTenantId, tenantId)
            .eq(SysConfigVersion::getConfigKey, key)
            .orderByDesc(SysConfigVersion::getVersionNo)
            .last("limit 1"));
        int nextVersion = latest == null || latest.getVersionNo() == null ? 1 : latest.getVersionNo() + 1;
        SysConfigVersion v = new SysConfigVersion();
        v.setTenantId(tenantId);
        v.setConfigId(configId);
        v.setConfigKey(key);
        v.setConfigName(name);
        v.setConfigValue(value);
        v.setConfigType(type);
        v.setVersionNo(nextVersion);
        v.setChangeType(changeType);
        v.setRollbackFrom(rollbackFrom);
        v.setCreatedBy(safeUserId());
        v.setCreatedAt(LocalDateTime.now());
        versionMapper.insert(v);
    }

    private void requireAiConfirm(SysConfigBo bo, boolean aiOriginated, String confirmToken) {
        if (!aiOriginated) {
            return;
        }
        String expected = "AI-CONFIRM:" + bo.getConfigKey();
        if (confirmToken == null || !expected.equals(confirmToken)) {
            throw new ServiceException("[CONFIG_CONFIRM_REQUIRED] AI 修改生产配置必须先获得确认: " + bo.getConfigKey());
        }
    }

    private void requirePermission(String permission) {
        LoginUser user = LoginHelper.getLoginUser();
        if (user == null || user.getUserId() == null) {
            throw new ServiceException("未登录用户不能操作配置");
        }
        if (!LoginHelper.isSuperAdmin(user.getUserId())) {
            if (user.getMenuPermission() == null || !user.getMenuPermission().contains(permission)) {
                throw new ServiceException("[CONFIG_FORBIDDEN] 缺少权限: " + permission);
            }
        }
        TenantIsolationGuard.requireTenantId();
    }

    private Long safeUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception ignored) {
            return 0L;
        }
    }
}
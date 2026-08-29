package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemFloatConfigBo;
import org.flowengine.app.web.domain.entity.SystemFloatConfig;
import org.flowengine.app.web.domain.vo.SystemFloatConfigVo;
import org.flowengine.app.web.mapper.SystemFloatConfigMapper;
import org.flowengine.app.web.service.ISystemFloatConfigService;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 悬浮窗配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemFloatConfigServiceImpl extends ServiceImpl<SystemFloatConfigMapper, SystemFloatConfig>
    implements ISystemFloatConfigService {

    @Override
    public Long create(SystemFloatConfigBo bo) {
        SystemFloatConfig entity = convertToEntity(bo);
        entity.setTenantId(StringUtils.hasText(LoginHelper.getTenantId()) ? Long.valueOf(LoginHelper.getTenantId()) : null);
        entity.setCreateUser(String.valueOf(LoginHelper.getUserId()));
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(SystemFloatConfigBo bo) {
        if (bo.getId() == null) return false;
        SystemFloatConfig entity = convertToEntity(bo);
        entity.setUpdateUser(String.valueOf(LoginHelper.getUserId()));
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public SystemFloatConfigVo get(Long id) {
        return convertToVo(baseMapper.selectById(id));
    }

    @Override
    public List<SystemFloatConfigVo> queryPage(SystemFloatConfigBo bo) {
        LambdaQueryWrapper<SystemFloatConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(SystemFloatConfig::getName, bo.getName());
        }
        wrapper.orderByDesc(SystemFloatConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemFloatConfigVo getMatched(String userId, String deptId, String roleId) {
        LambdaQueryWrapper<SystemFloatConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemFloatConfig::getEnabled, 1);
        wrapper.and(w -> w
            .like(StringUtils.hasText(userId), SystemFloatConfig::getEffectiveUser, userId)
            .or()
            .like(StringUtils.hasText(deptId), SystemFloatConfig::getEffectiveDepartment, deptId)
            .or()
            .like(StringUtils.hasText(roleId), SystemFloatConfig::getEffectiveRole, roleId)
        );
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    @Override
    public boolean saveOrUpdateForCurrentUser(SystemFloatConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemFloatConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemFloatConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemFloatConfig::getEnabled, 1);
        SystemFloatConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            copyBoToEntity(bo, existing);
            existing.setUpdateUser(String.valueOf(userId));
            return baseMapper.updateById(existing) > 0;
        } else {
            SystemFloatConfig entity = new SystemFloatConfig();
            copyBoToEntity(bo, entity);
            entity.setEffectiveUser(String.valueOf(userId));
            entity.setEnabled(1);
            entity.setTenantId(StringUtils.hasText(LoginHelper.getTenantId()) ? Long.valueOf(LoginHelper.getTenantId()) : null);
            entity.setCreateUser(String.valueOf(userId));
            return baseMapper.insert(entity) > 0;
        }
    }

    @Override
    public SystemFloatConfigVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemFloatConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemFloatConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemFloatConfig::getEnabled, 1);
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    private SystemFloatConfig convertToEntity(SystemFloatConfigBo bo) {
        SystemFloatConfig entity = new SystemFloatConfig();
        entity.setId(bo.getId());
        entity.setName(bo.getName());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setFloatEnabled(bo.getFloatEnabled());
        entity.setAllowDrag(bo.getAllowDrag());
        entity.setAllowDrag2(bo.getAllowDrag2());
        entity.setShowText(bo.getShowText());
        entity.setFloatBgColor(bo.getFloatBgColor());
        entity.setFontSize(bo.getFontSize());
        entity.setBorderRadius(bo.getBorderRadius());
        entity.setFloatWidth(bo.getFloatWidth());
        entity.setCustomFloatApp(bo.getCustomFloatApp());
        entity.setCustomFloatApps(bo.getCustomFloatApps() != null ? JsonUtils.toJsonString(bo.getCustomFloatApps()) : null);
        return entity;
    }

    private void copyBoToEntity(SystemFloatConfigBo bo, SystemFloatConfig entity) {
        entity.setName(bo.getName());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setFloatEnabled(bo.getFloatEnabled());
        entity.setAllowDrag(bo.getAllowDrag());
        entity.setAllowDrag2(bo.getAllowDrag2());
        entity.setShowText(bo.getShowText());
        entity.setFloatBgColor(bo.getFloatBgColor());
        entity.setFontSize(bo.getFontSize());
        entity.setBorderRadius(bo.getBorderRadius());
        entity.setFloatWidth(bo.getFloatWidth());
        entity.setCustomFloatApp(bo.getCustomFloatApp());
        entity.setCustomFloatApps(bo.getCustomFloatApps() != null ? JsonUtils.toJsonString(bo.getCustomFloatApps()) : null);
    }

    private SystemFloatConfigVo convertToVo(SystemFloatConfig entity) {
        if (entity == null) return null;
        SystemFloatConfigVo vo = new SystemFloatConfigVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setEffectiveUser(entity.getEffectiveUser());
        vo.setEffectiveDepartment(entity.getEffectiveDepartment());
        vo.setEffectiveRole(entity.getEffectiveRole());
        vo.setEnabled(entity.getEnabled());
        vo.setFloatEnabled(entity.getFloatEnabled());
        vo.setAllowDrag(entity.getAllowDrag());
        vo.setAllowDrag2(entity.getAllowDrag2());
        vo.setShowText(entity.getShowText());
        vo.setFloatBgColor(entity.getFloatBgColor());
        vo.setFontSize(entity.getFontSize());
        vo.setBorderRadius(entity.getBorderRadius());
        vo.setFloatWidth(entity.getFloatWidth());
        vo.setCustomFloatApp(entity.getCustomFloatApp());
        vo.setTenantId(entity.getTenantId());
        if (StringUtils.hasText(entity.getCustomFloatApps())) {
            try {
                vo.setCustomFloatApps(JsonUtils.parseObject(entity.getCustomFloatApps(), Object.class));
            } catch (Exception e) {
                vo.setCustomFloatApps(entity.getCustomFloatApps());
            }
        }
        if (entity.getCreateTime() != null) vo.setCreateTime(entity.getCreateTime().toString());
        if (entity.getUpdateTime() != null) vo.setUpdateTime(entity.getUpdateTime().toString());
        return vo;
    }

    private List<SystemFloatConfigVo> convertToVoList(List<SystemFloatConfig> list) {
        List<SystemFloatConfigVo> voList = new ArrayList<>();
        for (SystemFloatConfig entity : list) {
            voList.add(convertToVo(entity));
        }
        return voList;
    }
}

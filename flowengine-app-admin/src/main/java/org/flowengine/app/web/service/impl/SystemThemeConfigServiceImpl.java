package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemThemeConfigBo;
import org.flowengine.app.web.domain.entity.SystemThemeConfig;
import org.flowengine.app.web.domain.vo.SystemThemeConfigVo;
import org.flowengine.app.web.mapper.SystemThemeConfigMapper;
import org.flowengine.app.web.service.ISystemThemeConfigService;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 主题配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemThemeConfigServiceImpl extends ServiceImpl<SystemThemeConfigMapper, SystemThemeConfig>
    implements ISystemThemeConfigService {

    @Override
    public Long create(SystemThemeConfigBo bo) {
        SystemThemeConfig entity = convertToEntity(bo);
        entity.setCreateUser(LoginHelper.getUserId());
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(SystemThemeConfigBo bo) {
        if (bo.getId() == null) return false;
        SystemThemeConfig entity = convertToEntity(bo);
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public SystemThemeConfigVo get(Long id) {
        return convertToVo(baseMapper.selectById(id));
    }

    @Override
    public List<SystemThemeConfigVo> queryPage(SystemThemeConfigBo bo) {
        LambdaQueryWrapper<SystemThemeConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(SystemThemeConfig::getName, bo.getName());
        }
        wrapper.orderByDesc(SystemThemeConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemThemeConfigVo getMatched(String userId, String deptId, String roleId) {
        LambdaQueryWrapper<SystemThemeConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemThemeConfig::getEnabled, 1);
        wrapper.and(w -> w
            .like(StringUtils.hasText(userId), SystemThemeConfig::getEffectiveUser, userId)
            .or()
            .like(StringUtils.hasText(deptId), SystemThemeConfig::getEffectiveDepartment, deptId)
            .or()
            .like(StringUtils.hasText(roleId), SystemThemeConfig::getEffectiveRole, roleId)
        );
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    @Override
    public boolean saveOrUpdateForCurrentUser(SystemThemeConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemThemeConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemThemeConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemThemeConfig::getEnabled, 1);
        SystemThemeConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            existing.setName(bo.getName());
            existing.setConfigKey(bo.getConfigKey());
            existing.setEffectiveUser(bo.getEffectiveUser());
            existing.setEffectiveDepartment(bo.getEffectiveDepartment());
            existing.setEffectiveRole(bo.getEffectiveRole());
            existing.setEnabled(bo.getEnabled());
            existing.setIsDefault(bo.getIsDefault());
            existing.setCurrentThemeId(bo.getCurrentThemeId());
            existing.setCustomTheme(bo.getCustomTheme() != null ? JsonUtils.toJsonString(bo.getCustomTheme()) : null);
            return baseMapper.updateById(existing) > 0;
        } else {
            SystemThemeConfig entity = new SystemThemeConfig();
            entity.setName(bo.getName());
            entity.setConfigKey(bo.getConfigKey());
            entity.setEffectiveUser(String.valueOf(userId));
            entity.setEffectiveDepartment(bo.getEffectiveDepartment());
            entity.setEffectiveRole(bo.getEffectiveRole());
            entity.setEnabled(1);
            entity.setIsDefault(bo.getIsDefault());
            entity.setCurrentThemeId(bo.getCurrentThemeId());
            entity.setCustomTheme(bo.getCustomTheme() != null ? JsonUtils.toJsonString(bo.getCustomTheme()) : null);
            entity.setCreateUser(userId);
            return baseMapper.insert(entity) > 0;
        }
    }

    @Override
    public SystemThemeConfigVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemThemeConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemThemeConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemThemeConfig::getEnabled, 1);
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    @Override
    public boolean deleteCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemThemeConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemThemeConfig::getEffectiveUser, String.valueOf(userId));
        return baseMapper.delete(wrapper) > 0;
    }

    private SystemThemeConfig convertToEntity(SystemThemeConfigBo bo) {
        SystemThemeConfig entity = new SystemThemeConfig();
        entity.setId(bo.getId());
        entity.setName(bo.getName());
        entity.setConfigKey(bo.getConfigKey());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setIsDefault(bo.getIsDefault());
        entity.setCurrentThemeId(bo.getCurrentThemeId());
        entity.setCustomTheme(bo.getCustomTheme() != null ? JsonUtils.toJsonString(bo.getCustomTheme()) : null);
        return entity;
    }

    private SystemThemeConfigVo convertToVo(SystemThemeConfig entity) {
        if (entity == null) return null;
        SystemThemeConfigVo vo = new SystemThemeConfigVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setConfigKey(entity.getConfigKey());
        vo.setEffectiveUser(entity.getEffectiveUser());
        vo.setEffectiveDepartment(entity.getEffectiveDepartment());
        vo.setEffectiveRole(entity.getEffectiveRole());
        vo.setEnabled(entity.getEnabled());
        vo.setIsDefault(entity.getIsDefault());
        vo.setCurrentThemeId(entity.getCurrentThemeId());
        if (StringUtils.hasText(entity.getCustomTheme())) {
            try {
                vo.setCustomTheme(JsonUtils.parseObject(entity.getCustomTheme(), Object.class));
            } catch (Exception e) {
                vo.setCustomTheme(entity.getCustomTheme());
            }
        }
        if (entity.getCreateTime() != null) vo.setCreateTime(entity.getCreateTime().toString());
        if (entity.getUpdateTime() != null) vo.setUpdateTime(entity.getUpdateTime().toString());
        return vo;
    }

    private List<SystemThemeConfigVo> convertToVoList(List<SystemThemeConfig> list) {
        List<SystemThemeConfigVo> voList = new ArrayList<>();
        for (SystemThemeConfig e : list) {
            voList.add(convertToVo(e));
        }
        return voList;
    }
}

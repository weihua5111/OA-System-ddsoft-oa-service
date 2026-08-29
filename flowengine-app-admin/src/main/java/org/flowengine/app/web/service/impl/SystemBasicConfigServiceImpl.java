package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemBasicConfigBo;
import org.flowengine.app.web.domain.entity.SystemBasicConfig;
import org.flowengine.app.web.domain.vo.SystemBasicConfigVo;
import org.flowengine.app.web.mapper.SystemBasicConfigMapper;
import org.flowengine.app.web.mapper.SysUserMapper;
import org.flowengine.app.web.service.ISystemBasicConfigService;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.system.domain.SysUser;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 基础配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemBasicConfigServiceImpl extends ServiceImpl<SystemBasicConfigMapper, SystemBasicConfig>
    implements ISystemBasicConfigService {

    private final SysUserMapper userMapper;

    @Override
    public Long create(SystemBasicConfigBo bo) {
        SystemBasicConfig entity = convertToEntity(bo);
        entity.setCreateUser(LoginHelper.getUserId());
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(SystemBasicConfigBo bo) {
        if (bo.getId() == null) return false;
        SystemBasicConfig entity = convertToEntity(bo);
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public SystemBasicConfigVo get(Long id) {
        return convertToVo(baseMapper.selectById(id));
    }

    @Override
    public List<SystemBasicConfigVo> queryPage(SystemBasicConfigBo bo) {
        LambdaQueryWrapper<SystemBasicConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(SystemBasicConfig::getName, bo.getName());
        }
        wrapper.orderByDesc(SystemBasicConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemBasicConfigVo getMatched(String userId, String deptId, String roleId) {
        LambdaQueryWrapper<SystemBasicConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBasicConfig::getEnabled, 1);
        wrapper.and(w -> w
            .like(StringUtils.hasText(userId), SystemBasicConfig::getEffectiveUser, userId)
            .or()
            .like(StringUtils.hasText(deptId), SystemBasicConfig::getEffectiveDepartment, deptId)
            .or()
            .like(StringUtils.hasText(roleId), SystemBasicConfig::getEffectiveRole, roleId)
        );
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    @Override
    public boolean saveOrUpdateForCurrentUser(SystemBasicConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemBasicConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBasicConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemBasicConfig::getEnabled, 1);
        SystemBasicConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            copyBoToEntity(bo, existing);
            return baseMapper.updateById(existing) > 0;
        } else {
            SystemBasicConfig entity = new SystemBasicConfig();
            copyBoToEntity(bo, entity);
            entity.setEffectiveUser(String.valueOf(userId));
            entity.setEnabled(1);
            entity.setCreateUser(userId);
            return baseMapper.insert(entity) > 0;
        }
    }

    @Override
    public SystemBasicConfigVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemBasicConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBasicConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemBasicConfig::getEnabled, 1);
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    private SystemBasicConfig convertToEntity(SystemBasicConfigBo bo) {
        SystemBasicConfig entity = new SystemBasicConfig();
        entity.setId(bo.getId());
        entity.setName(bo.getName());
        entity.setConfigKey(bo.getConfigKey());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setIsDefault(bo.getIsDefault());
        copyDataFields(bo, entity);
        return entity;
    }

    private void copyBoToEntity(SystemBasicConfigBo bo, SystemBasicConfig entity) {
        entity.setName(bo.getName());
        entity.setConfigKey(bo.getConfigKey());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setIsDefault(bo.getIsDefault());
        copyDataFields(bo, entity);
    }

    private void copyDataFields(SystemBasicConfigBo bo, SystemBasicConfig entity) {
        if (bo.getShowAddressBar() != null) entity.setShowAddressBar(bo.getShowAddressBar());
        if (bo.getAddressBarEditable() != null) entity.setAddressBarEditable(bo.getAddressBarEditable());
        if (bo.getUrlOpenMethod() != null) entity.setUrlOpenMethod(bo.getUrlOpenMethod());
        if (bo.getTabPosition() != null) entity.setTabPosition(bo.getTabPosition());
        if (bo.getShowTitleBar() != null) entity.setShowTitleBar(bo.getShowTitleBar());
        if (bo.getShowTabBar() != null) entity.setShowTabBar(bo.getShowTabBar());
        if (bo.getMergeTitleBarTabBar() != null) entity.setMergeTitleBarTabBar(bo.getMergeTitleBarTabBar());
        if (bo.getMergeBarOrder() != null) entity.setMergeBarOrder(bo.getMergeBarOrder());
        if (bo.getVerticalTabMenu() != null) entity.setVerticalTabMenu(bo.getVerticalTabMenu());
        if (bo.getNewTabDefaultName() != null) entity.setNewTabDefaultName(bo.getNewTabDefaultName());
        if (bo.getTitleBarHeight() != null) entity.setTitleBarHeight(bo.getTitleBarHeight());
        if (bo.getTabBarHeight() != null) entity.setTabBarHeight(bo.getTabBarHeight());
        if (bo.getButtonHeight() != null) entity.setButtonHeight(bo.getButtonHeight());
        if (bo.getUserAvatarHeight() != null) entity.setUserAvatarHeight(bo.getUserAvatarHeight());
        if (bo.getTabTabHeight() != null) entity.setTabTabHeight(bo.getTabTabHeight());
        if (bo.getWindowControlButtonSize() != null) entity.setWindowControlButtonSize(bo.getWindowControlButtonSize());
        if (bo.getWindowControlIconSize() != null) entity.setWindowControlIconSize(bo.getWindowControlIconSize());
        if (bo.getTitleBarBgColor() != null) entity.setTitleBarBgColor(bo.getTitleBarBgColor());
        if (bo.getTabBarBgColor() != null) entity.setTabBarBgColor(bo.getTabBarBgColor());
        if (bo.getTabDefaultBg() != null) entity.setTabDefaultBg(bo.getTabDefaultBg());
        if (bo.getTabDefaultTextColor() != null) entity.setTabDefaultTextColor(bo.getTabDefaultTextColor());
        if (bo.getTabDefaultFontSize() != null) entity.setTabDefaultFontSize(bo.getTabDefaultFontSize());
        if (bo.getTabActiveBg() != null) entity.setTabActiveBg(bo.getTabActiveBg());
        if (bo.getTabActiveTextColor() != null) entity.setTabActiveTextColor(bo.getTabActiveTextColor());
        if (bo.getTabActiveFontSize() != null) entity.setTabActiveFontSize(bo.getTabActiveFontSize());
        if (bo.getTabActiveBorderColor() != null) entity.setTabActiveBorderColor(bo.getTabActiveBorderColor());
        if (bo.getTabDefaultCloseColor() != null) entity.setTabDefaultCloseColor(bo.getTabDefaultCloseColor());
        if (bo.getTabActiveCloseColor() != null) entity.setTabActiveCloseColor(bo.getTabActiveCloseColor());
        if (bo.getTabBorderRadius() != null) entity.setTabBorderRadius(bo.getTabBorderRadius());
        if (bo.getShowBookmarks() != null) entity.setShowBookmarks(bo.getShowBookmarks());
        if (bo.getLockScreenBackground() != null) entity.setLockScreenBackground(bo.getLockScreenBackground());
        if (bo.getSelectedTabStyle() != null) entity.setSelectedTabStyle(bo.getSelectedTabStyle());
    }

    private SystemBasicConfigVo convertToVo(SystemBasicConfig entity) {
        if (entity == null) return null;
        SystemBasicConfigVo vo = new SystemBasicConfigVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setConfigKey(entity.getConfigKey());
        vo.setEffectiveUser(entity.getEffectiveUser());
        vo.setEffectiveDepartment(entity.getEffectiveDepartment());
        vo.setEffectiveRole(entity.getEffectiveRole());
        vo.setEnabled(entity.getEnabled());
        vo.setIsDefault(entity.getIsDefault());
        if (entity.getCreateUser() != null) {
            vo.setCreateUser(entity.getCreateUser());
            // 查询创建者用户名
            SysUser user = userMapper.selectById(entity.getCreateUser());
            if (user != null) {
                vo.setCreator(user.getNickName() != null ? user.getNickName() : user.getUserName());
            }
        }
        if (entity.getCreateTime() != null) vo.setCreateTime(entity.getCreateTime().toString());
        if (entity.getUpdateTime() != null) vo.setUpdateTime(entity.getUpdateTime().toString());
        return vo;
    }

    private List<SystemBasicConfigVo> convertToVoList(List<SystemBasicConfig> list) {
        List<SystemBasicConfigVo> voList = new ArrayList<>();
        for (SystemBasicConfig e : list) {
            voList.add(convertToVo(e));
        }
        return voList;
    }
}

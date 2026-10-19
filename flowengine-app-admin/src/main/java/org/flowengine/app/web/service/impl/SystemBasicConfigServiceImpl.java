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
        // 作用域条件按实传参数动态拼接：原实现三个 or() 为无条件调用，
        // 任一参数缺省时拼出「AND (like ? OR )」悬空语法，SQL 直接报错
        if (StringUtils.hasText(userId) || StringUtils.hasText(deptId) || StringUtils.hasText(roleId)) {
            wrapper.and(w -> {
                boolean first = true;
                if (StringUtils.hasText(userId)) {
                    w.nested(x -> x.like(SystemBasicConfig::getEffectiveUser, userId));
                    first = false;
                }
                if (StringUtils.hasText(deptId)) {
                    if (!first) w.or();
                    w.nested(x -> x.like(SystemBasicConfig::getEffectiveDepartment, deptId));
                    first = false;
                }
                if (StringUtils.hasText(roleId)) {
                    if (!first) w.or();
                    w.nested(x -> x.like(SystemBasicConfig::getEffectiveRole, roleId));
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
    public boolean saveOrUpdateForCurrentUser(SystemBasicConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemBasicConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBasicConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemBasicConfig::getEnabled, 1);
        // 20261020-chenweihua 确定性选行：历史上同用户存在多行 enabled=1 重复行，
        // selectOne 不带 LIMIT 时多行命中直接抛 TooManyResultsException，保存接口整体 500。
        // 统一取 id 最大（最新）一行，并与 get-current 选行口径一致，保证读写必命中同一行
        wrapper.orderByDesc(SystemBasicConfig::getId);
        wrapper.last("LIMIT 1");
        SystemBasicConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            copyBoToEntity(bo, existing);
            // 20261019-chenweihua-effective_user 与 enabled 是上面 upsert 的查找键，
            // 而 copyBoToEntity 会用客户端传值覆盖二者：客户端把 effectiveUser 发成空串时，
            // 本行被改成 ''，下次保存就查不到而再插一条，表里会堆出成百上千条「实时保存配置」。
            // 归属与启用位一律以登录用户为准，不接受客户端覆盖
            existing.setEffectiveUser(String.valueOf(userId));
            existing.setEnabled(1);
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
        // 20261020-chenweihua 与 save-or-update 完全同口径（effective_user+enabled=1+id 最大），
        // 两端点必须命中同一行，否则「保存到 A 行、读取 B 行」跨设备不同步
        wrapper.orderByDesc(SystemBasicConfig::getId);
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
        // 20261019-chenweihua 新增：新标签页默认URL随基础配置落库
        if (bo.getNewTabDefaultUrl() != null) entity.setNewTabDefaultUrl(bo.getNewTabDefaultUrl());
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
        // 20261020-chenweihua 设置页全量生效配置29字段：判空才set（全局NOT_NULL更新策略下，
        // null=本次未提交该配置项保留库中原值；空串/「[]」=用户主动清空，正常落库）
        if (bo.getTabBarButtons() != null) entity.setTabBarButtons(bo.getTabBarButtons());
        if (bo.getCustomButton() != null) entity.setCustomButton(bo.getCustomButton());
        if (bo.getCustomButtons() != null) entity.setCustomButtons(bo.getCustomButtons());
        if (bo.getContextMenuItems() != null) entity.setContextMenuItems(bo.getContextMenuItems());
        if (bo.getCustomContextMenu() != null) entity.setCustomContextMenu(bo.getCustomContextMenu());
        if (bo.getCustomContextMenuItems() != null) entity.setCustomContextMenuItems(bo.getCustomContextMenuItems());
        if (bo.getExcludedPages() != null) entity.setExcludedPages(bo.getExcludedPages());
        if (bo.getFloatEnabled() != null) entity.setFloatEnabled(bo.getFloatEnabled());
        if (bo.getAllowDrag() != null) entity.setAllowDrag(bo.getAllowDrag());
        if (bo.getAllowDrag2() != null) entity.setAllowDrag2(bo.getAllowDrag2());
        if (bo.getFloatShowText() != null) entity.setFloatShowText(bo.getFloatShowText());
        if (bo.getFloatBgColor() != null) entity.setFloatBgColor(bo.getFloatBgColor());
        if (bo.getFloatFontSize() != null) entity.setFloatFontSize(bo.getFloatFontSize());
        if (bo.getFloatBorderRadius() != null) entity.setFloatBorderRadius(bo.getFloatBorderRadius());
        if (bo.getFloatWidth() != null) entity.setFloatWidth(bo.getFloatWidth());
        if (bo.getCustomFloatApp() != null) entity.setCustomFloatApp(bo.getCustomFloatApp());
        if (bo.getCustomFloatApps() != null) entity.setCustomFloatApps(bo.getCustomFloatApps());
        if (bo.getCurrentBlacklist() != null) entity.setCurrentBlacklist(bo.getCurrentBlacklist());
        if (bo.getCurrentWhitelist() != null) entity.setCurrentWhitelist(bo.getCurrentWhitelist());
        if (bo.getCurrentMonitoringKeywords() != null) entity.setCurrentMonitoringKeywords(bo.getCurrentMonitoringKeywords());
        if (bo.getContentFiltering() != null) entity.setContentFiltering(bo.getContentFiltering());
        if (bo.getContentMonitoring() != null) entity.setContentMonitoring(bo.getContentMonitoring());
        if (bo.getSmartInterception() != null) entity.setSmartInterception(bo.getSmartInterception());
        if (bo.getContentAnalysis() != null) entity.setContentAnalysis(bo.getContentAnalysis());
        if (bo.getThemeSnapshot() != null) entity.setThemeSnapshot(bo.getThemeSnapshot());
        if (bo.getUserName() != null) entity.setUserName(bo.getUserName());
        if (bo.getUserEmail() != null) entity.setUserEmail(bo.getUserEmail());
        if (bo.getAvatarUrl() != null) entity.setAvatarUrl(bo.getAvatarUrl());
        if (bo.getBackendServer() != null) entity.setBackendServer(bo.getBackendServer());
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
        // 20261019-chenweihua 补齐数据字段拷贝：原实现只拷元字段，
        // 导致所有查询接口返回体不含配置数据，前端回读链路整条为空
        vo.setShowAddressBar(entity.getShowAddressBar());
        vo.setAddressBarEditable(entity.getAddressBarEditable());
        vo.setUrlOpenMethod(entity.getUrlOpenMethod());
        vo.setTabPosition(entity.getTabPosition());
        vo.setShowTitleBar(entity.getShowTitleBar());
        vo.setShowTabBar(entity.getShowTabBar());
        vo.setMergeTitleBarTabBar(entity.getMergeTitleBarTabBar());
        vo.setMergeBarOrder(entity.getMergeBarOrder());
        vo.setVerticalTabMenu(entity.getVerticalTabMenu());
        vo.setNewTabDefaultName(entity.getNewTabDefaultName());
        vo.setNewTabDefaultUrl(entity.getNewTabDefaultUrl());
        vo.setTitleBarHeight(entity.getTitleBarHeight());
        vo.setTabBarHeight(entity.getTabBarHeight());
        vo.setButtonHeight(entity.getButtonHeight());
        vo.setUserAvatarHeight(entity.getUserAvatarHeight());
        vo.setTabTabHeight(entity.getTabTabHeight());
        vo.setWindowControlButtonSize(entity.getWindowControlButtonSize());
        vo.setWindowControlIconSize(entity.getWindowControlIconSize());
        vo.setTitleBarBgColor(entity.getTitleBarBgColor());
        vo.setTabBarBgColor(entity.getTabBarBgColor());
        vo.setTabDefaultBg(entity.getTabDefaultBg());
        vo.setTabDefaultTextColor(entity.getTabDefaultTextColor());
        vo.setTabDefaultFontSize(entity.getTabDefaultFontSize());
        vo.setTabActiveBg(entity.getTabActiveBg());
        vo.setTabActiveTextColor(entity.getTabActiveTextColor());
        vo.setTabActiveFontSize(entity.getTabActiveFontSize());
        vo.setTabActiveBorderColor(entity.getTabActiveBorderColor());
        vo.setTabDefaultCloseColor(entity.getTabDefaultCloseColor());
        vo.setTabActiveCloseColor(entity.getTabActiveCloseColor());
        vo.setTabBorderRadius(entity.getTabBorderRadius());
        vo.setShowBookmarks(entity.getShowBookmarks());
        vo.setLockScreenBackground(entity.getLockScreenBackground());
        vo.setSelectedTabStyle(entity.getSelectedTabStyle());
        // 20261020-chenweihua 设置页全量生效配置29字段回读：无条件set，
        // 未落库过的列为null，前端按键是否存在判据跳过、保留本地值
        vo.setTabBarButtons(entity.getTabBarButtons());
        vo.setCustomButton(entity.getCustomButton());
        vo.setCustomButtons(entity.getCustomButtons());
        vo.setContextMenuItems(entity.getContextMenuItems());
        vo.setCustomContextMenu(entity.getCustomContextMenu());
        vo.setCustomContextMenuItems(entity.getCustomContextMenuItems());
        vo.setExcludedPages(entity.getExcludedPages());
        vo.setFloatEnabled(entity.getFloatEnabled());
        vo.setAllowDrag(entity.getAllowDrag());
        vo.setAllowDrag2(entity.getAllowDrag2());
        vo.setFloatShowText(entity.getFloatShowText());
        vo.setFloatBgColor(entity.getFloatBgColor());
        vo.setFloatFontSize(entity.getFloatFontSize());
        vo.setFloatBorderRadius(entity.getFloatBorderRadius());
        vo.setFloatWidth(entity.getFloatWidth());
        vo.setCustomFloatApp(entity.getCustomFloatApp());
        vo.setCustomFloatApps(entity.getCustomFloatApps());
        vo.setCurrentBlacklist(entity.getCurrentBlacklist());
        vo.setCurrentWhitelist(entity.getCurrentWhitelist());
        vo.setCurrentMonitoringKeywords(entity.getCurrentMonitoringKeywords());
        vo.setContentFiltering(entity.getContentFiltering());
        vo.setContentMonitoring(entity.getContentMonitoring());
        vo.setSmartInterception(entity.getSmartInterception());
        vo.setContentAnalysis(entity.getContentAnalysis());
        vo.setThemeSnapshot(entity.getThemeSnapshot());
        vo.setUserName(entity.getUserName());
        vo.setUserEmail(entity.getUserEmail());
        vo.setAvatarUrl(entity.getAvatarUrl());
        vo.setBackendServer(entity.getBackendServer());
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

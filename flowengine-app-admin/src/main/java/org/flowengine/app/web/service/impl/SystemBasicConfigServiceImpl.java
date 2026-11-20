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
import org.flowengine.app.web.util.ScopeMatchUtils;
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
        // 20261120-chenweihua：全局默认行(is_default=1)只能走 save-or-update 按 is_default=1 upsert，
        // 表格行的 update 端点不得改到它，否则默认表单与表格配置又会互相覆盖
        if (isDefaultRow(bo.getId())) return false;
        SystemBasicConfig entity = convertToEntity(bo);
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        // 20261120-chenweihua：默认行不在表格里展示，也不允许经表格删除端点删掉（删了全员默认配置就丢了）
        if (isDefaultRow(id)) return false;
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
        // 20261120-chenweihua：表格只展示按用户/部门/角色生效的配置行，全局默认行归「当前默认基础设置」表单管
        excludeDefaultRow(wrapper);
        wrapper.orderByDesc(SystemBasicConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemBasicConfigVo getMatched(String userId, String deptId, String roleId) {
        // 20261020-chenweihua-第 1 段：指定到当前用户的表格行优先。
        // effective_user 精确等于当前登录用户 id 的那一行必须优先于部门/角色匹配行与全局表格行，
        // 否则按用户生效的配置会被盖掉，表现为「改了没生效、换台电脑又变回去」。
        // 20261120-chenweihua：个人实时保存已取消，这类行现在来自管理员建的表格配置
        //（含存量迁移保留的历史个人行），只匹配 is_default=0 的表格行。
        SystemBasicConfig personal = findPersonalOverride();
        if (personal != null) {
            return convertToVo(personal);
        }
        LambdaQueryWrapper<SystemBasicConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBasicConfig::getEnabled, 1);
        // 20261120-chenweihua：get-matched 只匹配表格配置行；全局默认行由 get-current 单独返回，
        // 客户端把两者逐字段合并（表格优先），这里混入默认行会让合并失去意义
        excludeDefaultRow(wrapper);
        // 作用域条件按实传参数动态拼接：原实现三个 or() 为无条件调用，
        // 任一参数缺省时拼出「AND (like ? OR )」悬空语法，SQL 直接报错
        if (StringUtils.hasText(userId) || StringUtils.hasText(deptId) || StringUtils.hasText(roleId)) {
            wrapper.and(w -> {
                boolean first = true;
                if (StringUtils.hasText(userId)) {
                    // 20261020-chenweihua-改用 CSV 边界精确匹配：原来 like '%token%' 会让 id=1
                    // 命中 effective_user='11' 的行，跨用户读到他人的悬浮球/主题/水印配置
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemBasicConfig.class, "effectiveUser", userId));
                    first = false;
                }
                if (StringUtils.hasText(deptId)) {
                    if (!first) w.or();
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemBasicConfig.class, "effectiveDepartment", deptId));
                    first = false;
                }
                if (StringUtils.hasText(roleId)) {
                    if (!first) w.or();
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemBasicConfig.class, "effectiveRole", roleId));
                }
            });
        } else {
            // 20261020-chenweihua-三参数全空时按「当前登录用户自己」做 CSV 边界匹配。
            // 客户端大多数调用（basic/theme/tabbar/contextmenu/access-monitoring 的 get-matched）
            // 本来就不传参，直接返回 null 等于「不带参调用永远拿不到配置」。
            // 这里保留 CSV 包含匹配（管理员可能把多个人写进 effective_user），
            // 第 1 段的精确等值只覆盖「只写了我一个人 id」的那一行。
            String currentUserId = LoginHelper.getUserIdStr();
            if (!StringUtils.hasText(currentUserId)) {
                // 连登录用户都取不到（未登录），确实没有任何可匹配的作用域
                return null;
            }
            wrapper.and(w -> ScopeMatchUtils.applyCsvTokenMatch(w, SystemBasicConfig.class, "effectiveUser", currentUserId));
        }
        // 20261020-chenweihua-第 2 段：作用域匹配行。补 orderByDesc 让选行确定，
        // 否则多行同时命中时返回哪行取决于数据库执行计划，表现为「时好时坏」。
        wrapper.orderByDesc(SystemBasicConfig::getId);
        wrapper.last("LIMIT 1");
        SystemBasicConfig matched = baseMapper.selectOne(wrapper);
        if (matched != null) {
            return convertToVo(matched);
        }
        // 20261020-chenweihua-第 3 段：全局默认行。
        // 管理员配的全局行三个 effective 字段都是空串，CSV 匹配永远命中不上，
        // 结果普通用户 get-matched 拿不到任何配置
        //（实测 dev 库 theme-config / watermark-config 各有 1 行 enabled=1 且三个 effective 全空的全局行，
        //  而 get-matched 返回 null）。
        return convertToVo(findGlobalDefault());
    }

    @Override
    public boolean saveOrUpdateForCurrentUser(SystemBasicConfigBo bo) {
        // 20261120-chenweihua：语义变更——本端点保存「全局默认配置」（设置页「当前默认基础设置」表单），
        // 不再按登录用户写个人行。默认与表格配置分行存储：默认行 is_default=1（每模块至多一行），
        // 表格行 is_default=0 按用户/部门/角色生效；生效值=默认+匹配表格行逐字段合并（表格优先，客户端合并）。
        // 管理员门禁在 Controller 层，普通用户改不了全局默认。
        Long userId = LoginHelper.getUserId();
        SystemBasicConfig existing = findDefaultRow();
        if (existing == null) {
            existing = new SystemBasicConfig();
            existing.setCreateUser(userId);
        }
        copyBoToEntity(bo, existing);
        // 20261120-chenweihua：默认行的归属字段是服务端固定值，不接受客户端覆盖——
        // scope 非空会被 get-matched 当表格行匹配，enabled=0 会让默认行从 get-current 消失，
        // is_default 被改掉则下次保存查不到本行又插一条，默认行会越堆越多
        existing.setIsDefault(1);
        existing.setEffectiveUser("");
        existing.setEffectiveDepartment("");
        existing.setEffectiveRole("");
        existing.setEnabled(1);
        // name 列 NOT NULL，客户端实时保存不一定带 name，服务端兜底防 insert 500
        if (!StringUtils.hasText(existing.getName())) {
            existing.setName("默认基础配置");
        }
        return existing.getId() != null ? baseMapper.updateById(existing) > 0 : baseMapper.insert(existing) > 0;
    }

    @Override
    public SystemBasicConfigVo getCurrent() {
        // 20261120-chenweihua：与 save-or-update 读写同口径——返回全局默认行(is_default=1)。
        // 尚无默认行时返回 null，客户端回退内置默认值；管理员首次保存默认表单时 insert。
        return convertToVo(findDefaultRow());
    }

    /**
     * 20261020-chenweihua-查「指定到我的表格行」（effective_user 精确等于当前登录用户 id，id 最大的一行）。
     * 20261120-chenweihua：只匹配 is_default=0 的表格行，默认行归 get-current。
     */
    private SystemBasicConfig findPersonalOverride() {
        String currentUserId = LoginHelper.getUserIdStr();
        if (!StringUtils.hasText(currentUserId)) {
            return null;
        }
        LambdaQueryWrapper<SystemBasicConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBasicConfig::getEffectiveUser, currentUserId);
        wrapper.eq(SystemBasicConfig::getEnabled, 1);
        // 20261120-chenweihua：只匹配表格配置行，默认行归 get-current
        excludeDefaultRow(wrapper);
        wrapper.orderByDesc(SystemBasicConfig::getId);
        wrapper.last("LIMIT 1");
        return baseMapper.selectOne(wrapper);
    }

    /**
     * 20261020-chenweihua-查全局默认行（effective_user / effective_department / effective_role 全空
     * = 不限任何人的那一行）。这是 get-matched 的最后一段回落：作用域匹配行找不到时的兜底。
     * 三个字段都要判空：只判 effective_user 会把「限定部门」的行误当全局行发给所有人。
     */
    private SystemBasicConfig findGlobalDefault() {
        LambdaQueryWrapper<SystemBasicConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(SystemBasicConfig::getEffectiveUser)
                .or().eq(SystemBasicConfig::getEffectiveUser, ""));
        wrapper.and(w -> w.isNull(SystemBasicConfig::getEffectiveDepartment)
                .or().eq(SystemBasicConfig::getEffectiveDepartment, ""));
        wrapper.and(w -> w.isNull(SystemBasicConfig::getEffectiveRole)
                .or().eq(SystemBasicConfig::getEffectiveRole, ""));
        wrapper.eq(SystemBasicConfig::getEnabled, 1);
        // 20261120-chenweihua：这里兜底的是「三 scope 全空的表格行」（历史全局表格配置），
        // 必须排除 is_default=1 的默认表单行，否则默认行会经 get-matched 二次下发、合并优先级错乱
        excludeDefaultRow(wrapper);
        wrapper.orderByDesc(SystemBasicConfig::getId);
        wrapper.last("LIMIT 1");
        return baseMapper.selectOne(wrapper);
    }

    /**
     * 20261120-chenweihua：查全局默认行（is_default=1，每模块至多一行；
     * 历史脏数据若有多行取 id 最大，保证 get-current 与 save-or-update 读写命中同一行）。
     */
    private SystemBasicConfig findDefaultRow() {
        LambdaQueryWrapper<SystemBasicConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBasicConfig::getIsDefault, 1);
        wrapper.orderByDesc(SystemBasicConfig::getId);
        wrapper.last("LIMIT 1");
        return baseMapper.selectOne(wrapper);
    }

    /** 20261120-chenweihua：判断指定 id 是否全局默认行（update/delete 的守卫） */
    private boolean isDefaultRow(Long id) {
        SystemBasicConfig entity = baseMapper.selectById(id);
        return entity != null && Integer.valueOf(1).equals(entity.getIsDefault());
    }

    /**
     * 20261120-chenweihua：查询条件排除全局默认行。存量行 is_default 可能为 NULL，
     * SQL 里 NULL<>1 结果是 NULL 会把存量行一并误排除，必须写成 IS NULL OR <>1。
     */
    private void excludeDefaultRow(LambdaQueryWrapper<SystemBasicConfig> wrapper) {
        wrapper.and(w -> w.isNull(SystemBasicConfig::getIsDefault).or().ne(SystemBasicConfig::getIsDefault, 1));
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
        // 20261120-chenweihua：create/update 只产出表格行，is_default 不接受客户端传值，
        // 否则客户端可伪造默认行或把表格行标成默认行，破坏「每模块至多一行默认」的约束
        entity.setIsDefault(0);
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
        // 20261120-chenweihua：is_default 由调用方按行类型强制赋值（默认行=1），不接受客户端覆盖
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

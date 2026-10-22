package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.SystemTabbarConfigBo;
import org.flowengine.app.web.domain.entity.SystemTabbarConfig;
import org.flowengine.app.web.domain.vo.SystemTabbarConfigVo;
import org.flowengine.app.web.mapper.SystemTabbarConfigMapper;
import org.flowengine.app.web.service.ISystemTabbarConfigService;
import org.flowengine.app.web.util.ScopeMatchUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 标签栏配置服务实现
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SystemTabbarConfigServiceImpl extends ServiceImpl<SystemTabbarConfigMapper, SystemTabbarConfig>
    implements ISystemTabbarConfigService {

    @Override
    public Long create(SystemTabbarConfigBo bo) {
        SystemTabbarConfig entity = convertToEntity(bo);
        entity.setCreateUser(LoginHelper.getUserId());
        baseMapper.insert(entity);
        return entity.getId();
    }

    @Override
    public boolean update(SystemTabbarConfigBo bo) {
        if (bo.getId() == null) return false;
        SystemTabbarConfig entity = convertToEntity(bo);
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        return baseMapper.deleteById(id) > 0;
    }

    @Override
    public SystemTabbarConfigVo get(Long id) {
        return convertToVo(baseMapper.selectById(id));
    }

    @Override
    public List<SystemTabbarConfigVo> queryPage(SystemTabbarConfigBo bo) {
        LambdaQueryWrapper<SystemTabbarConfig> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(bo.getName())) {
            wrapper.like(SystemTabbarConfig::getName, bo.getName());
        }
        wrapper.orderByDesc(SystemTabbarConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemTabbarConfigVo getMatched(String userId, String deptId, String roleId) {
        // 20261020-chenweihua-第 1 段：个人覆盖行优先。
        // effective_user 精确等于当前登录用户 id 的那一行 =「我自己改过的那一行」。
        // 必须优先于部门/角色匹配行与全局行，否则个人覆盖会被全局行盖掉，
        // 表现为「改了没生效、换台电脑又变回去」。
        // 口径与 get-current / saveOrUpdateForCurrentUser 一致（id 最大的一行）。
        SystemTabbarConfig personal = findPersonalOverride();
        if (personal != null) {
            return convertToVo(personal);
        }
        LambdaQueryWrapper<SystemTabbarConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemTabbarConfig::getEnabled, 1);
        // 作用域条件按实传参数动态拼接：原实现三个 or() 为无条件调用，
        // 任一参数缺省时拼出「AND (like ? OR )」悬空语法，SQL 直接报错
        if (StringUtils.hasText(userId) || StringUtils.hasText(deptId) || StringUtils.hasText(roleId)) {
            wrapper.and(w -> {
                boolean first = true;
                if (StringUtils.hasText(userId)) {
                    // 20261020-chenweihua-改用 CSV 边界精确匹配：原来 like '%token%' 会让 id=1
                    // 命中 effective_user='11' 的行，跨用户读到他人的悬浮球/主题/水印配置
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemTabbarConfig.class, "effectiveUser", userId));
                    first = false;
                }
                if (StringUtils.hasText(deptId)) {
                    if (!first) w.or();
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemTabbarConfig.class, "effectiveDepartment", deptId));
                    first = false;
                }
                if (StringUtils.hasText(roleId)) {
                    if (!first) w.or();
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemTabbarConfig.class, "effectiveRole", roleId));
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
            wrapper.and(w -> ScopeMatchUtils.applyCsvTokenMatch(w, SystemTabbarConfig.class, "effectiveUser", currentUserId));
        }
        // 20261020-chenweihua-第 2 段：作用域匹配行。补 orderByDesc 让选行确定，
        // 否则多行同时命中时返回哪行取决于数据库执行计划，表现为「时好时坏」。
        wrapper.orderByDesc(SystemTabbarConfig::getId);
        wrapper.last("LIMIT 1");
        SystemTabbarConfig matched = baseMapper.selectOne(wrapper);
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
    public boolean saveOrUpdateForCurrentUser(SystemTabbarConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemTabbarConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemTabbarConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemTabbarConfig::getEnabled, 1);
        // 20261020-chenweihua 确定性选行：同用户存在多行 enabled=1 重复行时，
        // selectOne 不带 LIMIT 会直接抛 TooManyResultsException，整个保存接口 500。
        // 统一取 id 最大（最新）一行，并与 getCurrent 选行口径一致，保证读写命中同一行。
        wrapper.orderByDesc(SystemTabbarConfig::getId);
        wrapper.last("LIMIT 1");
        SystemTabbarConfig existing = baseMapper.selectOne(wrapper);

        if (existing != null) {
            copyBoToEntity(bo, existing);
            return baseMapper.updateById(existing) > 0;
        } else {
            SystemTabbarConfig entity = new SystemTabbarConfig();
            copyBoToEntity(bo, entity);
            entity.setEffectiveUser(String.valueOf(userId));
            entity.setEnabled(1);
            entity.setCreateUser(userId);
            // 20261020-chenweihua-name 列是 NOT NULL，而客户端的「实时保存」不一定带 name
            //（实测水印的 save-or-update 请求体里就没有 name）。服务端不兜底的话，
            // insert 直接违反非空约束 ⇒ 整个接口 500 —— 而这只在用户**第一次**保存
            // 个人配置（还没有个人行、走 insert 分支）时暴露，第二次起走 update 分支
            // 反而「正常」，极易被当成偶发问题。
            // 与 NewtabPageSettingsServiceImpl 的既有处理保持一致。
            if (!StringUtils.hasText(entity.getName())) {
                entity.setName("个人标签栏配置");
            }
            return baseMapper.insert(entity) > 0;
        }
    }

    @Override
    public SystemTabbarConfigVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemTabbarConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemTabbarConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemTabbarConfig::getEnabled, 1);
        // 20261020-chenweihua 与 save-or-update 完全同口径（effective_user+enabled=1+id 最大），
        // 两端点必须命中同一行，否则「保存到 A 行、读取 B 行」跨设备不同步
        wrapper.orderByDesc(SystemTabbarConfig::getId);
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    /**
     * 20261020-chenweihua-查「我自己的那一行」（effective_user 精确等于当前登录用户 id）。
     * 与 get-current / saveOrUpdateForCurrentUser 同一口径（id 最大的一行），读写命中同一行。
     */
    private SystemTabbarConfig findPersonalOverride() {
        String currentUserId = LoginHelper.getUserIdStr();
        if (!StringUtils.hasText(currentUserId)) {
            return null;
        }
        LambdaQueryWrapper<SystemTabbarConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemTabbarConfig::getEffectiveUser, currentUserId);
        wrapper.eq(SystemTabbarConfig::getEnabled, 1);
        wrapper.orderByDesc(SystemTabbarConfig::getId);
        wrapper.last("LIMIT 1");
        return baseMapper.selectOne(wrapper);
    }

    /**
     * 20261020-chenweihua-查全局默认行（effective_user / effective_department / effective_role 全空
     * = 不限任何人的那一行）。这是 get-matched 的最后一段回落：作用域匹配行找不到时的兜底。
     * 三个字段都要判空：只判 effective_user 会把「限定部门」的行误当全局行发给所有人。
     */
    private SystemTabbarConfig findGlobalDefault() {
        LambdaQueryWrapper<SystemTabbarConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(SystemTabbarConfig::getEffectiveUser)
                .or().eq(SystemTabbarConfig::getEffectiveUser, ""));
        wrapper.and(w -> w.isNull(SystemTabbarConfig::getEffectiveDepartment)
                .or().eq(SystemTabbarConfig::getEffectiveDepartment, ""));
        wrapper.and(w -> w.isNull(SystemTabbarConfig::getEffectiveRole)
                .or().eq(SystemTabbarConfig::getEffectiveRole, ""));
        wrapper.eq(SystemTabbarConfig::getEnabled, 1);
        wrapper.orderByDesc(SystemTabbarConfig::getId);
        wrapper.last("LIMIT 1");
        return baseMapper.selectOne(wrapper);
    }

    private SystemTabbarConfig convertToEntity(SystemTabbarConfigBo bo) {
        SystemTabbarConfig entity = new SystemTabbarConfig();
        entity.setId(bo.getId());
        entity.setName(bo.getName());
        entity.setConfigKey(bo.getConfigKey());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setIsDefault(bo.getIsDefault());
        entity.setCustomButton(bo.getCustomButton());
        entity.setButtonHeight(bo.getButtonHeight());
        entity.setTabBarButtons(bo.getTabBarButtons() != null ? JsonUtils.toJsonString(bo.getTabBarButtons()) : null);
        entity.setCustomButtons(bo.getCustomButtons() != null ? JsonUtils.toJsonString(bo.getCustomButtons()) : null);
        return entity;
    }

    private void copyBoToEntity(SystemTabbarConfigBo bo, SystemTabbarConfig entity) {
        entity.setName(bo.getName());
        entity.setConfigKey(bo.getConfigKey());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        entity.setIsDefault(bo.getIsDefault());
        entity.setCustomButton(bo.getCustomButton());
        entity.setButtonHeight(bo.getButtonHeight());
        entity.setTabBarButtons(bo.getTabBarButtons() != null ? JsonUtils.toJsonString(bo.getTabBarButtons()) : null);
        entity.setCustomButtons(bo.getCustomButtons() != null ? JsonUtils.toJsonString(bo.getCustomButtons()) : null);
    }

    private SystemTabbarConfigVo convertToVo(SystemTabbarConfig entity) {
        if (entity == null) return null;
        SystemTabbarConfigVo vo = new SystemTabbarConfigVo();
        vo.setId(entity.getId());
        vo.setName(entity.getName());
        vo.setConfigKey(entity.getConfigKey());
        vo.setEffectiveUser(entity.getEffectiveUser());
        vo.setEffectiveDepartment(entity.getEffectiveDepartment());
        vo.setEffectiveRole(entity.getEffectiveRole());
        vo.setEnabled(entity.getEnabled());
        vo.setIsDefault(entity.getIsDefault());
        vo.setCustomButton(entity.getCustomButton());
        vo.setButtonHeight(entity.getButtonHeight());
        parseJsonField(vo, entity, "getTabBarButtons", "setTabBarButtons");
        parseJsonField(vo, entity, "getCustomButtons", "setCustomButtons");
        if (entity.getCreateTime() != null) vo.setCreateTime(entity.getCreateTime().toString());
        if (entity.getUpdateTime() != null) vo.setUpdateTime(entity.getUpdateTime().toString());
        return vo;
    }

    private void parseJsonField(SystemTabbarConfigVo vo, SystemTabbarConfig entity, String getter, String setter) {
        try {
            var method = SystemTabbarConfig.class.getMethod(getter);
            String json = (String) method.invoke(entity);
            if (StringUtils.hasText(json)) {
                var voMethod = SystemTabbarConfigVo.class.getMethod(setter, Object.class);
                voMethod.invoke(vo, JsonUtils.parseObject(json, Object.class));
            }
        } catch (Exception e) {
            log.trace("parseJsonField failed", e);
        }
    }

    private List<SystemTabbarConfigVo> convertToVoList(List<SystemTabbarConfig> list) {
        List<SystemTabbarConfigVo> voList = new ArrayList<>();
        for (SystemTabbarConfig e : list) {
            voList.add(convertToVo(e));
        }
        return voList;
    }
}

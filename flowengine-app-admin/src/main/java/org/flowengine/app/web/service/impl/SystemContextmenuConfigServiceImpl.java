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
import org.flowengine.app.web.util.ScopeMatchUtils;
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
        // 20261020-chenweihua-第 1 段：个人覆盖行优先。
        // effective_user 精确等于当前登录用户 id 的那一行 =「我自己改过的那一行」。
        // 必须优先于部门/角色匹配行与全局行，否则个人覆盖会被全局行盖掉，
        // 表现为「改了没生效、换台电脑又变回去」。
        // 口径与 get-current / saveOrUpdateForCurrentUser 一致（id 最大的一行）。
        SystemContextmenuConfig personal = findPersonalOverride();
        if (personal != null) {
            return convertToVo(personal);
        }
        LambdaQueryWrapper<SystemContextmenuConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemContextmenuConfig::getEnabled, 1);
        // 作用域条件按实传参数动态拼接：原实现三个 or() 为无条件调用，
        // 任一参数缺省时拼出「AND (like ? OR )」悬空语法，SQL 直接报错
        if (StringUtils.hasText(userId) || StringUtils.hasText(deptId) || StringUtils.hasText(roleId)) {
            wrapper.and(w -> {
                boolean first = true;
                if (StringUtils.hasText(userId)) {
                    // 20261020-chenweihua-改用 CSV 边界精确匹配：原来 like '%token%' 会让 id=1
                    // 命中 effective_user='11' 的行，跨用户读到他人的悬浮球/主题/水印配置
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemContextmenuConfig.class, "effectiveUser", userId));
                    first = false;
                }
                if (StringUtils.hasText(deptId)) {
                    if (!first) w.or();
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemContextmenuConfig.class, "effectiveDepartment", deptId));
                    first = false;
                }
                if (StringUtils.hasText(roleId)) {
                    if (!first) w.or();
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemContextmenuConfig.class, "effectiveRole", roleId));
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
            wrapper.and(w -> ScopeMatchUtils.applyCsvTokenMatch(w, SystemContextmenuConfig.class, "effectiveUser", currentUserId));
        }
        // 20261020-chenweihua-第 2 段：作用域匹配行。补 orderByDesc 让选行确定，
        // 否则多行同时命中时返回哪行取决于数据库执行计划，表现为「时好时坏」。
        wrapper.orderByDesc(SystemContextmenuConfig::getId);
        wrapper.last("LIMIT 1");
        SystemContextmenuConfig matched = baseMapper.selectOne(wrapper);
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
    public boolean saveOrUpdateForCurrentUser(SystemContextmenuConfigBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemContextmenuConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemContextmenuConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemContextmenuConfig::getEnabled, 1);
        // 20261020-chenweihua 确定性选行：同用户存在多行 enabled=1 重复行时，
        // selectOne 不带 LIMIT 会直接抛 TooManyResultsException，整个保存接口 500。
        // 统一取 id 最大（最新）一行，并与 get-current 选行口径一致，保证读写命中同一行。
        wrapper.orderByDesc(SystemContextmenuConfig::getId);
        wrapper.last("LIMIT 1");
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
            // 20261020-chenweihua-name 列是 NOT NULL，而客户端的「实时保存」不一定带 name
            //（实测水印的 save-or-update 请求体里就没有 name）。服务端不兜底的话，
            // insert 直接违反非空约束 ⇒ 整个接口 500 —— 而这只在用户**第一次**保存
            // 个人配置（还没有个人行、走 insert 分支）时暴露，第二次起走 update 分支
            // 反而「正常」，极易被当成偶发问题。
            // 与 NewtabPageSettingsServiceImpl 的既有处理保持一致。
            if (!StringUtils.hasText(entity.getName())) {
                entity.setName("个人右键菜单配置");
            }
            return baseMapper.insert(entity) > 0;
        }
    }

    @Override
    public SystemContextmenuConfigVo getCurrent() {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<SystemContextmenuConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemContextmenuConfig::getEffectiveUser, String.valueOf(userId));
        wrapper.eq(SystemContextmenuConfig::getEnabled, 1);
        // 20261020-chenweihua 与 save-or-update 完全同口径（effective_user+enabled=1+id 最大），
        // 两端点必须命中同一行，否则「保存到 A 行、读取 B 行」跨设备不同步
        wrapper.orderByDesc(SystemContextmenuConfig::getId);
        wrapper.last("LIMIT 1");
        return convertToVo(baseMapper.selectOne(wrapper));
    }

    /**
     * 20261020-chenweihua-查「我自己的那一行」（effective_user 精确等于当前登录用户 id）。
     * 与 get-current / saveOrUpdateForCurrentUser 同一口径（id 最大的一行），读写命中同一行。
     */
    private SystemContextmenuConfig findPersonalOverride() {
        String currentUserId = LoginHelper.getUserIdStr();
        if (!StringUtils.hasText(currentUserId)) {
            return null;
        }
        LambdaQueryWrapper<SystemContextmenuConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemContextmenuConfig::getEffectiveUser, currentUserId);
        wrapper.eq(SystemContextmenuConfig::getEnabled, 1);
        wrapper.orderByDesc(SystemContextmenuConfig::getId);
        wrapper.last("LIMIT 1");
        return baseMapper.selectOne(wrapper);
    }

    /**
     * 20261020-chenweihua-查全局默认行（effective_user / effective_department / effective_role 全空
     * = 不限任何人的那一行）。这是 get-matched 的最后一段回落：作用域匹配行找不到时的兜底。
     * 三个字段都要判空：只判 effective_user 会把「限定部门」的行误当全局行发给所有人。
     */
    private SystemContextmenuConfig findGlobalDefault() {
        LambdaQueryWrapper<SystemContextmenuConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(SystemContextmenuConfig::getEffectiveUser)
                .or().eq(SystemContextmenuConfig::getEffectiveUser, ""));
        wrapper.and(w -> w.isNull(SystemContextmenuConfig::getEffectiveDepartment)
                .or().eq(SystemContextmenuConfig::getEffectiveDepartment, ""));
        wrapper.and(w -> w.isNull(SystemContextmenuConfig::getEffectiveRole)
                .or().eq(SystemContextmenuConfig::getEffectiveRole, ""));
        wrapper.eq(SystemContextmenuConfig::getEnabled, 1);
        wrapper.orderByDesc(SystemContextmenuConfig::getId);
        wrapper.last("LIMIT 1");
        return baseMapper.selectOne(wrapper);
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

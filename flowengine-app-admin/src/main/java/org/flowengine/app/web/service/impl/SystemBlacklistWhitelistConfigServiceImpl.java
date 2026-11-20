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
import org.flowengine.app.web.util.ScopeMatchUtils;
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
        // 20261120-chenweihua：全局默认行(is_default=1)只能走 save-or-update 按 is_default=1 upsert，
        // 表格行的 update 端点不得改到它，否则默认表单与表格配置又会互相覆盖
        if (isDefaultRow(bo.getId())) return false;
        SystemBlacklistWhitelistConfig entity = convertToEntity(bo);
        entity.setUpdateUser(LoginHelper.getUserIdStr());
        return baseMapper.updateById(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        // 20261120-chenweihua：默认行不在表格里展示，也不允许经表格删除端点删掉（删了全员默认配置就丢了）
        if (isDefaultRow(id)) return false;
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
        // 20261120-chenweihua：表格只展示按用户/部门/角色生效的配置行，全局默认行归「当前默认黑白名单设置」表单管
        excludeDefaultRow(wrapper);
        wrapper.orderByDesc(SystemBlacklistWhitelistConfig::getCreateTime);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public SystemBlacklistWhitelistConfigVo getMatched(String userId, String deptId, String roleId) {
        // 20261020-chenweihua-第 1 段：个人覆盖行优先。
        // effective_user 精确等于当前登录用户 id 的那一行 =「我自己改过的那一行」。
        // 必须优先于部门/角色匹配行与全局行，否则个人覆盖会被全局行盖掉，
        // 表现为「改了没生效、换台电脑又变回去」。
        // 20261120-chenweihua：个人实时保存已取消，这类行现在来自管理员建的表格配置
        //（含存量迁移保留的历史个人行），只匹配 is_default=0 的表格行。
        SystemBlacklistWhitelistConfig personal = findPersonalOverride();
        if (personal != null) {
            return convertToVo(personal);
        }
        LambdaQueryWrapper<SystemBlacklistWhitelistConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBlacklistWhitelistConfig::getEnabled, 1);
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
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemBlacklistWhitelistConfig.class, "effectiveUser", userId));
                    first = false;
                }
                if (StringUtils.hasText(deptId)) {
                    if (!first) w.or();
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemBlacklistWhitelistConfig.class, "effectiveDepartment", deptId));
                    first = false;
                }
                if (StringUtils.hasText(roleId)) {
                    if (!first) w.or();
                    w.nested(x -> ScopeMatchUtils.applyCsvTokenMatch(x, SystemBlacklistWhitelistConfig.class, "effectiveRole", roleId));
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
            wrapper.and(w -> ScopeMatchUtils.applyCsvTokenMatch(w, SystemBlacklistWhitelistConfig.class, "effectiveUser", currentUserId));
        }
        // 20261020-chenweihua-第 2 段：作用域匹配行。补 orderByDesc 让选行确定，
        // 否则多行同时命中时返回哪行取决于数据库执行计划，表现为「时好时坏」。
        wrapper.orderByDesc(SystemBlacklistWhitelistConfig::getId);
        wrapper.last("LIMIT 1");
        SystemBlacklistWhitelistConfig matched = baseMapper.selectOne(wrapper);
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
    public boolean saveOrUpdateForCurrentUser(SystemBlacklistWhitelistConfigBo bo) {
        // 20261120-chenweihua：语义变更——本端点保存「全局默认配置」（设置页「当前默认黑白名单设置」表单），
        // 不再按登录用户写个人行。默认与表格配置分行存储：默认行 is_default=1（每模块至多一行），
        // 表格行 is_default=0 按用户/部门/角色生效；生效值=默认+匹配表格行逐字段合并（表格优先，客户端合并）。
        // 管理员门禁在 Controller 层，普通用户改不了全局默认。
        SystemBlacklistWhitelistConfig existing = findDefaultRow();
        if (existing == null) {
            existing = new SystemBlacklistWhitelistConfig();
            existing.setTenantId(StringUtils.hasText(LoginHelper.getTenantId()) ? Long.valueOf(LoginHelper.getTenantId()) : null);
            existing.setCreateUser(LoginHelper.getUserIdStr());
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
            existing.setName("默认黑白名单配置");
        }
        if (existing.getId() != null) {
            existing.setUpdateUser(LoginHelper.getUserIdStr());
            return baseMapper.updateById(existing) > 0;
        }
        return baseMapper.insert(existing) > 0;
    }

    @Override
    public SystemBlacklistWhitelistConfigVo getCurrent() {
        // 20261120-chenweihua：与 save-or-update 读写同口径——返回全局默认行(is_default=1)。
        // 尚无默认行时返回 null，客户端回退内置默认值；管理员首次保存默认表单时 insert。
        return convertToVo(findDefaultRow());
    }

    /**
     * 20261020-chenweihua-查「指定到我的表格行」（effective_user 精确等于当前登录用户 id，id 最大的一行）。
     * 20261120-chenweihua：只匹配 is_default=0 的表格行，默认行归 get-current。
     */
    private SystemBlacklistWhitelistConfig findPersonalOverride() {
        String currentUserId = LoginHelper.getUserIdStr();
        if (!StringUtils.hasText(currentUserId)) {
            return null;
        }
        LambdaQueryWrapper<SystemBlacklistWhitelistConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBlacklistWhitelistConfig::getEffectiveUser, currentUserId);
        wrapper.eq(SystemBlacklistWhitelistConfig::getEnabled, 1);
        // 20261120-chenweihua：只匹配表格配置行，默认行归 get-current
        excludeDefaultRow(wrapper);
        wrapper.orderByDesc(SystemBlacklistWhitelistConfig::getId);
        wrapper.last("LIMIT 1");
        return baseMapper.selectOne(wrapper);
    }

    /**
     * 20261020-chenweihua-查全局默认行（effective_user / effective_department / effective_role 全空
     * = 不限任何人的那一行）。这是 get-matched 的最后一段回落：作用域匹配行找不到时的兜底。
     * 三个字段都要判空：只判 effective_user 会把「限定部门」的行误当全局行发给所有人。
     */
    private SystemBlacklistWhitelistConfig findGlobalDefault() {
        LambdaQueryWrapper<SystemBlacklistWhitelistConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.and(w -> w.isNull(SystemBlacklistWhitelistConfig::getEffectiveUser)
                .or().eq(SystemBlacklistWhitelistConfig::getEffectiveUser, ""));
        wrapper.and(w -> w.isNull(SystemBlacklistWhitelistConfig::getEffectiveDepartment)
                .or().eq(SystemBlacklistWhitelistConfig::getEffectiveDepartment, ""));
        wrapper.and(w -> w.isNull(SystemBlacklistWhitelistConfig::getEffectiveRole)
                .or().eq(SystemBlacklistWhitelistConfig::getEffectiveRole, ""));
        wrapper.eq(SystemBlacklistWhitelistConfig::getEnabled, 1);
        // 20261120-chenweihua：这里兜底的是「三 scope 全空的表格行」（历史全局表格配置），
        // 必须排除 is_default=1 的默认表单行，否则默认行会经 get-matched 二次下发、合并优先级错乱
        excludeDefaultRow(wrapper);
        wrapper.orderByDesc(SystemBlacklistWhitelistConfig::getId);
        wrapper.last("LIMIT 1");
        return baseMapper.selectOne(wrapper);
    }

    /**
     * 20261120-chenweihua：查全局默认行（is_default=1，每模块至多一行；
     * 历史脏数据若有多行取 id 最大，保证 get-current 与 save-or-update 读写命中同一行）。
     */
    private SystemBlacklistWhitelistConfig findDefaultRow() {
        LambdaQueryWrapper<SystemBlacklistWhitelistConfig> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SystemBlacklistWhitelistConfig::getIsDefault, 1);
        wrapper.orderByDesc(SystemBlacklistWhitelistConfig::getId);
        wrapper.last("LIMIT 1");
        return baseMapper.selectOne(wrapper);
    }

    /** 20261120-chenweihua：判断指定 id 是否全局默认行（update/delete 的守卫） */
    private boolean isDefaultRow(Long id) {
        SystemBlacklistWhitelistConfig entity = baseMapper.selectById(id);
        return entity != null && Integer.valueOf(1).equals(entity.getIsDefault());
    }

    /**
     * 20261120-chenweihua：查询条件排除全局默认行。存量行 is_default 可能为 NULL，
     * SQL 里 NULL<>1 结果是 NULL 会把存量行一并误排除，必须写成 IS NULL OR <>1。
     */
    private void excludeDefaultRow(LambdaQueryWrapper<SystemBlacklistWhitelistConfig> wrapper) {
        wrapper.and(w -> w.isNull(SystemBlacklistWhitelistConfig::getIsDefault).or().ne(SystemBlacklistWhitelistConfig::getIsDefault, 1));
    }

    private SystemBlacklistWhitelistConfig convertToEntity(SystemBlacklistWhitelistConfigBo bo) {
        SystemBlacklistWhitelistConfig entity = new SystemBlacklistWhitelistConfig();
        entity.setId(bo.getId());
        entity.setName(bo.getName());
        entity.setEffectiveUser(bo.getEffectiveUser());
        entity.setEffectiveDepartment(bo.getEffectiveDepartment());
        entity.setEffectiveRole(bo.getEffectiveRole());
        entity.setEnabled(bo.getEnabled());
        // 20261120-chenweihua：create/update 只产出表格行，is_default 不接受客户端传值，
        // 否则客户端可伪造默认行或把表格行标成默认行，破坏「每模块至多一行默认」的约束
        entity.setIsDefault(0);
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
        // 20261120-chenweihua：is_default 由调用方按行类型强制赋值（默认行=1），不接受客户端覆盖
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

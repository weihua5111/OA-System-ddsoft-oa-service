package org.flowengine.system.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.constant.CacheNames;
import org.flowengine.common.core.utils.StreamUtils;
import org.flowengine.common.redis.utils.CacheUtils;
import org.flowengine.system.domain.SysRoleDept;
import org.flowengine.system.mapper.SysDeptMapper;
import org.flowengine.system.mapper.SysRoleDeptMapper;
import org.flowengine.system.service.ISysDataScopeService;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 数据权限 实现
 * <p>
 * 注意: 此Service内不允许调用标注`数据权限`注解的方法
 * 例如: deptMapper.selectList 此 selectList 方法标注了`数据权限`注解 会出现循环解析的问题
 *
 * @author 陈伟华
 */
@Slf4j
@RequiredArgsConstructor
@Service("sdss")
public class SysDataScopeServiceImpl implements ISysDataScopeService {

    private final SysRoleDeptMapper roleDeptMapper;
    private final SysDeptMapper deptMapper;

    /**
     * 获取角色自定义权限
     *
     * @param roleId 角色Id
     * @return 部门Id组
     */
    @Cacheable(cacheNames = CacheNames.SYS_ROLE_CUSTOM, key = "#roleId", condition = "#roleId != null")
    @Override
    public String getRoleCustom(Long roleId) {
        if (ObjectUtil.isNull(roleId)) {
            return "-1";
        }
        List<SysRoleDept> list = roleDeptMapper.selectList(
            new LambdaQueryWrapper<SysRoleDept>()
                .select(SysRoleDept::getDeptId)
                .eq(SysRoleDept::getRoleId, roleId));
        if (CollUtil.isNotEmpty(list)) {
            return StreamUtils.join(list, rd -> Convert.toStr(rd.getDeptId()));
        }
        return "-1";
    }

    /**
     * 获取部门及以下权限
     *
     * @param deptId 部门Id
     * @return 部门Id组
     */
    @Cacheable(cacheNames = CacheNames.SYS_DEPT_AND_CHILD, key = "#deptId", condition = "#deptId != null")
    @Override
    public String getDeptAndChild(Long deptId) {
        if (ObjectUtil.isNull(deptId)) {
            return "-1";
        }
        List<Long> deptIds = deptMapper.selectDeptAndChildById(deptId);
        return CollUtil.isNotEmpty(deptIds) ? StreamUtils.join(deptIds, Convert::toStr) : "-1";
    }

    /**
     * 【2026-08-09 缓存一致】主动刷新"部门及以下权限"缓存。
     * 部门信息（name/status/ancestors）变更后应主动重算并写入 Redis，
     * 避免下次 getDeptAndChild 穿透到 DB。
     *
     * @param deptId 部门ID
     */
    public void primeDeptAndChildCache(Long deptId) {
        if (deptId == null) return;
        try {
            List<Long> deptIds = deptMapper.selectDeptAndChildById(deptId);
            String value = CollUtil.isNotEmpty(deptIds) ? StreamUtils.join(deptIds, Convert::toStr) : "-1";
            CacheUtils.put(CacheNames.SYS_DEPT_AND_CHILD, deptId, value);
        } catch (Exception ex) {
            log.warn("[primeDeptAndChildCache] 预热部门权限缓存失败 deptId={} err={}", deptId, ex.getMessage());
        }
    }

}

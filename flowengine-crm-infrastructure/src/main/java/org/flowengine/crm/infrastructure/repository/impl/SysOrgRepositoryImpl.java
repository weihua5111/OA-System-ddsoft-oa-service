package org.flowengine.crm.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.crm.domain.repository.SysOrgRepository;
import org.flowengine.crm.infrastructure.sys.mapper.SysDeptProfileMapper;
import org.flowengine.crm.infrastructure.sys.mapper.SysUserProfileMapper;
import org.flowengine.crm.infrastructure.sys.persistence.SysDeptProfilePO;
import org.flowengine.crm.infrastructure.sys.persistence.SysUserProfilePO;
import org.springframework.stereotype.Repository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 20261104-chenweihua
 * 组织架构只读端口实现（BP-04）。
 *
 * <p>零 XML、零裸 SQL：用 BaseMapper + LambdaQueryWrapper 读宿主的 sys_dept / sys_user。
 * 领域层与应用层看不到宿主表的 PO，只认 {@link SysOrgRepository} 的返回值。
 */
@Repository
@RequiredArgsConstructor
public class SysOrgRepositoryImpl implements SysOrgRepository {

    private final SysDeptProfileMapper deptMapper;

    private final SysUserProfileMapper userMapper;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private static final String NOT_DELETED = "0";

    @Override
    public Long selectDeptLeader(Long deptId) {
        if (deptId == null) {
            return null;
        }
        LambdaQueryWrapper<SysDeptProfilePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysDeptProfilePO::getDeptId, deptId)
                .eq(SysDeptProfilePO::getDelFlag, NOT_DELETED)
                .isNotNull(SysDeptProfilePO::getLeader)
                .last("LIMIT 1");
        SysDeptProfilePO dept = deptMapper.selectOne(wrapper);
        if (dept == null) {
            return null;
        }
        return dept.getLeader();
    }

    @Override
    public String selectUserNickName(Long userId) {
        if (userId == null) {
            return null;
        }
        LambdaQueryWrapper<SysUserProfilePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUserProfilePO::getUserId, userId)
                .eq(SysUserProfilePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        SysUserProfilePO user = userMapper.selectOne(wrapper);
        if (user == null) {
            return null;
        }
        return user.getNickName();
    }

    @Override
    public Map<Long, String> selectUserNickNames(List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        LambdaQueryWrapper<SysUserProfilePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.in(SysUserProfilePO::getUserId, userIds)
                .eq(SysUserProfilePO::getDelFlag, NOT_DELETED);
        Map<Long, String> names = new LinkedHashMap<>();
        for (SysUserProfilePO user : userMapper.selectList(wrapper)) {
            names.put(user.getUserId(), user.getNickName());
        }
        return names;
    }

    @Override
    public Long selectUserDeptId(Long userId) {
        if (userId == null) {
            return null;
        }
        LambdaQueryWrapper<SysUserProfilePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SysUserProfilePO::getUserId, userId)
                .eq(SysUserProfilePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        SysUserProfilePO user = userMapper.selectOne(wrapper);
        if (user == null) {
            return null;
        }
        return user.getDeptId();
    }
}

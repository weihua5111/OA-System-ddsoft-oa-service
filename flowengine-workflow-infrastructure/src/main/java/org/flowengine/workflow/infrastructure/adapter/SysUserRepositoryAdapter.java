package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * 系统用户仓储适配器（DDD Infrastructure 层 / 防腐层实现）
 * <p>
 * 将 SysUserPO 转换为领域模型 SysUser，
 * 隔断 application 层对 infrastructure 持久化对象的直接依赖。
 *
 * @author weihua
 * @date 2026-09-04
 */
@Component
@RequiredArgsConstructor
public class SysUserRepositoryAdapter implements SysUserRepository {

    private final SysUserMapper sysUserMapper;

    @Override
    public SysUser findByUserId(Long userId) {
        SysUserPO po = sysUserMapper.selectByUserId(userId);
        return po == null ? null : toDomain(po);
    }

    /**
     * 批量查询。
     * <p>
     * 20261014-A0-2 第 6 批：原 ProcessInstanceQueryService 直连
     * {@code sysUserMapper.selectByUserIds}，自定义 SQL 原样转发，空列表不下发 SQL。
     */
    @Override
    public List<SysUser> findByUserIds(List<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }
        List<SysUserPO> poList = sysUserMapper.selectByUserIds(userIds);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(SysUserRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 批量按部门ID查询。
     * <p>
     * 20261014-A0-2 第 6 批：原 DeptUserTreeService 直连 {@code sysUserMapper.selectByDeptIds}，
     * 自定义 SQL 原样转发（含其 {@code ORDER BY u.dept_id, u.user_id}），空列表不下发 SQL。
     */
    @Override
    public List<SysUser> findByDeptIds(List<Long> deptIds) {
        if (deptIds == null || deptIds.isEmpty()) {
            return List.of();
        }
        List<SysUserPO> poList = sysUserMapper.selectByDeptIds(deptIds);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(SysUserRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    /**
     * 持久化对象转领域模型
     */
    private static SysUser toDomain(SysUserPO po) {
        return SysUser.builder()
                .userId(po.getUserId())
                .deptId(po.getDeptId())
                .userName(po.getUserName())
                .nickName(po.getNickName())
                .avatar(po.getAvatar())
                .email(po.getEmail())
                .phonenumber(po.getPhonenumber())
                .sex(po.getSex())
                .postId(po.getPostId())
                .postName(po.getPostName())
                .departmentName(po.getDepartmentName())
                .delFlag(po.getDelFlag())
                .build();
    }
}

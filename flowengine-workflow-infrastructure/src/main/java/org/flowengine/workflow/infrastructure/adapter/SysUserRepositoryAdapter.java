package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.infrastructure.sys.mapper.SysUserMapper;
import org.flowengine.workflow.infrastructure.sys.persistence.SysUserPO;
import org.springframework.stereotype.Component;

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

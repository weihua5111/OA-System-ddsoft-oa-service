package org.flowengine.pm.application.support;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 资源域数据范围（20261128-chenweihua）
 * <p>
 * 依赖：PmMemberRepository（我参与的项目与角色）。
 * 被依赖：PmResourceApplicationService 的负载/容量/请假读写。
 * 约束：资源域是跨项目视图，此前只校验系统权限（pm:resource:*），
 * 任何拿到该权限的人都能读写全员工时与请假；本类把范围收敛为
 * 「superadmin 全量 / 我作为 owner|admin 的项目成员 / 本人」，越界一律 403。
 */
@Component
@RequiredArgsConstructor
public class PmResourceScope {

    private final PmMemberRepository memberRepository;

    /** 可见用户集：superadmin 返回 null 表示不过滤；否则为「我的项目成员 ∪ 我本人」 */
    public Set<Long> visibleUserIds() {
        if (LoginHelper.isSuperAdmin()) {
            return null;
        }
        Set<Long> out = new LinkedHashSet<>();
        Long me = LoginHelper.getUserId();
        if (me != null) {
            out.add(me);
        }
        List<Long> managedProjectIds = managedProjectIds();
        if (managedProjectIds.isEmpty()) {
            return out;
        }
        LambdaQueryWrapper<PmMember> w = new LambdaQueryWrapper<>();
        w.select(PmMember::getUserId).in(PmMember::getProjectId, managedProjectIds);
        memberRepository.selectList(w).stream().map(PmMember::getUserId).filter(java.util.Objects::nonNull).forEach(out::add);
        return out;
    }

    /** 写操作目标用户校验：容量/请假只能改自己或自己项目内成员 */
    public void requireUser(Long userId) {
        if (userId == null) {
            throw new ServiceException("用户ID不能为空");
        }
        Set<Long> allowed = visibleUserIds();
        if (allowed != null && !allowed.contains(userId)) {
            throw new ServiceException("无权维护该成员的资源数据（不在你负责的项目内）", 403);
        }
    }

    /** 批量查询入参收敛：传了越界 userId 直接拒绝，而不是静默过滤（避免误以为查到了） */
    public List<Long> filterRequested(List<Long> requested) {
        if (requested == null || requested.isEmpty()) {
            return List.of();
        }
        Set<Long> allowed = visibleUserIds();
        if (allowed == null) {
            return requested.stream().distinct().toList();
        }
        List<Long> denied = requested.stream().filter(id -> !allowed.contains(id)).distinct().toList();
        if (!denied.isEmpty()) {
            throw new ServiceException("无权查看该成员资源负载：" + denied.size() + " 人不在你负责的项目内", 403);
        }
        return requested.stream().distinct().toList();
    }

    private List<Long> managedProjectIds() {
        Long me = LoginHelper.getUserId();
        if (me == null) {
            return List.of();
        }
        LambdaQueryWrapper<PmMember> w = new LambdaQueryWrapper<>();
        w.select(PmMember::getProjectId)
         .eq(PmMember::getUserId, me)
         .in(PmMember::getRoleCode, List.of("owner", "admin"));
        return memberRepository.selectList(w).stream().map(PmMember::getProjectId).toList();
    }
}

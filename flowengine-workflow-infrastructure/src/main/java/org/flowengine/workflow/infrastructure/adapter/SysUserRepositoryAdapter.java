package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.infrastructure.sys.mapper.SysRoleMapper;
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
 */
@Component
@RequiredArgsConstructor
public class SysUserRepositoryAdapter implements SysUserRepository {

    private final SysUserMapper sysUserMapper;

    /** {R} 角色名求值需要联查 sys_role，复用同域 SysRoleMapper */
    private final SysRoleMapper sysRoleMapper;

    @Override
    public SysUser findByUserId(Long userId) {
        SysUserPO po = sysUserMapper.selectByUserId(userId);
        return po == null ? null : toDomain(po);
    }

    /**
     * 查询用户角色名称列表，等价转发 SysRoleMapper 自定义 SQL。
     */
    @Override
    public List<String> findRoleNamesByUserId(Long userId) {
        if (userId == null) {
            return List.of();
        }
        List<String> names = sysRoleMapper.selectRoleNamesByUserId(userId);
        return names == null ? List.of() : names;
    }

    /**
     * 批量查询。
     * <p>
     * 2 第 6 批：原 ProcessInstanceQueryService 直连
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
     * 2 第 6 批：原 DeptUserTreeService 直连 {@code sysUserMapper.selectByDeptIds}，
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
     * 按登录名或昵称查询。
     * <p>
     * 为详情页补发起人姓名/部门而扩展。{@code fe_wf_inst_info.starter}
     * 在 ExternalUseService 路径下写的是 loginName（甚至字面量 "guest"），不是数字 ID，
     * 只有本方法能吃下这种形态。复用 Mapper 里既有的 selectByUserNameOrNickName，不新增 SQL。
     */
    @Override
    public List<SysUser> findByUserNameOrNickName(String userName) {
        if (userName == null || userName.isBlank()) {
            return List.of();
        }
        List<SysUserPO> poList = sysUserMapper.selectByUserNameOrNickName(userName);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(SysUserRepositoryAdapter::toDomain)
                .collect(Collectors.toList());
    }

    // ==================== AD-002 第五批新增（ProcessDefinitionApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 单参原样转交，返回值不做加工（含 null）。 */
    @Override
    public List<Long> findPostIdsByUserId(Long userId) {
        return sysUserMapper.selectPostIdsByUserId(userId);
    }

    /** {@inheritDoc} 单参原样转交 SysRoleMapper 自定义 SQL，返回值不做加工（含 null）。 */
    @Override
    public List<Long> findRoleIdsByUserId(Long userId) {
        return sysRoleMapper.selectRoleIdsByUserId(userId);
    }

    // ==================== AD-002 第六批新增（SubmitPostProcess/ProcessInfo 注入端口化，薄委托） ====================

    /**
     * {@inheritDoc}
     * <p>20261212-chenweihua：单参原样转交 selectUserDetailById(String) 自定义 SQL，
     * 未命中返回 null；类型转换异常不吞（调用方按迁移前口径捕获降级）。
     */
    @Override
    public SysUser findUserDetailById(String userId) {
        SysUserPO po = sysUserMapper.selectUserDetailById(userId);
        return po == null ? null : toDomain(po);
    }

    /** {@inheritDoc} 单参原样转交 selectByLoginName 自定义 SQL，未命中返回 null，异常不吞。 */
    @Override
    public SysUser findByLoginName(Long userId) {
        SysUserPO po = sysUserMapper.selectByLoginName(userId);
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

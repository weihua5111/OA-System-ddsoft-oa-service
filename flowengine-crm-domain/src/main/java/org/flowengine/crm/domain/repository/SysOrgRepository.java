package org.flowengine.crm.domain.repository;

import java.util.List;
import java.util.Map;

/**
 * CRM 组织架构只读端口（BP-04）。
 *
 * <p>20261104-chenweihua：审批单要有「当前审批人」，就得知道**该指派给谁**。
 * 宿主 {@code sys_dept.leader}（部门负责人）就是现成的来源 ——
 * 提交审批时把审批人指派为申请人所在部门的负责人，
 * 指派之后服务端就能真正拒绝「不是指派人的审批请求」。
 *
 * <p>CRM 域不依赖宿主的 system 模块，所以在这层开一个只读端口，
 * 由 infrastructure 侧的兼容映射实现（与 BP-05a-2 的员工档案同一套路）。
 */
public interface SysOrgRepository {

    /**
     * 查部门负责人。
     *
     * @param deptId 部门 id
     * @return 负责人 user_id；部门不存在或没配负责人时返回 null
     */
    Long selectDeptLeader(Long deptId);

    /**
     * 查用户昵称。
     *
     * @param userId 用户 id
     * @return 昵称；查不到返回 null
     */
    String selectUserNickName(Long userId);

    /**
     * 批量查用户昵称。
     *
     * <p>20261102-chenweihua（BP-07）：原型《模板分类管理》表有一列「创建人员」，
     * 列表页要显示它 —— 逐行调 {@link #selectUserNickName(Long)} 就是 N+1，
     * 所以这里给一个批量版本。
     *
     * @param userIds 用户 id 集合
     * @return user_id → 昵称；查不到的用户不出现在结果里
     */
    Map<Long, String> selectUserNickNames(List<Long> userIds);

    /**
     * 查用户所属部门 id。
     *
     * @param userId 用户 id
     * @return 部门 id；查不到返回 null
     */
    Long selectUserDeptId(Long userId);
}

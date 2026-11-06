package org.flowengine.crm.application.support;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.crm.domain.repository.SysOrgRepository;
import org.springframework.stereotype.Component;

/**
 * CRM 审批人指派解析器（BP-04）。
 *
 * <p>20261104-chenweihua：此前审批单创建时<b>从不写 current_approver_id</b> ——
 * 于是「谁能审批」100% 由权限码决定，任何持 {@code crm:order:approve} 的人
 * 都能批任意订单，包括自己提交的那张。订单服务里那段「审批人身份校验」因此是死代码：
 * 字段恒为 null，永远走「无值则放行」的分支。
 *
 * <p>本类给出指派规则：**申请人所在部门的负责人（sys_dept.leader）就是一级审批人**。
 * 宿主 {@code sys_dept} 本来就有这一列，不需要另造「审批人指派规则表」，
 * 也不需要用户额外配置 —— 部门负责人本来就是这个部门审批的第一顺位。
 *
 * <p><b>取不到负责人时返回 null（不指派）</b>：这时退回旧口径
 * （任何持审批权限的人都能批），并打 WARN 把「这个部门没配负责人」暴露到日志里 ——
 * 静默地把单子批给错的人，比没有审批人更糟。
 */
@Slf4j
@Component("crmApproverResolver")
@RequiredArgsConstructor
public class CrmApproverResolver {

    private final SysOrgRepository sysOrgRepository;

    /**
     * 解析一级审批人。
     *
     * @param applicantId 申请人（提交人）
     * @param deptId 单据上的部门 id；为空时按申请人的部门取
     * @return 审批人 user_id；没有可用负责人时返回 null
     */
    public Long resolveApproverId(Long applicantId, Long deptId) {
        Long targetDept = deptId;
        if (targetDept == null) {
            targetDept = sysOrgRepository.selectUserDeptId(applicantId);
        }
        if (targetDept == null) {
            log.warn("[CRM·审批指派] 找不到申请人 {} 的部门，无法指派审批人", applicantId);
            return null;
        }
        Long leader = sysOrgRepository.selectDeptLeader(targetDept);
        if (leader == null) {
            log.warn("[CRM·审批指派] 部门 {} 没有配置负责人（sys_dept.leader），该单据审批不指派审批人", targetDept);
            return null;
        }
        return leader;
    }

    /**
     * 解析审批人姓名。
     *
     * @param approverId 审批人 user_id
     * @return 姓名；取不到返回 null
     */
    public String resolveApproverName(Long approverId) {
        if (approverId == null) {
            return null;
        }
        return sysOrgRepository.selectUserNickName(approverId);
    }
}

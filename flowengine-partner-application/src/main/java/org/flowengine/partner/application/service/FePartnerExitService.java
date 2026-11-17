package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerExitApproveCmd;
import org.flowengine.partner.application.cmd.PartnerExitCancelCmd;
import org.flowengine.partner.application.cmd.PartnerExitCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerExitCreateCmd;
import org.flowengine.partner.application.cmd.PartnerRecoveryCmd;
import org.flowengine.partner.application.cmd.PartnerRecoveryHandleCmd;
import org.flowengine.partner.application.cmd.PartnerSuccessorCmd;
import org.flowengine.partner.application.dto.PartnerExitCheckItem;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerExitCase;
import org.flowengine.partner.domain.entity.FePartnerRecoveryItem;
import org.flowengine.partner.domain.entity.FePartnerSuccessorPlan;
import org.flowengine.partner.domain.query.FePartnerExitCaseQuery;
import org.flowengine.partner.domain.query.FePartnerRecoveryItemQuery;
import org.flowengine.partner.domain.query.FePartnerSuccessorPlanQuery;

import java.util.List;

/**
 * 退出流程族应用服务（契约 05 卷 §5.8 / 附录 A.100.17，真源 demo/exit.ts + governance.ts exitChecklist）。
 *
 * <p>20261116-chenweihua：一个族服务管 exitCase/successorPlan/recoveryItem 三资源（audit/商机族先例）。
 * 契约穷尽写端点：案件创建/提交/审批/取消/启动/完成 + 承接方案创建/确认/生效 + 回收项登记/启动；
 * 补全 removeSuccessor/recoverItem/writeOffItem 三 demo 动作（附录 C），否则回收项无法结清、complete 永不可达。
 * 读面补充三 list + 前置清单 checklist（后端算，7 项 partner 级跨域聚合）。
 * 完成退出落地关系保留策略（partner 状态变更 + 角色级联 + 变更流水）。</p>
 */
public interface FePartnerExitService {

    /** 退出案件分页（读面补充） */
    PageResult<FePartnerExitCase> pageCase(int pageNum, int pageSize, FePartnerExitCaseQuery query);

    /** 发起退出：查重门禁（同伙伴不可重复发起），缺省 draft，编号后端生成，返回新 id */
    Long createCase(PartnerExitCreateCmd cmd);

    /** 提交核查：仅草稿，置清单核查，返回含阻塞项数的成功文案 */
    String submitCase(Long id);

    /** 审批：仅清单核查中，审批人≠发起人 + 意见必填 + 清单阻塞项未清零禁止批准 */
    void approveCase(Long id, PartnerExitApproveCmd cmd);

    /** 取消：草稿/清单核查/已批准可取消，操作人 + 原因必填 */
    void cancelCase(Long id, PartnerExitCancelCmd cmd);

    /** 启动执行：仅已批准，置执行中 + 启动日期当日 */
    void startCase(Long id);

    /** 完成退出：仅执行中，经办人 + 说明必填 + 回收全结清 + 承接全覆盖门禁，落地关系保留策略 */
    void completeCase(Long id, PartnerExitCompleteCmd cmd);

    /** 退出前置清单（后端算）：7 项 partner 级跨域聚合，任一项 blocked 则不可批准 */
    List<PartnerExitCheckItem> checklist(Long id);

    /** 承接方案分页（读面补充） */
    PageResult<FePartnerSuccessorPlan> pageSuccessor(int pageNum, int pageSize, FePartnerSuccessorPlanQuery query);

    /** 新增承接方案：仅已批准/执行中案件，承接方 qualified 且≠退出方 + 份额合计≤1，缺省 proposed，返回新 id */
    Long createSuccessor(PartnerSuccessorCmd cmd);

    /** 确认承接方案：仅待确认且案件已批准/执行中，置已确认 + 确认日期当日 */
    void confirmSuccessor(Long id);

    /** 生效承接方案：仅执行中案件的已确认方案，置承接生效 */
    void activateSuccessor(Long id);

    /** 移除承接方案：仅待确认，逻辑删 */
    void removeSuccessor(Long id);

    /** 回收项分页（读面补充） */
    PageResult<FePartnerRecoveryItem> pageRecovery(int pageNum, int pageSize, FePartnerRecoveryItemQuery query);

    /** 登记回收项：仅已批准/执行中案件，名称/数量/金额校验，缺省 pending，返回新 id */
    Long createRecovery(PartnerRecoveryCmd cmd);

    /** 启动回收：仅待回收，负责人必填，置回收中 */
    void handleRecovery(Long id, PartnerRecoveryHandleCmd cmd);

    /** 确认回收：仅回收中，负责人 + 回收说明必填，置已回收 + 结清日期当日 */
    void recoverItem(Long id, PartnerRecoveryHandleCmd cmd);

    /** 核销回收项：待回收/回收中可核销，经办人 + 核销原因必填，置已核销 + 结清日期当日 */
    void writeOffItem(Long id, PartnerRecoveryHandleCmd cmd);
}
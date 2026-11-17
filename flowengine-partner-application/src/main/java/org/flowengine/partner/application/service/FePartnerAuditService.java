package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerAlertResolveCmd;
import org.flowengine.partner.application.cmd.PartnerAuditCompleteCmd;
import org.flowengine.partner.application.cmd.PartnerAuditFindingCmd;
import org.flowengine.partner.application.cmd.PartnerAuditPlanCmd;
import org.flowengine.partner.application.cmd.PartnerAuditVerifyCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAuditFinding;
import org.flowengine.partner.domain.entity.FePartnerAuditPlan;
import org.flowengine.partner.domain.entity.FePartnerMonitorAlert;
import org.flowengine.partner.domain.query.FePartnerAuditFindingQuery;
import org.flowengine.partner.domain.query.FePartnerAuditPlanQuery;
import org.flowengine.partner.domain.query.FePartnerMonitorAlertQuery;

/**
 * 专项合规审计族应用服务（契约 05 卷 §5.7 / 附录 A.100.16，真源 demo/audit.ts）。
 *
 * <p>20261116-chenweihua：一个族服务管 auditPlan/finding/monitorAlert 三资源（商机族先例）。
 * 契约穷尽写端点：计划创建/启动/完成/取消 + 发现项登记/整改/验证/关闭 + 告警认领/解除；
 * 读面补充三 list（契约 §5.7 未定义读面，audit 无 owner 列不做三档收敛）。
 * monitorAlert 契约无 create 端点（系统/KYB 派生）。</p>
 */
public interface FePartnerAuditService {

    /** 审核计划分页（读面补充） */
    PageResult<FePartnerAuditPlan> pagePlan(int pageNum, int pageSize, FePartnerAuditPlanQuery query);

    /** 新建审核计划：缺省 planned，编号后端生成，返回新 id */
    Long createPlan(PartnerAuditPlanCmd cmd);

    /** 启动审核：仅待审核，置审核中 + 实际日期当日 */
    void startPlan(Long id);

    /** 完成审核：仅审核中，得分 0–100 + 结论必填 */
    void completePlan(Long id, PartnerAuditCompleteCmd cmd);

    /** 取消审核：已完成/已取消不可取消，原因必填 */
    void cancelPlan(Long id, String reason);

    /** 发现项分页（读面补充） */
    PageResult<FePartnerAuditFinding> pageFinding(int pageNum, int pageSize, FePartnerAuditFindingQuery query);

    /** 登记发现项：partnerId 借父审核，整改期限按严重度后端算，返回成功文案 */
    String createFinding(PartnerAuditFindingCmd cmd);

    /** 提交整改：仅待整改，整改说明必填 */
    void rectifyFinding(Long id, String note);

    /** 验证发现项：仅整改中，验证人≠责任人；通过置已验证，未通过退回待整改并清空整改说明 */
    void verifyFinding(Long id, PartnerAuditVerifyCmd cmd);

    /** 关闭发现项：仅已验证 */
    void closeFinding(Long id);

    /** 监控告警分页（读面补充） */
    PageResult<FePartnerMonitorAlert> pageAlert(int pageNum, int pageSize, FePartnerMonitorAlertQuery query);

    /** 认领告警：仅待处理，认领人必填 */
    void acknowledgeAlert(Long id, String handler);

    /** 解除告警：已解除不可重复处理，处理人 + 解除说明必填 */
    void resolveAlert(Long id, PartnerAlertResolveCmd cmd);
}
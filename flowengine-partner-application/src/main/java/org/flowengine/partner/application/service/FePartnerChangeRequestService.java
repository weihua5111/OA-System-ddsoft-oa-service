package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerChangeImplementCmd;
import org.flowengine.partner.application.cmd.PartnerChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerChangeSubmitCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerChangeRequest;
import org.flowengine.partner.domain.query.FePartnerChangeRequestQuery;

/**
 * 变更申请应用服务（契约 05 卷 §5.9 专项族 change / 附录 A.100.21，真源 demo/change.ts）。
 *
 * <p>20261116-chenweihua：pending →（review）approved/rejected；approved →（implement）implemented。
 * submit 返回成功文案「变更已提交：{伙伴简称} · {标题}，等待审批」（demo submitChange 返回 boolean 非 id，契约明列文案 ⇒ R.okMsg）；
 * review 契约未列成功文案 ⇒ void（demo toast 不复刻）；implement 返回「变更 {changeNo} 已实施，生效日期 {effectiveDate}」。
 * 编号 CR-年份-完整雪花（demo 尾 4 位会碰撞）；type/impact 按附录必填枚举校验（比 demo 严）。</p>
 */
public interface FePartnerChangeRequestService {

    /** 变更申请分页（partnerId/type/status/impact/keyword 过滤） */
    PageResult<FePartnerChangeRequest> pageChange(int pageNum, int pageSize, FePartnerChangeRequestQuery query);

    /** 提交变更：必填门禁（join 文案），缺省 pending、编号后端生成、提交日期当日，返回成功文案 */
    String submit(PartnerChangeSubmitCmd cmd);

    /** 审批变更：仅待审批，审批人≠提交人 + 意见必填 + 结论枚举校验，置 approved/rejected */
    void review(Long id, PartnerChangeReviewCmd cmd);

    /** 实施变更：仅已批准，生效日期 + 实施说明 + 实施人必填，置 implemented，返回成功文案 */
    String implement(Long id, PartnerChangeImplementCmd cmd);
}

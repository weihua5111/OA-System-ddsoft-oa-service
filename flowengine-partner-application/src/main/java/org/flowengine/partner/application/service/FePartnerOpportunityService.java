package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerCertRenewCmd;
import org.flowengine.partner.application.cmd.PartnerLeadConvertCmd;
import org.flowengine.partner.application.cmd.PartnerOppCloseCmd;
import org.flowengine.partner.application.cmd.PartnerOppReviewCmd;
import org.flowengine.partner.application.cmd.PartnerOpportunityCmd;
import org.flowengine.partner.application.cmd.PartnerSolutionCmd;
import org.flowengine.partner.application.cmd.PartnerSolutionReviewCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerLead;
import org.flowengine.partner.domain.entity.FePartnerOpportunity;
import org.flowengine.partner.domain.query.FePartnerLeadQuery;
import org.flowengine.partner.domain.query.FePartnerOpportunityQuery;

/**
 * 专项商机族应用服务（契约 05 卷 §5.2 / 附录 A.100.9，真源 demo/opportunity.ts）。
 *
 * <p>20261116-chenweihua：一个族服务管 opportunity/lead/jointSolution/milestone/winReview/ecoCert
 * 六资源（Fulfillment/Settlement 族服务先例）。契约穷尽 12 端点：两个 list + 商机报备/推进/关闭/补录复盘
 * + 线索转化 + 方案创建/提交/审批 + 里程碑完成 + 认证续期。
 * lead/milestone/ecoCert 契约未定义 create 端点（缺口见 §5.13）。</p>
 */
public interface FePartnerOpportunityService {

    /** 专项商机分页（owner 档三档收敛） */
    PageResult<FePartnerOpportunity> pageOpportunity(int pageNum, int pageSize, FePartnerOpportunityQuery query);

    /** 线索分页（owner 档三档收敛） */
    PageResult<FePartnerLead> pageLead(int pageNum, int pageSize, FePartnerLeadQuery query);

    /** 商机报备：仅 qualified 伙伴，缺省 stage=lead/source=伙伴报备/owner=登录昵称，返回新 id */
    Long createOpportunity(PartnerOpportunityCmd cmd);

    /** 阶段推进：lead→qualified→proposal→negotiation，商务中之后走关闭 */
    void advanceOpportunity(Long id);

    /** 赢单/丢单关闭：必填原因/教训/复盘人，同步生成复盘归档 */
    void closeOpportunity(PartnerOppCloseCmd cmd);

    /** 复盘补录：仅已关闭且无复盘的商机，不改商机本身 */
    void backfillReview(PartnerOppReviewCmd cmd);

    /** 线索转化：仅 new/following，承接伙伴必须 qualified，回写线索并返回新商机 id */
    Long convertLead(PartnerLeadConvertCmd cmd);

    /** 联合方案创建：分成校验全过直接 reviewing，返回新 id */
    Long createSolution(PartnerSolutionCmd cmd);

    /** 方案提交审批：仅 draft，再过一遍分成校验 */
    void submitSolution(Long id);

    /** 方案审批：仅 reviewing，复核人不得与提交人相同，通过前再校验分成 */
    void reviewSolution(PartnerSolutionReviewCmd cmd);

    /** 里程碑完成：归属借父商机守卫，置 done + 完成日期 */
    void completeMilestone(Long id);

    /** 认证续期：新有效期必须晚于今天且晚于原值，置 active */
    void renewCert(PartnerCertRenewCmd cmd);
}
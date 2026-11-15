package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerQuoteShortlistCmd;
import org.flowengine.partner.application.cmd.PartnerRfqAwardCmd;
import org.flowengine.partner.application.cmd.PartnerRfqCancelCmd;
import org.flowengine.partner.application.cmd.PartnerRfqCmd;
import org.flowengine.partner.application.cmd.PartnerRfqInviteCmd;
import org.flowengine.partner.application.cmd.PartnerRfqQuoteCmd;
import org.flowengine.partner.application.dto.PartnerRfqBriefDTO;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerAward;
import org.flowengine.partner.domain.entity.FePartnerRfq;
import org.flowengine.partner.domain.entity.FePartnerRfqQuote;
import org.flowengine.partner.domain.query.FePartnerAwardQuery;
import org.flowengine.partner.domain.query.FePartnerRfqQuery;
import org.flowengine.partner.domain.query.FePartnerRfqQuoteQuery;

import java.util.List;

/**
 * 寻源域应用服务（契约 02 卷 §2.2/§2.3/§2.4：询价 → 报价 → 比价 → 定标）。
 *
 * <p>20261115-chenweihua：rfq/quote/award 紧耦合（定标编排三表、报价触发评分），
 * 收敛到一个服务统一事务边界，只注入 Repository 端口。单据为独立 owner 档，
 * 列表经 PartnerDataScopeResolver 收敛、单条经 PartnerDocScopeGuard 守卫。
 */
public interface FePartnerSourcingService {

    // ==================== 询价单 ====================

    PageResult<FePartnerRfq> pageRfq(int pageNum, int pageSize, FePartnerRfqQuery query);

    /** 通用桥接投影（附录 A.19 简化形：quotes 计数 + awardedTo 名称） */
    PageResult<PartnerRfqBriefDTO> pageRfqBrief(int pageNum, int pageSize, FePartnerRfqQuery query);

    FePartnerRfq detailRfq(Long id);

    Long createRfq(PartnerRfqCmd cmd);

    void updateRfq(PartnerRfqCmd cmd);

    void removeRfq(List<Long> ids);

    /** 邀请供应商：进入报价中 */
    void invite(PartnerRfqInviteCmd cmd);

    /** 取消询价单：已定标禁止，原因必填 */
    void cancel(PartnerRfqCancelCmd cmd);

    // ==================== 报价 ====================

    PageResult<FePartnerRfqQuote> pageQuote(int pageNum, int pageSize, FePartnerRfqQuoteQuery query);

    /** 某询价单的全部有效报价（比价矩阵） */
    List<FePartnerRfqQuote> quotesByRfq(Long rfqId);

    /** 提交报价：同 RFQ 同伙伴去重覆盖，提交后重算评分 */
    void submitQuote(PartnerRfqQuoteCmd cmd);

    /** 入围 / 淘汰 */
    void shortlist(PartnerQuoteShortlistCmd cmd);

    void removeQuote(List<Long> ids);

    // ==================== 授标 ====================

    PageResult<FePartnerAward> pageAward(int pageNum, int pageSize, FePartnerAwardQuery query);

    /** 某询价单的全部授标（定标面板） */
    List<FePartnerAward> awardsByRfq(Long rfqId);

    /** 定标：份额合计=1、理由必填、旧授标整体替换、中标 quote→awarded 其余→rejected */
    void award(PartnerRfqAwardCmd cmd);
}
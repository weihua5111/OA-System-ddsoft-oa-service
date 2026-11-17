package org.flowengine.partner.application.service;

import org.flowengine.partner.application.dto.PartnerAnalyticsDTO;
import org.flowengine.partner.application.dto.PartnerConcentrationGroupDTO;
import org.flowengine.partner.application.dto.PartnerPeerBenchmarkDTO;
import org.flowengine.partner.domain.common.PageResult;

import java.util.List;

/**
 * 伙伴 360 分析应用服务（契约 05 卷 §5.10 专项族 analytics / 附录 A.100.24）。
 * 20261116-chenweihua：派生投影（非持久化资源），跨域批量合成（贡献/主档/记分卡/互动/财务/复审），
 * 内存计算+排序+分页。list 按 contribution 降序；concentration 按角色口径；peer 同角色对标（可 null）。
 */
public interface FePartnerAnalyticsService {

    /** 360 分析列表（RFM/强度/风险/集中度风险派生，contribution 降序分页） */
    PageResult<PartnerAnalyticsDTO> pageAnalytics(int pageNum, int pageSize);

    /** 客户集中度分组（按角色口径，topShare 降序） */
    List<PartnerConcentrationGroupDTO> concentration();

    /** 同类伙伴对标（无角色或同类&lt;2 返回 null） */
    PartnerPeerBenchmarkDTO peer(Long partnerId);
}
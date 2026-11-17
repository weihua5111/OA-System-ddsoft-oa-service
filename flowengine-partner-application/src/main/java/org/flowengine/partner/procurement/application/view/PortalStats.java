package org.flowengine.partner.procurement.application.view;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 门户平台统计（契约 06 卷 §6.8，附录 A PortalStats）。
 * 20261117-chenweihua：只暴露实时计数（项目/已发布公告/供应商/报名/投标/定标），不出现内部金额。
 *
 * @author chenweihua
 * @date 2026-11-17
 */
@Data
@Accessors(chain = true)
public class PortalStats {

    private Integer projects = 0;
    private Integer publishedNotices = 0;
    private Integer suppliers = 0;
    private Integer registrations = 0;
    private Integer bids = 0;
    private Integer awards = 0;
}
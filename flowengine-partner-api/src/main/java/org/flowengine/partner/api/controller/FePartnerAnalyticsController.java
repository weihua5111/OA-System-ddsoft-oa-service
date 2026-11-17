package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.dto.PartnerAnalyticsDTO;
import org.flowengine.partner.application.dto.PartnerConcentrationGroupDTO;
import org.flowengine.partner.application.dto.PartnerPeerBenchmarkDTO;
import org.flowengine.partner.application.service.FePartnerAnalyticsService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 伙伴 360 分析接口（契约 05 卷 §5.10 专项族 analytics：/partner/analytics，list + concentration + peer/{partnerId}）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows，contribution 降序）；
 * concentration 回 R&lt;List&gt;；peer 回 R&lt;PeerBenchmark&gt;（无角色或同类&lt;2 为 null）。
 * 权限三端点统一 partner:analytics:list（菜单迁移随收尾批补）。id 路径按 String 接收经 PartnerIds 转 Long。
 * 派生投影非持久化，无增删改端点；relationshipTimeline/analyticsMetrics 契约无端点不实现。</p>
 */
@Slf4j
@RestController("partnerAnalyticsController")
@RequestMapping("/partner/analytics")
@RequiredArgsConstructor
public class FePartnerAnalyticsController {

    private final FePartnerAnalyticsService analyticsService;

    @SaCheckPermission("partner:analytics:list")
    @GetMapping("/list")
    public TableDataInfo<PartnerAnalyticsDTO> list(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "10") int pageSize) {
        PageResult<PartnerAnalyticsDTO> result = analyticsService.pageAnalytics(pageNum, pageSize);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:analytics:list")
    @GetMapping("/concentration")
    public R<List<PartnerConcentrationGroupDTO>> concentration() {
        return R.ok(analyticsService.concentration());
    }

    @SaCheckPermission("partner:analytics:list")
    @GetMapping("/peer/{partnerId}")
    public R<PartnerPeerBenchmarkDTO> peer(@PathVariable String partnerId) {
        return R.ok(analyticsService.peer(PartnerIds.parse(partnerId)));
    }
}
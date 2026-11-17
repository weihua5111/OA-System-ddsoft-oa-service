package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerMarketingCampaignCmd;
import org.flowengine.partner.application.service.FePartnerMarketingCampaignService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerMarketingCampaign;
import org.flowengine.partner.domain.query.FePartnerMarketingCampaignQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 联合营销活动接口（契约 04 卷 §4.5 / 附录 A.55：/partner/marketingCampaign）。
 *
 * <p>20261116-chenweihua：owner 档。create 强制 usedAmount/leads/conversion=0（后端算，不收前端值）；
 * settle 核销结算 → settled（无前置守卫，demo 同源）。
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerMarketingCampaignController")
@RequestMapping("/partner/marketingCampaign")
@RequiredArgsConstructor
public class FePartnerMarketingCampaignController {

    private final FePartnerMarketingCampaignService marketingCampaignService;

    @SaCheckPermission("partner:marketing-campaign:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerMarketingCampaign> list(@RequestParam(defaultValue = "1") int pageNum,
                                                          @RequestParam(defaultValue = "10") int pageSize,
                                                          FePartnerMarketingCampaignQuery query) {
        PageResult<FePartnerMarketingCampaign> result = marketingCampaignService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:marketing-campaign:query")
    @GetMapping("/{id}")
    public R<FePartnerMarketingCampaign> detail(@PathVariable String id) {
        return R.ok(marketingCampaignService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:marketing-campaign:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerMarketingCampaignCmd cmd) {
        return R.ok("联合营销活动已创建", String.valueOf(marketingCampaignService.create(cmd)));
    }

    @SaCheckPermission("partner:marketing-campaign:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerMarketingCampaignCmd cmd) {
        marketingCampaignService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:marketing-campaign:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        marketingCampaignService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 契约 §4.5：核销结算 → settled */
    @SaCheckPermission("partner:marketing-campaign:edit")
    @PostMapping("/{id}/settle")
    public R<Void> settle(@PathVariable String id) {
        marketingCampaignService.settle(PartnerIds.parse(id));
        return R.ok("活动已核销结算");
    }
}
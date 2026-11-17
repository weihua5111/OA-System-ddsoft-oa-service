package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerDealAcceptCmd;
import org.flowengine.partner.application.cmd.PartnerDealAttributionCmd;
import org.flowengine.partner.application.cmd.PartnerOffPortalDealCmd;
import org.flowengine.partner.application.service.FePartnerOffPortalDealService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerOffPortalDeal;
import org.flowengine.partner.domain.query.FePartnerOffPortalDealQuery;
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
 * 门户外报备接口（契约 04 卷 §4.5 / 附录 A.56：/partner/offPortalDeal）。
 *
 * <p>20261116-chenweihua：owner 档。受理守卫机会归因合计 ≤100%（排除自身、排除已驳回）
 * 与同客户保护期唯一性；归因调整同守卫（文案无「不能受理」后缀）。
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerOffPortalDealController")
@RequestMapping("/partner/offPortalDeal")
@RequiredArgsConstructor
public class FePartnerOffPortalDealController {

    private final FePartnerOffPortalDealService offPortalDealService;

    @SaCheckPermission("partner:off-portal-deal:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerOffPortalDeal> list(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      FePartnerOffPortalDealQuery query) {
        PageResult<FePartnerOffPortalDeal> result = offPortalDealService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:off-portal-deal:query")
    @GetMapping("/{id}")
    public R<FePartnerOffPortalDeal> detail(@PathVariable String id) {
        return R.ok(offPortalDealService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:off-portal-deal:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerOffPortalDealCmd cmd) {
        return R.ok("操作成功", String.valueOf(offPortalDealService.create(cmd)));
    }

    @SaCheckPermission("partner:off-portal-deal:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerOffPortalDealCmd cmd) {
        offPortalDealService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:off-portal-deal:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        offPortalDealService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 契约 §4.5：受理/驳回 { id, accepted }，受理过归因合计与保护期双守卫 */
    @SaCheckPermission("partner:off-portal-deal:edit")
    @PostMapping("/accept")
    public R<Void> accept(@RequestBody PartnerDealAcceptCmd cmd) {
        offPortalDealService.accept(cmd);
        String msg = Boolean.TRUE.equals(cmd.getAccepted()) ? "报备已受理，进入保护期" : "报备已驳回";
        return R.ok(msg);
    }

    /** 契约 §4.5：修改归因比例（0–100 且机会合计 ≤100%） */
    @SaCheckPermission("partner:off-portal-deal:edit")
    @PostMapping("/{id}/attribution")
    public R<Void> attribution(@PathVariable String id, @RequestBody PartnerDealAttributionCmd cmd) {
        offPortalDealService.attribution(PartnerIds.parse(id), cmd);
        return R.ok("归因已更新");
    }
}
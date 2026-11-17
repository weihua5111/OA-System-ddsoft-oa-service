package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPriceProtectionCmd;
import org.flowengine.partner.application.cmd.PartnerProtectionSettleCmd;
import org.flowengine.partner.application.service.FePartnerPriceProtectionService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPriceProtection;
import org.flowengine.partner.domain.query.FePartnerPriceProtectionQuery;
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
 * 价格保护接口（契约 04 卷 §4.3 / 附录 A.52：/partner/priceProtection）。
 *
 * <p>20261116-chenweihua：owner 档。create 守卫保护期/库存范围/库存数量（契约比 demo 严格从契约）；
 * settle 审批/结算（approved/rejected/settled），已结算幂等拦截。
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerPriceProtectionController")
@RequestMapping("/partner/priceProtection")
@RequiredArgsConstructor
public class FePartnerPriceProtectionController {

    private final FePartnerPriceProtectionService priceProtectionService;

    @SaCheckPermission("partner:price-protection:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPriceProtection> list(@RequestParam(defaultValue = "1") int pageNum,
                                                        @RequestParam(defaultValue = "10") int pageSize,
                                                        FePartnerPriceProtectionQuery query) {
        PageResult<FePartnerPriceProtection> result = priceProtectionService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:price-protection:query")
    @GetMapping("/{id}")
    public R<FePartnerPriceProtection> detail(@PathVariable String id) {
        return R.ok(priceProtectionService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:price-protection:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerPriceProtectionCmd cmd) {
        return R.ok("价格保护申请已提交", String.valueOf(priceProtectionService.create(cmd)));
    }

    @SaCheckPermission("partner:price-protection:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerPriceProtectionCmd cmd) {
        priceProtectionService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:price-protection:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        priceProtectionService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 契约 §4.3：审批/结算 { status, opinion }，已结算幂等拦截 */
    @SaCheckPermission("partner:price-protection:edit")
    @PostMapping("/{id}/settle")
    public R<Void> settle(@PathVariable String id, @RequestBody PartnerProtectionSettleCmd cmd) {
        priceProtectionService.settle(PartnerIds.parse(id), cmd);
        String status = cmd.getStatus().trim();
        String msg;
        if ("approved".equals(status)) {
            msg = "已批准";
        } else if ("rejected".equals(status)) {
            msg = "已驳回";
        } else {
            msg = "已兑付";
        }
        return R.ok(msg);
    }
}
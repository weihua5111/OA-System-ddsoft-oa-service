package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPricePolicyCmd;
import org.flowengine.partner.application.service.FePartnerPricePolicyService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPricePolicy;
import org.flowengine.partner.domain.query.FePartnerPricePolicyQuery;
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
 * 价格政策通用资源接口（契约 03 卷通用资源 pricePolicy / 附录 A.36：/partner/pricePolicy）。
 *
 * <p>20261116-chenweihua：company 档——价格政策跨分公司统一，无归属列、豁免 owner 收敛。
 * 接口形状统一 GET list / GET {id} / POST / PUT / DELETE；list 直接返回 TableDataInfo（顶层 rows）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerPricePolicyController")
@RequestMapping("/partner/pricePolicy")
@RequiredArgsConstructor
public class FePartnerPricePolicyController {

    private final FePartnerPricePolicyService pricePolicyService;

    @SaCheckPermission("partner:price-policy:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPricePolicy> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerPricePolicyQuery query) {
        PageResult<FePartnerPricePolicy> result = pricePolicyService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:price-policy:query")
    @GetMapping("/{id}")
    public R<FePartnerPricePolicy> detail(@PathVariable String id) {
        return R.ok(pricePolicyService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:price-policy:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerPricePolicyCmd cmd) {
        return R.ok("操作成功", String.valueOf(pricePolicyService.create(cmd)));
    }

    @SaCheckPermission("partner:price-policy:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerPricePolicyCmd cmd) {
        pricePolicyService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:price-policy:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        pricePolicyService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}

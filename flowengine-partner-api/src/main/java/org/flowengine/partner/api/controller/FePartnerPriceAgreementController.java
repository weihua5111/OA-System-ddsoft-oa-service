package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPriceAgreementCmd;
import org.flowengine.partner.application.service.FePartnerPriceAgreementService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPriceAgreement;
import org.flowengine.partner.domain.query.FePartnerPriceAgreementQuery;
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
 * 价格协议通用资源接口（契约 02 卷 §2.1 + 附录 A.20：/partner/priceAgreement）。
 *
 * <p>srm.vue 通用实体工作区消费。接口形状统一 GET list / GET {id} / POST / PUT / DELETE；
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerPriceAgreementController")
@RequestMapping("/partner/priceAgreement")
@RequiredArgsConstructor
public class FePartnerPriceAgreementController {

    private final FePartnerPriceAgreementService priceAgreementService;

    @SaCheckPermission("partner:priceAgreement:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPriceAgreement> list(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       FePartnerPriceAgreementQuery query) {
        PageResult<FePartnerPriceAgreement> result = priceAgreementService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:priceAgreement:query")
    @GetMapping("/{id}")
    public R<FePartnerPriceAgreement> detail(@PathVariable String id) {
        return R.ok(priceAgreementService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:priceAgreement:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerPriceAgreementCmd cmd) {
        return R.ok("操作成功", String.valueOf(priceAgreementService.create(cmd)));
    }

    @SaCheckPermission("partner:priceAgreement:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerPriceAgreementCmd cmd) {
        priceAgreementService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:priceAgreement:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        priceAgreementService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
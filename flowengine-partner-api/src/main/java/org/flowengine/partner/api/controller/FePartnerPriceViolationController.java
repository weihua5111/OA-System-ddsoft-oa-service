package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPriceViolationCmd;
import org.flowengine.partner.application.service.FePartnerPriceViolationService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPriceViolation;
import org.flowengine.partner.domain.query.FePartnerPriceViolationQuery;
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
 * 价格稽查违规通用资源接口（契约 03 卷通用资源 violation / 附录 A.41：/partner/violation）。
 *
 * <p>20261116-chenweihua：桥接简化形状，通用 CRUD。接口形状统一 GET list / GET {id} / POST / PUT / DELETE；
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerPriceViolationController")
@RequestMapping("/partner/violation")
@RequiredArgsConstructor
public class FePartnerPriceViolationController {

    private final FePartnerPriceViolationService priceViolationService;

    @SaCheckPermission("partner:violation:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPriceViolation> list(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       FePartnerPriceViolationQuery query) {
        PageResult<FePartnerPriceViolation> result = priceViolationService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:violation:query")
    @GetMapping("/{id}")
    public R<FePartnerPriceViolation> detail(@PathVariable String id) {
        return R.ok(priceViolationService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:violation:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerPriceViolationCmd cmd) {
        return R.ok("操作成功", String.valueOf(priceViolationService.create(cmd)));
    }

    @SaCheckPermission("partner:violation:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerPriceViolationCmd cmd) {
        priceViolationService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:violation:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        priceViolationService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}

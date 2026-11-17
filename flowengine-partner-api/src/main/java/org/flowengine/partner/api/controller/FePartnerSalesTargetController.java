package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerSalesTargetCmd;
import org.flowengine.partner.application.service.FePartnerSalesTargetService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerSalesTarget;
import org.flowengine.partner.domain.query.FePartnerSalesTargetQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * 销售目标通用资源接口（契约 03 卷通用资源 target / 附录 A.34 + §3.5：/partner/target）。
 *
 * <p>20261116-chenweihua：接口形状统一 GET list / GET {id} / POST / PUT / DELETE；
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。
 * 附加 GET /achievement?partnerId=&period=：达成率（比率 0–1，后端算）。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerSalesTargetController")
@RequestMapping("/partner/target")
@RequiredArgsConstructor
public class FePartnerSalesTargetController {

    private final FePartnerSalesTargetService salesTargetService;

    @SaCheckPermission("partner:target:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerSalesTarget> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerSalesTargetQuery query) {
        PageResult<FePartnerSalesTarget> result = salesTargetService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:target:query")
    @GetMapping("/{id}")
    public R<FePartnerSalesTarget> detail(@PathVariable String id) {
        return R.ok(salesTargetService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:target:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerSalesTargetCmd cmd) {
        return R.ok("操作成功", String.valueOf(salesTargetService.create(cmd)));
    }

    @SaCheckPermission("partner:target:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerSalesTargetCmd cmd) {
        salesTargetService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:target:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        salesTargetService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 达成率（比率 0–1）：按 partnerId+period 过滤后 sum(achieved)/sum(target) */
    @SaCheckPermission("partner:target:list")
    @GetMapping("/achievement")
    public R<BigDecimal> achievement(@RequestParam(required = false) String partnerId,
                                     @RequestParam(required = false) String period) {
        Long pid = StringUtils.isBlank(partnerId) ? null : PartnerIds.parse(partnerId);
        return R.ok(salesTargetService.achievement(pid, period));
    }
}

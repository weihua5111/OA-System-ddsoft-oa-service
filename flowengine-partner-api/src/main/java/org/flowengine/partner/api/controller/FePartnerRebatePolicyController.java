package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerRebatePolicyCmd;
import org.flowengine.partner.application.service.FePartnerRebatePolicyService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerRebatePolicy;
import org.flowengine.partner.domain.query.FePartnerRebatePolicyQuery;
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
 * 返利政策通用资源接口（契约 04 卷通用资源 rebatePolicy / 附录 A.37：/partner/rebatePolicy）。
 *
 * <p>20261116-chenweihua：company 档——跨分公司统一，无归属列、豁免 owner 收敛。
 * 接口形状统一 GET list / GET {id} / POST / PUT / DELETE；list 直接返回 TableDataInfo（顶层 rows）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerRebatePolicyController")
@RequestMapping("/partner/rebatePolicy")
@RequiredArgsConstructor
public class FePartnerRebatePolicyController {

    private final FePartnerRebatePolicyService rebatePolicyService;

    @SaCheckPermission("partner:rebate-policy:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerRebatePolicy> list(@RequestParam(defaultValue = "1") int pageNum,
                                                     @RequestParam(defaultValue = "10") int pageSize,
                                                     FePartnerRebatePolicyQuery query) {
        PageResult<FePartnerRebatePolicy> result = rebatePolicyService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:rebate-policy:query")
    @GetMapping("/{id}")
    public R<FePartnerRebatePolicy> detail(@PathVariable String id) {
        return R.ok(rebatePolicyService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:rebate-policy:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerRebatePolicyCmd cmd) {
        return R.ok("操作成功", String.valueOf(rebatePolicyService.create(cmd)));
    }

    @SaCheckPermission("partner:rebate-policy:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerRebatePolicyCmd cmd) {
        rebatePolicyService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:rebate-policy:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        rebatePolicyService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
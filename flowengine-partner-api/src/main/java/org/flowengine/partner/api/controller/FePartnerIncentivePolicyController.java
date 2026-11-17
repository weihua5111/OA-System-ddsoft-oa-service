package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerIncentivePolicyCmd;
import org.flowengine.partner.application.service.FePartnerIncentivePolicyService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerIncentivePolicy;
import org.flowengine.partner.domain.query.FePartnerIncentivePolicyQuery;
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
 * 统一激励政策接口（契约 04 卷 §4.2 专项族 incentive / 附录 A.49：/partner/incentive/policy）。
 *
 * <p>20261116-chenweihua：company 档——政策跨分公司统一，无归属列、豁免 owner 收敛。
 * 契约 §4.2 修改走 POST /{id}（通用 PUT 语义），同时保留通用 PUT；删除为软删（计提记录保留）。
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerIncentivePolicyController")
@RequestMapping("/partner/incentive/policy")
@RequiredArgsConstructor
public class FePartnerIncentivePolicyController {

    private final FePartnerIncentivePolicyService incentivePolicyService;

    @SaCheckPermission("partner:incentive-policy:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerIncentivePolicy> list(@RequestParam(defaultValue = "1") int pageNum,
                                                        @RequestParam(defaultValue = "10") int pageSize,
                                                        FePartnerIncentivePolicyQuery query) {
        PageResult<FePartnerIncentivePolicy> result = incentivePolicyService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:incentive-policy:query")
    @GetMapping("/{id}")
    public R<FePartnerIncentivePolicy> detail(@PathVariable String id) {
        return R.ok(incentivePolicyService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:incentive-policy:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerIncentivePolicyCmd cmd) {
        return R.ok("激励政策已新增", String.valueOf(incentivePolicyService.create(cmd)));
    }

    @SaCheckPermission("partner:incentive-policy:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerIncentivePolicyCmd cmd) {
        incentivePolicyService.update(cmd);
        return R.ok("政策已保存");
    }

    /** 契约 §4.2：POST /{id} 修改政策（通用 PUT 语义），路径 id 覆盖 body id */
    @SaCheckPermission("partner:incentive-policy:edit")
    @PostMapping("/{id}")
    public R<Void> updateByPost(@PathVariable String id, @RequestBody PartnerIncentivePolicyCmd cmd) {
        if (cmd != null) {
            cmd.setId(PartnerIds.parse(id));
        }
        incentivePolicyService.update(cmd);
        return R.ok("政策已保存");
    }

    @SaCheckPermission("partner:incentive-policy:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        incentivePolicyService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
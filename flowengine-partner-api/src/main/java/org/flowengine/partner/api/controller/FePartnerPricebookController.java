package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPriceBindPolicyCmd;
import org.flowengine.partner.application.cmd.PartnerPriceChangeCmd;
import org.flowengine.partner.application.cmd.PartnerPriceChangeReviewCmd;
import org.flowengine.partner.application.cmd.PartnerPriceItemCmd;
import org.flowengine.partner.application.dto.PartnerPriceConsistencyDTO;
import org.flowengine.partner.application.service.FePartnerPricebookService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPriceChange;
import org.flowengine.partner.domain.entity.FePartnerPriceItem;
import org.flowengine.partner.domain.query.FePartnerPriceItemQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 价盘专项族接口（契约 03 卷 §3.4，路径前缀 /partner/pricebook，company 档）。
 * 20261116-chenweihua：不建契约外通用 CRUD——无 GET {id} / PUT / DELETE 端点，
 * 价格修改一律走 change / change/review 审批动作。list 直接返回 TableDataInfo（顶层 rows）；
 * 动作端点返回 R.ok(成功文案)（msg 字段）。
 * 权限复用迁移 29：changes→query，create/change→add，review/bind-policy/activate→edit，consistency→list。
 */
@Slf4j
@RestController("partnerPricebookController")
@RequestMapping("/partner/pricebook")
@RequiredArgsConstructor
public class FePartnerPricebookController {

    private final FePartnerPricebookService pricebookService;

    @SaCheckPermission("partner:pricebook:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPriceItem> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  FePartnerPriceItemQuery query) {
        PageResult<FePartnerPriceItem> result = pricebookService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    /** 指定价盘的变更申请列表（applied_at DESC） */
    @SaCheckPermission("partner:pricebook:query")
    @GetMapping("/{id}/changes")
    public R<List<FePartnerPriceChange>> changes(@PathVariable String id) {
        return R.ok(pricebookService.changes(PartnerIds.parse(id)));
    }

    /** 新建价盘（status=draft），data 回 id 供前端回填 */
    @SaCheckPermission("partner:pricebook:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerPriceItemCmd cmd) {
        return R.ok("操作成功", String.valueOf(pricebookService.create(cmd)));
    }

    /** 价格变更申请：{ priceId, field, newValue, reason, promoStart?, promoEnd? } */
    @SaCheckPermission("partner:pricebook:add")
    @PostMapping("/change")
    public R<Void> applyChange(@RequestBody PartnerPriceChangeCmd cmd) {
        return R.ok(pricebookService.applyChange(cmd));
    }

    /** 价格变更审核：{ changeId, approved, approver, opinion }，通过回写价盘 */
    @SaCheckPermission("partner:pricebook:edit")
    @PostMapping("/change/review")
    public R<Void> reviewChange(@RequestBody PartnerPriceChangeReviewCmd cmd) {
        return R.ok(pricebookService.reviewChange(cmd));
    }

    /** 绑定返利政策：路径 {id} + body { policyId }，仅生效中的政策 */
    @SaCheckPermission("partner:pricebook:edit")
    @PostMapping("/{id}/bind-policy")
    public R<Void> bindPolicy(@PathVariable String id, @RequestBody PartnerPriceBindPolicyCmd cmd) {
        return R.ok(pricebookService.bindPolicy(PartnerIds.parse(id), cmd));
    }

    /** 启用价盘：路径 {id}，仅草稿 + 已绑政策 + 有效期未过 */
    @SaCheckPermission("partner:pricebook:edit")
    @PostMapping("/{id}/activate")
    public R<Void> activate(@PathVariable String id) {
        return R.ok(pricebookService.activate(PartnerIds.parse(id)));
    }

    /** 价盘一致性结论（后端算，只输出有异常的 SKU，9 判定） */
    @SaCheckPermission("partner:pricebook:list")
    @GetMapping("/consistency")
    public R<List<PartnerPriceConsistencyDTO>> consistency() {
        return R.ok(pricebookService.consistency());
    }
}
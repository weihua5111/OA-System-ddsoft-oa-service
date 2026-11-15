package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerReconciliationCmd;
import org.flowengine.partner.application.service.FePartnerReconciliationService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerReconciliation;
import org.flowengine.partner.domain.query.FePartnerReconciliationQuery;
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
 * 对账单通用资源接口（契约 02 卷 §2.1 + 附录 A.24：/partner/reconciliation）。
 *
 * <p>srm/portal.vue 通用实体工作区消费。接口形状统一 GET list / GET {id} / POST / PUT / DELETE；
 * list 直接返回 TableDataInfo（顶层 rows）。工作流流转（recWf）由前端 PUT 改 status。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerReconciliationController")
@RequestMapping("/partner/reconciliation")
@RequiredArgsConstructor
public class FePartnerReconciliationController {

    private final FePartnerReconciliationService reconciliationService;

    @SaCheckPermission("partner:reconciliation:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerReconciliation> list(@RequestParam(defaultValue = "1") int pageNum,
                                                       @RequestParam(defaultValue = "10") int pageSize,
                                                       FePartnerReconciliationQuery query) {
        PageResult<FePartnerReconciliation> result = reconciliationService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:reconciliation:query")
    @GetMapping("/{id}")
    public R<FePartnerReconciliation> detail(@PathVariable String id) {
        return R.ok(reconciliationService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:reconciliation:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerReconciliationCmd cmd) {
        return R.ok("操作成功", String.valueOf(reconciliationService.create(cmd)));
    }

    @SaCheckPermission("partner:reconciliation:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerReconciliationCmd cmd) {
        reconciliationService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:reconciliation:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        reconciliationService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
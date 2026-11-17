package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerCommissionCmd;
import org.flowengine.partner.application.service.FePartnerCommissionService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerCommission;
import org.flowengine.partner.domain.query.FePartnerCommissionQuery;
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
 * 佣金快照通用资源接口（契约 05 卷 §5.1 桥接 commission / 附录 A.45：/partner/commission）。
 *
 * <p>20261116-chenweihua：owner 档——列表经 PartnerDataScopeResolver 收敛（mine/dept/all），
 * 单条操作经 PartnerDocScopeGuard 守卫。list 直接返回 TableDataInfo（顶层 rows）。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerCommissionController")
@RequestMapping("/partner/commission")
@RequiredArgsConstructor
public class FePartnerCommissionController {

    private final FePartnerCommissionService commissionService;

    @SaCheckPermission("partner:commission:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerCommission> list(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                   FePartnerCommissionQuery query) {
        PageResult<FePartnerCommission> result = commissionService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:commission:query")
    @GetMapping("/{id}")
    public R<FePartnerCommission> detail(@PathVariable String id) {
        return R.ok(commissionService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:commission:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerCommissionCmd cmd) {
        return R.ok("操作成功", String.valueOf(commissionService.create(cmd)));
    }

    @SaCheckPermission("partner:commission:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerCommissionCmd cmd) {
        commissionService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:commission:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        commissionService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
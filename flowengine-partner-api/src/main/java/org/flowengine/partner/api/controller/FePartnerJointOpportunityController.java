package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerJointOpportunityCmd;
import org.flowengine.partner.application.service.FePartnerJointOpportunityService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerJointOpportunity;
import org.flowengine.partner.domain.query.FePartnerJointOpportunityQuery;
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
 * 联合商机快照通用资源接口（契约 05 卷 §5.1 桥接 jointOpp / 附录 A.48：/partner/jointOpp）。
 *
 * <p>20261116-chenweihua：owner 档——列表经 PartnerDataScopeResolver 收敛（mine/dept/all），
 * 单条操作经 PartnerDocScopeGuard 守卫。list 直接返回 TableDataInfo（顶层 rows）。
 * 与专项商机 /partner/opportunity 是两套形状，不复用。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerJointOpportunityController")
@RequestMapping("/partner/jointOpp")
@RequiredArgsConstructor
public class FePartnerJointOpportunityController {

    private final FePartnerJointOpportunityService jointOpportunityService;

    @SaCheckPermission("partner:joint-opp:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerJointOpportunity> list(@RequestParam(defaultValue = "1") int pageNum,
                                                         @RequestParam(defaultValue = "10") int pageSize,
                                                         FePartnerJointOpportunityQuery query) {
        PageResult<FePartnerJointOpportunity> result = jointOpportunityService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:joint-opp:query")
    @GetMapping("/{id}")
    public R<FePartnerJointOpportunity> detail(@PathVariable String id) {
        return R.ok(jointOpportunityService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:joint-opp:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerJointOpportunityCmd cmd) {
        return R.ok("操作成功", String.valueOf(jointOpportunityService.create(cmd)));
    }

    @SaCheckPermission("partner:joint-opp:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerJointOpportunityCmd cmd) {
        jointOpportunityService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:joint-opp:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        jointOpportunityService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
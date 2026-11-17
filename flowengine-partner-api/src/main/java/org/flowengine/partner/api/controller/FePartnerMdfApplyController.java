package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerMdfApplyCmd;
import org.flowengine.partner.application.service.FePartnerMdfApplyService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerMdfApply;
import org.flowengine.partner.domain.query.FePartnerMdfApplyQuery;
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
 * MDF 市场基金申请通用资源接口（契约 04 卷通用资源 mdf / 附录 A.39：/partner/mdf）。
 *
 * <p>20261116-chenweihua：owner 档——列表经 PartnerDataScopeResolver 收敛，
 * 单条操作经 PartnerDocScopeGuard 守卫。list 直接返回 TableDataInfo（顶层 rows）。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerMdfApplyController")
@RequestMapping("/partner/mdf")
@RequiredArgsConstructor
public class FePartnerMdfApplyController {

    private final FePartnerMdfApplyService mdfApplyService;

    @SaCheckPermission("partner:mdf:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerMdfApply> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 FePartnerMdfApplyQuery query) {
        PageResult<FePartnerMdfApply> result = mdfApplyService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:mdf:query")
    @GetMapping("/{id}")
    public R<FePartnerMdfApply> detail(@PathVariable String id) {
        return R.ok(mdfApplyService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:mdf:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerMdfApplyCmd cmd) {
        return R.ok("操作成功", String.valueOf(mdfApplyService.create(cmd)));
    }

    @SaCheckPermission("partner:mdf:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerMdfApplyCmd cmd) {
        mdfApplyService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:mdf:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        mdfApplyService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
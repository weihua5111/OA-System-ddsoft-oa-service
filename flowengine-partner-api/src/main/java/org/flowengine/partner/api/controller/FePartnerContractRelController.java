package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerContractRelCmd;
import org.flowengine.partner.application.service.FePartnerContractRelService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerContractRel;
import org.flowengine.partner.domain.query.FePartnerContractRelQuery;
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
 * 伙伴合同/客户关联接口（契约 01 卷资源 contractRel，owner 档子资源）。
 * 20261115-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 * 合同关联与客户关联共用本资源，contractType 区分，不另建客户关联接口。
 */
@Slf4j
@RestController("partnerContractRelController")
@RequestMapping("/partner/contractRel")
@RequiredArgsConstructor
public class FePartnerContractRelController {

    private final FePartnerContractRelService contractRelService;

    @SaCheckPermission("partner:contractRel:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerContractRel> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerContractRelQuery query) {
        PageResult<FePartnerContractRel> result = contractRelService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:contractRel:query")
    @GetMapping("/{id}")
    public R<FePartnerContractRel> detail(@PathVariable String id) {
        return R.ok(contractRelService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:contractRel:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerContractRelCmd cmd) {
        return R.ok("操作成功", String.valueOf(contractRelService.create(cmd)));
    }

    @SaCheckPermission("partner:contractRel:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerContractRelCmd cmd) {
        contractRelService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:contractRel:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        contractRelService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}

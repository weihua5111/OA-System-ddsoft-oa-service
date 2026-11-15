package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerRfqCmd;
import org.flowengine.partner.application.dto.PartnerRfqBriefDTO;
import org.flowengine.partner.application.service.FePartnerSourcingService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerRfq;
import org.flowengine.partner.domain.query.FePartnerRfqQuery;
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
 * 询价单通用桥接接口（契约附录 A.19：/partner/rfq 简化形）。
 *
 * <p>20261115-chenweihua：与专项 /partner/sourcing/rfq 共用 fe_partner_rfq 表与应用服务，
 * 列表返回简化投影（quotes 计数 + awardedTo 名称），详情返回完整形。
 * 通用资源页与寻源专项页各取所需，避免重复建表。
 */
@Slf4j
@RestController("partnerRfqController")
@RequestMapping("/partner/rfq")
@RequiredArgsConstructor
public class FePartnerRfqController {

    private final FePartnerSourcingService sourcingService;

    @SaCheckPermission("partner:rfq:list")
    @GetMapping("/list")
    public TableDataInfo<PartnerRfqBriefDTO> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize,
                                                  FePartnerRfqQuery query) {
        PageResult<PartnerRfqBriefDTO> result = sourcingService.pageRfqBrief(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:rfq:query")
    @GetMapping("/{id}")
    public R<FePartnerRfq> detail(@PathVariable String id) {
        return R.ok(sourcingService.detailRfq(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:rfq:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerRfqCmd cmd) {
        return R.ok("操作成功", String.valueOf(sourcingService.createRfq(cmd)));
    }

    @SaCheckPermission("partner:rfq:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerRfqCmd cmd) {
        sourcingService.updateRfq(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:rfq:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        sourcingService.removeRfq(PartnerIds.parseList(ids));
        return R.ok();
    }
}
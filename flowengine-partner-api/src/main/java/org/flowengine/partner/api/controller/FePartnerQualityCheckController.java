package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerQcCmd;
import org.flowengine.partner.application.dto.PartnerQualityCheckBriefDTO;
import org.flowengine.partner.application.service.FePartnerFulfillmentService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerQualityCheck;
import org.flowengine.partner.domain.query.FePartnerQualityCheckQuery;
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
 * 质检通用桥接接口（契约 02 卷 §2.1 + 附录 A.23：/partner/qualityCheck 简化形）。
 *
 * <p>与专项 /partner/fulfillment/quality-check 共用 fe_partner_quality_check 表与应用服务，
 * 列表返回简化投影（qcNo 按 id 合成 + asnNo/material 关联解析 + 合格率 + 结论映射），详情返回完整形。
 * 登记成功文案（拒收/让步留痕/已登记）由服务给出，用 R.okMsg 原样回前端。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerQualityCheckController")
@RequestMapping("/partner/qualityCheck")
@RequiredArgsConstructor
public class FePartnerQualityCheckController {

    private final FePartnerFulfillmentService fulfillmentService;

    @SaCheckPermission("partner:qualityCheck:list")
    @GetMapping("/list")
    public TableDataInfo<PartnerQualityCheckBriefDTO> list(@RequestParam(defaultValue = "1") int pageNum,
                                                           @RequestParam(defaultValue = "10") int pageSize,
                                                           FePartnerQualityCheckQuery query) {
        PageResult<PartnerQualityCheckBriefDTO> result = fulfillmentService.pageQcBrief(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:qualityCheck:query")
    @GetMapping("/{id}")
    public R<FePartnerQualityCheck> detail(@PathVariable String id) {
        return R.ok(fulfillmentService.detailQc(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:qualityCheck:add")
    @PostMapping
    public R<Void> create(@RequestBody PartnerQcCmd cmd) {
        return R.okMsg(fulfillmentService.finishQc(cmd));
    }

    @SaCheckPermission("partner:qualityCheck:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerQcCmd cmd) {
        fulfillmentService.updateQc(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:qualityCheck:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        fulfillmentService.removeQc(PartnerIds.parseList(ids));
        return R.ok();
    }
}
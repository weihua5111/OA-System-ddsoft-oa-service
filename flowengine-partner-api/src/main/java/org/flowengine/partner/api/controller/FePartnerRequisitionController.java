package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerRequisitionCmd;
import org.flowengine.partner.application.service.FePartnerRequisitionService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerRequisition;
import org.flowengine.partner.domain.query.FePartnerRequisitionQuery;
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
 * 请购单通用资源接口（契约 02 卷 §2.1 + 附录 A.27：/partner/requisition）。
 *
 * <p>srm.vue 通用实体工作区消费。接口形状统一 GET list / GET {id} / POST / PUT / DELETE；
 * list 直接返回 TableDataInfo（顶层 rows）。工作流流转（reqWf）由前端 PUT 改 status。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerRequisitionController")
@RequestMapping("/partner/requisition")
@RequiredArgsConstructor
public class FePartnerRequisitionController {

    private final FePartnerRequisitionService requisitionService;

    @SaCheckPermission("partner:requisition:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerRequisition> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerRequisitionQuery query) {
        PageResult<FePartnerRequisition> result = requisitionService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:requisition:query")
    @GetMapping("/{id}")
    public R<FePartnerRequisition> detail(@PathVariable String id) {
        return R.ok(requisitionService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:requisition:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerRequisitionCmd cmd) {
        return R.ok("操作成功", String.valueOf(requisitionService.create(cmd)));
    }

    @SaCheckPermission("partner:requisition:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerRequisitionCmd cmd) {
        requisitionService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:requisition:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        requisitionService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
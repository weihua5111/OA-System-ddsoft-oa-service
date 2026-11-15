package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerReturnOrderCmd;
import org.flowengine.partner.application.service.FePartnerReturnOrderService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerReturnOrder;
import org.flowengine.partner.domain.query.FePartnerReturnOrderQuery;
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
 * 采购退货单通用资源接口（契约 02 卷 §2.1 + 附录 A.28：/partner/returnOrder）。
 *
 * <p>srm.vue 通用实体工作区消费。接口形状统一 GET list / GET {id} / POST / PUT / DELETE；
 * list 直接返回 TableDataInfo（顶层 rows）。工作流流转（retWf）由前端 PUT 改 status。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerReturnOrderController")
@RequestMapping("/partner/returnOrder")
@RequiredArgsConstructor
public class FePartnerReturnOrderController {

    private final FePartnerReturnOrderService returnOrderService;

    @SaCheckPermission("partner:returnOrder:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerReturnOrder> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerReturnOrderQuery query) {
        PageResult<FePartnerReturnOrder> result = returnOrderService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:returnOrder:query")
    @GetMapping("/{id}")
    public R<FePartnerReturnOrder> detail(@PathVariable String id) {
        return R.ok(returnOrderService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:returnOrder:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerReturnOrderCmd cmd) {
        return R.ok("操作成功", String.valueOf(returnOrderService.create(cmd)));
    }

    @SaCheckPermission("partner:returnOrder:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerReturnOrderCmd cmd) {
        returnOrderService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:returnOrder:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        returnOrderService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
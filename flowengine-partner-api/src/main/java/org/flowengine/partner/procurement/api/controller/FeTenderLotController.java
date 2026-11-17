package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.procurement.application.cmd.TenderLotAwardCmd;
import org.flowengine.partner.procurement.application.cmd.TenderLotOpenCmd;
import org.flowengine.partner.procurement.application.service.FeTenderLotService;
import org.flowengine.partner.procurement.application.view.LotSummary;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.entity.FeTenderLot;
import org.flowengine.partner.procurement.domain.entity.FeTenderOpening;
import org.flowengine.partner.procurement.domain.query.FeTenderLotQuery;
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
 * 标段接口（契约 06 卷 §6.5.1 读/摘要 + §6.5.2 开标/定标 + §6.5.3 主档 CRUD）。
 *
 * <p>20261117-chenweihua：开标/定标成功文案经 R.okMsg(msg, 实体) 原样回传（前端 toast）。
 * 权限段 partner:procurement:lot:list/edit（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderLotController")
@RequestMapping("/partner/procurement/lot")
@RequiredArgsConstructor
public class FeTenderLotController {

    private final FeTenderLotService lotService;

    @SaCheckPermission("partner:procurement:lot:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderLot> list(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "10") int pageSize,
                                           FeTenderLotQuery query) {
        PageResult<FeTenderLot> result = lotService.pageLot(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:procurement:lot:list")
    @GetMapping("/{lotId}/summary")
    public R<LotSummary> summary(@PathVariable String lotId) {
        return R.ok(lotService.summary(PartnerIds.parse(lotId)));
    }

    @SaCheckPermission("partner:procurement:lot:edit")
    @PostMapping
    public R<String> create(@RequestBody(required = false) FeTenderLot entity) {
        return R.ok("操作成功", String.valueOf(lotService.createLot(entity)));
    }

    @SaCheckPermission("partner:procurement:lot:edit")
    @PutMapping
    public R<Void> update(@RequestBody(required = false) FeTenderLot entity) {
        lotService.updateLot(entity);
        return R.ok();
    }

    @SaCheckPermission("partner:procurement:lot:edit")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        lotService.deleteLot(PartnerIds.parseList(ids));
        return R.ok();
    }

    @SaCheckPermission("partner:procurement:lot:edit")
    @PostMapping("/open")
    public R<FeTenderOpening> open(@RequestBody(required = false) TenderLotOpenCmd cmd) {
        return R.okMsg("开标完成，已生成唱标记录", lotService.open(cmd));
    }

    @SaCheckPermission("partner:procurement:lot:edit")
    @PostMapping("/award")
    public R<FeTenderAward> award(@RequestBody(required = false) TenderLotAwardCmd cmd) {
        return R.okMsg("已定标，公示期 3 日", lotService.award(cmd));
    }
}
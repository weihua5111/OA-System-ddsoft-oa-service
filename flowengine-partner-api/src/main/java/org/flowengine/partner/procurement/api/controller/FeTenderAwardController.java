package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderAwardArchiveCmd;
import org.flowengine.partner.procurement.application.cmd.TenderAwardHandoverCmd;
import org.flowengine.partner.procurement.application.cmd.TenderAwardObjectCmd;
import org.flowengine.partner.procurement.application.service.FeTenderAwardService;
import org.flowengine.partner.procurement.domain.entity.FeTenderAward;
import org.flowengine.partner.procurement.domain.query.FeTenderAwardQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 定标与公示接口（契约 06 卷 §6.5.1 读 + §6.5.2 异议受理/公示归档/移交合同/移交订单）。
 *
 * <p>20261117-chenweihua：四动作成功文案经 R.okMsg 原样回传；移交只回传草稿 id，不写合同/订单既有模块。
 * 权限段 partner:procurement:award:list/edit（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderAwardController")
@RequestMapping("/partner/procurement/award")
@RequiredArgsConstructor
public class FeTenderAwardController {

    private final FeTenderAwardService awardService;

    @SaCheckPermission("partner:procurement:award:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderAward> list(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             FeTenderAwardQuery query) {
        PageResult<FeTenderAward> result = awardService.pageAward(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:procurement:award:edit")
    @PostMapping("/object")
    public R<FeTenderAward> object(@RequestBody(required = false) TenderAwardObjectCmd cmd) {
        return R.okMsg("异议已受理", awardService.object(cmd));
    }

    @SaCheckPermission("partner:procurement:award:edit")
    @PostMapping("/archive")
    public R<FeTenderAward> archive(@RequestBody(required = false) TenderAwardArchiveCmd cmd) {
        return R.okMsg("公示已归档", awardService.archive(cmd));
    }

    @SaCheckPermission("partner:procurement:award:edit")
    @PostMapping("/handover-contract")
    public R<FeTenderAward> handoverContract(@RequestBody(required = false) TenderAwardHandoverCmd cmd) {
        return R.okMsg("已生成合同草稿，可跳转合同管理继续", awardService.handoverContract(cmd));
    }

    @SaCheckPermission("partner:procurement:award:edit")
    @PostMapping("/handover-order")
    public R<FeTenderAward> handoverOrder(@RequestBody(required = false) TenderAwardHandoverCmd cmd) {
        return R.okMsg("已生成订单草稿，可跳转采购订单履约继续", awardService.handoverOrder(cmd));
    }
}
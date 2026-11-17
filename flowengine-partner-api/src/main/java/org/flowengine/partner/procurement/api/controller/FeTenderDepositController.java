package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderDepositRefundCmd;
import org.flowengine.partner.procurement.application.cmd.TenderDepositRegisterCmd;
import org.flowengine.partner.procurement.application.service.FeTenderDepositService;
import org.flowengine.partner.procurement.domain.entity.FeTenderDeposit;
import org.flowengine.partner.procurement.domain.query.FeTenderDepositQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 投标保证金接口（契约 06 卷 §6.5.1 读 + §6.5.2 缴纳/退还）。
 *
 * <p>20261117-chenweihua：缴纳/退还成功文案经 R.okMsg 原样回传。
 * 权限段 partner:procurement:deposit:list/edit（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderDepositController")
@RequestMapping("/partner/procurement/deposit")
@RequiredArgsConstructor
public class FeTenderDepositController {

    private final FeTenderDepositService depositService;

    @SaCheckPermission("partner:procurement:deposit:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderDeposit> list(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               FeTenderDepositQuery query) {
        PageResult<FeTenderDeposit> result = depositService.pageDeposit(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:procurement:deposit:edit")
    @PostMapping("/register")
    public R<FeTenderDeposit> register(@RequestBody(required = false) TenderDepositRegisterCmd cmd) {
        return R.okMsg("保证金缴纳成功", depositService.register(cmd));
    }

    @SaCheckPermission("partner:procurement:deposit:edit")
    @PostMapping("/refund")
    public R<FeTenderDeposit> refund(@RequestBody(required = false) TenderDepositRefundCmd cmd) {
        return R.okMsg("保证金已退还", depositService.refund(cmd));
    }
}
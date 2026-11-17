package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.cmd.TenderBidSubmitCmd;
import org.flowengine.partner.procurement.application.cmd.TenderBidWithdrawCmd;
import org.flowengine.partner.procurement.application.service.FeTenderBidService;
import org.flowengine.partner.procurement.domain.entity.FeTenderBid;
import org.flowengine.partner.procurement.domain.query.FeTenderBidQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 投标接口（契约 06 卷 §6.5.1 读 + §6.5.2 递交/撤回）。
 *
 * <p>20261117-chenweihua：递交/撤回成功文案经 R.okMsg 原样回传；逾期拒收由服务层先落痕再报 code500。
 * 权限段 partner:procurement:bid:list/edit（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderBidController")
@RequestMapping("/partner/procurement/bid")
@RequiredArgsConstructor
public class FeTenderBidController {

    private final FeTenderBidService bidService;

    @SaCheckPermission("partner:procurement:bid:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderBid> list(@RequestParam(defaultValue = "1") int pageNum,
                                           @RequestParam(defaultValue = "10") int pageSize,
                                           FeTenderBidQuery query) {
        PageResult<FeTenderBid> result = bidService.pageBid(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:procurement:bid:edit")
    @PostMapping("/submit")
    public R<FeTenderBid> submit(@RequestBody(required = false) TenderBidSubmitCmd cmd) {
        return R.okMsg("投标文件已递交", bidService.submit(cmd));
    }

    @SaCheckPermission("partner:procurement:bid:edit")
    @PostMapping("/withdraw")
    public R<FeTenderBid> withdraw(@RequestBody(required = false) TenderBidWithdrawCmd cmd) {
        return R.okMsg("投标已撤回", bidService.withdraw(cmd));
    }
}
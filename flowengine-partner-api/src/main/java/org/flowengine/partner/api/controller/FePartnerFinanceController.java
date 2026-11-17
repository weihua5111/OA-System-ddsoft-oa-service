package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.service.FePartnerFinanceService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerFinance;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 伙伴财务健康接口（契约 05 卷 §5.10 专项族 finance：/partner/finance，仅 list）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows，
 * 派生健康度字段 debtRatio/profitMargin/level/score/issues/advice 由服务层填充，风险等级排序）。
 * 权限：list → partner:finance:list（菜单迁移随收尾批补）。投影只读，无增删改端点。</p>
 */
@Slf4j
@RestController("partnerFinanceController")
@RequestMapping("/partner/finance")
@RequiredArgsConstructor
public class FePartnerFinanceController {

    private final FePartnerFinanceService financeService;

    @SaCheckPermission("partner:finance:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerFinance> list(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize) {
        PageResult<FePartnerFinance> result = financeService.pageFinance(pageNum, pageSize);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }
}
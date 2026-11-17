package org.flowengine.partner.procurement.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.procurement.application.service.FeTenderAuditService;
import org.flowengine.partner.procurement.domain.entity.FeTenderAudit;
import org.flowengine.partner.procurement.domain.query.FeTenderAuditQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 流程审计接口（契约 06 卷 §6.10 只读；审计只增不改不删，写入在各动作服务）。
 *
 * <p>20261117-chenweihua：list 直接返回 TableDataInfo（顶层 rows）。
 * 权限段 partner:procurement:audit:list（菜单迁移 60 补）。</p>
 */
@Slf4j
@RestController("tenderAuditController")
@RequestMapping("/partner/procurement/audit")
@RequiredArgsConstructor
public class FeTenderAuditController {

    private final FeTenderAuditService auditService;

    @SaCheckPermission("partner:procurement:audit:list")
    @GetMapping("/list")
    public TableDataInfo<FeTenderAudit> list(@RequestParam(defaultValue = "1") int pageNum,
                                             @RequestParam(defaultValue = "10") int pageSize,
                                             FeTenderAuditQuery query) {
        PageResult<FeTenderAudit> result = auditService.pageAudit(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }
}
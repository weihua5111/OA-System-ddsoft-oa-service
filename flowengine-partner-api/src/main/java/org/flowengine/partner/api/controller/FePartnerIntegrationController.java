package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.service.FePartnerIntegrationService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerIntegration;
import org.flowengine.partner.domain.query.FePartnerIntegrationQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 外部集成接口（契约 05 卷 §5.9 专项族 integration：/partner/integration，list + {id}/sync）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows，status 输出派生）。
 * 权限：list → partner:integration:list；sync → partner:integration:edit（菜单迁移随收尾批补）。
 * sync 回含同步条数的成功文案 R.okMsg。id 路径按 String 接收经 PartnerIds 转 Long。
 * 契约仅 list+sync（retryLog/toggleIntegration 为 demo-only，不实现）。</p>
 */
@Slf4j
@RestController("partnerIntegrationController")
@RequestMapping("/partner/integration")
@RequiredArgsConstructor
public class FePartnerIntegrationController {

    private final FePartnerIntegrationService integrationService;

    @SaCheckPermission("partner:integration:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerIntegration> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerIntegrationQuery query) {
        PageResult<FePartnerIntegration> result = integrationService.pageIntegration(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:integration:edit")
    @PostMapping("/{id}/sync")
    public R<Void> sync(@PathVariable String id) {
        return R.okMsg(integrationService.sync(PartnerIds.parse(id)));
    }
}

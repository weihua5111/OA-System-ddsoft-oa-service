package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPerformanceCmd;
import org.flowengine.partner.application.service.FePartnerPerformanceService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPerformance;
import org.flowengine.partner.domain.query.FePartnerPerformanceQuery;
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
 * 绩效快照通用资源接口（契约 05 卷 §5.1 桥接 performance / 附录 A.31：/partner/performance）。
 *
 * <p>20261116-chenweihua：owner 档——列表经 PartnerDataScopeResolver 收敛（mine/dept/all），
 * 单条操作经 PartnerDocScopeGuard 守卫。list 直接返回 TableDataInfo（顶层 rows）。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerPerformanceController")
@RequestMapping("/partner/performance")
@RequiredArgsConstructor
public class FePartnerPerformanceController {

    private final FePartnerPerformanceService performanceService;

    @SaCheckPermission("partner:performance:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPerformance> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerPerformanceQuery query) {
        PageResult<FePartnerPerformance> result = performanceService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:performance:query")
    @GetMapping("/{id}")
    public R<FePartnerPerformance> detail(@PathVariable String id) {
        return R.ok(performanceService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:performance:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerPerformanceCmd cmd) {
        return R.ok("操作成功", String.valueOf(performanceService.create(cmd)));
    }

    @SaCheckPermission("partner:performance:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerPerformanceCmd cmd) {
        performanceService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:performance:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        performanceService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
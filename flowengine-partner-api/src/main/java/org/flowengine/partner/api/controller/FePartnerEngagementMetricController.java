package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerEngagementMetricCmd;
import org.flowengine.partner.application.service.FePartnerEngagementMetricService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.query.FePartnerEngagementMetricQuery;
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
 * 伙伴参与度指标接口（契约 01 卷资源 engagementMetric，owner 档子资源）。
 * 20261116-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 *
 * <p>无专用动作端点，走通用桥接（契约 §1.3）；create 缺省计算 activeScore/level 在服务层。
 * 权限点 partner:engagement-metric:* 见迁移 27（menu 12081~12085）。
 * 本资源是 GET /partner/info/health 健康度行的键。
 */
@Slf4j
@RestController("partnerEngagementMetricController")
@RequestMapping("/partner/engagementMetric")
@RequiredArgsConstructor
public class FePartnerEngagementMetricController {

    private final FePartnerEngagementMetricService engagementMetricService;

    @SaCheckPermission("partner:engagement-metric:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerEngagementMetric> list(@RequestParam(defaultValue = "1") int pageNum,
                                                         @RequestParam(defaultValue = "10") int pageSize,
                                                         FePartnerEngagementMetricQuery query) {
        PageResult<FePartnerEngagementMetric> result = engagementMetricService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:engagement-metric:query")
    @GetMapping("/{id}")
    public R<FePartnerEngagementMetric> detail(@PathVariable String id) {
        return R.ok(engagementMetricService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:engagement-metric:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerEngagementMetricCmd cmd) {
        return R.ok("操作成功", String.valueOf(engagementMetricService.create(cmd)));
    }

    @SaCheckPermission("partner:engagement-metric:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerEngagementMetricCmd cmd) {
        engagementMetricService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:engagement-metric:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        engagementMetricService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
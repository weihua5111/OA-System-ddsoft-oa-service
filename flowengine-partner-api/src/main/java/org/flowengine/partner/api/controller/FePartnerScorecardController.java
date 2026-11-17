package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerScorecardCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardPublishCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardReviewCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardScoringCmd;
import org.flowengine.partner.application.service.FePartnerScorecardService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerScorecard;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 绩效记分卡接口（契约 05 卷 §5.3：/partner/performance/scorecard，穷尽 5 端点）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 权限复用桥接 performance 资源段：list → partner:performance:list；create → partner:performance:add；
 * scoring/review/publish → partner:performance:edit。
 * create 回新 id（R.ok("操作成功", id)）；动作端点回成功文案（R.okMsg，复核打回也是成功响应）。
 * id 路径按 String 接收经 PartnerIds 转 Long；带 body 的动作端点把路径 id 回填进 cmd。</p>
 */
@Slf4j
@RestController("partnerScorecardController")
@RequestMapping("/partner/performance/scorecard")
@RequiredArgsConstructor
public class FePartnerScorecardController {

    private final FePartnerScorecardService scorecardService;

    @SaCheckPermission("partner:performance:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerScorecard> list(@RequestParam(defaultValue = "1") int pageNum,
                                                  @RequestParam(defaultValue = "10") int pageSize) {
        PageResult<FePartnerScorecard> result = scorecardService.page(pageNum, pageSize);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:performance:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerScorecardCmd cmd) {
        return R.ok("操作成功", String.valueOf(scorecardService.create(cmd)));
    }

    @SaCheckPermission("partner:performance:edit")
    @PostMapping("/{id}/scoring")
    public R<Void> scoring(@PathVariable String id, @RequestBody PartnerScorecardScoringCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        return R.okMsg(scorecardService.scoring(cmd));
    }

    @SaCheckPermission("partner:performance:edit")
    @PostMapping("/{id}/review")
    public R<Void> review(@PathVariable String id, @RequestBody PartnerScorecardReviewCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        return R.okMsg(scorecardService.review(cmd));
    }

    @SaCheckPermission("partner:performance:edit")
    @PostMapping("/{id}/publish")
    public R<Void> publish(@PathVariable String id, @RequestBody PartnerScorecardPublishCmd cmd) {
        cmd.setId(PartnerIds.parse(id));
        return R.okMsg(scorecardService.publish(cmd));
    }
}

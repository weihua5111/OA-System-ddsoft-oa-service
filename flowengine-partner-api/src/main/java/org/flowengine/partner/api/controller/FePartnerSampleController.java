package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerSampleCancelCmd;
import org.flowengine.partner.application.cmd.PartnerSampleConcludeCmd;
import org.flowengine.partner.application.cmd.PartnerSampleStartCmd;
import org.flowengine.partner.application.cmd.PartnerSampleSubmitCmd;
import org.flowengine.partner.application.dto.PartnerSampleMetricsDTO;
import org.flowengine.partner.application.dto.PartnerSampleRankDTO;
import org.flowengine.partner.application.dto.PartnerSampleStatsDTO;
import org.flowengine.partner.application.service.FePartnerSampleCheckService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerSampleCheck;
import org.flowengine.partner.domain.query.FePartnerSampleCheckQuery;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 样品验证专项接口（契约 02 卷 §2.5：/partner/sample）。
 *
 * <p>Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 送检返回 R&lt;String&gt;（雪花 id 字符串）；启动验收/出结论/取消的成功文案由服务给出，
 * 用 R.okMsg 原样回前端。派生端点 metrics/stats/rank 为契约回填扩展（demo 派生口径）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerSampleController")
@RequestMapping("/partner/sample")
@RequiredArgsConstructor
public class FePartnerSampleController {

    private final FePartnerSampleCheckService sampleCheckService;

    @SaCheckPermission("partner:sample:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerSampleCheck> list(@RequestParam(defaultValue = "1") int pageNum,
                                                    @RequestParam(defaultValue = "10") int pageSize,
                                                    FePartnerSampleCheckQuery query) {
        PageResult<FePartnerSampleCheck> result = sampleCheckService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:sample:query")
    @GetMapping("/{id}")
    public R<FePartnerSampleCheck> detail(@PathVariable String id) {
        return R.ok(sampleCheckService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:sample:add")
    @PostMapping
    public R<String> submit(@RequestBody PartnerSampleSubmitCmd cmd) {
        return R.ok("操作成功", String.valueOf(sampleCheckService.submit(cmd)));
    }

    @SaCheckPermission("partner:sample:edit")
    @PostMapping("/start")
    public R<Void> start(@RequestBody PartnerSampleStartCmd cmd) {
        return R.okMsg(sampleCheckService.start(cmd));
    }

    @SaCheckPermission("partner:sample:edit")
    @PostMapping("/conclude")
    public R<Void> conclude(@RequestBody PartnerSampleConcludeCmd cmd) {
        return R.okMsg(sampleCheckService.conclude(cmd));
    }

    @SaCheckPermission("partner:sample:edit")
    @PostMapping("/cancel")
    public R<Void> cancel(@RequestBody PartnerSampleCancelCmd cmd) {
        return R.okMsg(sampleCheckService.cancel(cmd));
    }

    // ==================== 派生视图（契约回填扩展） ====================

    @SaCheckPermission("partner:sample:list")
    @GetMapping("/metrics")
    public R<PartnerSampleMetricsDTO> metrics(@RequestParam(required = false) String scope) {
        return R.ok(sampleCheckService.metrics(scope));
    }

    @SaCheckPermission("partner:sample:list")
    @GetMapping("/stats/{partnerId}")
    public R<PartnerSampleStatsDTO> stats(@PathVariable String partnerId) {
        return R.ok(sampleCheckService.stats(PartnerIds.parse(partnerId)));
    }

    @SaCheckPermission("partner:sample:list")
    @GetMapping("/rank")
    public R<List<PartnerSampleRankDTO>> rank(@RequestParam(required = false) String scope) {
        return R.ok(sampleCheckService.rank(scope));
    }
}
package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerQuotaAdjustCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaFreezeCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaOccupyCmd;
import org.flowengine.partner.application.cmd.PartnerQuotaReleaseCmd;
import org.flowengine.partner.application.dto.PartnerQuotaIssueVO;
import org.flowengine.partner.application.dto.PartnerQuotaMetricsVO;
import org.flowengine.partner.application.service.FePartnerQuotaService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerQuota;
import org.flowengine.partner.domain.entity.FePartnerQuotaUsage;
import org.flowengine.partner.domain.query.FePartnerQuotaQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 提货配额 X2 接口（契约 04 卷 §4.6，附录 A.100.22：/partner/quota）。
 *
 * <p>20261116-chenweihua：company 档——配额跨分公司统一治理，无归属列、豁免 owner 收敛。
 * 占用双闸（配额上限 + 伙伴授信联动，授信为 0 不拦）；按 quotaId+orderNo 幂等；
 * 动作出参从契约 §4.6.1 表格：create → R&lt;String&gt; data=quotaNo，occupy/release/adjust/freeze → R&lt;Void&gt; 只 msg。
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerQuotaController")
@RequestMapping("/partner/quota")
@RequiredArgsConstructor
public class FePartnerQuotaController {

    private final FePartnerQuotaService quotaService;

    @SaCheckPermission("partner:quota:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerQuota> list(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              FePartnerQuotaQuery query) {
        PageResult<FePartnerQuota> result = quotaService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    /** 契约 §4.6.1：顶部 KPI（超额数、接近上限数等，10 字段） */
    @SaCheckPermission("partner:quota:list")
    @GetMapping("/metrics")
    public R<PartnerQuotaMetricsVO> metrics() {
        return R.ok(quotaService.metrics());
    }

    /** 契约 §4.6.8：异常结论（后端算，只返回有非空 issues 的条目） */
    @SaCheckPermission("partner:quota:list")
    @GetMapping("/issues")
    public R<List<PartnerQuotaIssueVO>> issues() {
        return R.ok(quotaService.issues());
    }

    /** 契约 §4.6.1：该配额的占用/释放流水（createTime DESC, id DESC） */
    @SaCheckPermission("partner:quota:list")
    @GetMapping("/{id}/usage")
    public R<List<FePartnerQuotaUsage>> usage(@PathVariable String id) {
        return R.ok(quotaService.usage(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:quota:query")
    @GetMapping("/{id}")
    public R<FePartnerQuota> detail(@PathVariable String id) {
        return R.ok(quotaService.detail(PartnerIds.parse(id)));
    }

    /** 契约 §4.6.5：新建配额，data=quotaNo，msg「配额已创建：{quotaNo}」 */
    @SaCheckPermission("partner:quota:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerQuotaCmd cmd) {
        String quotaNo = quotaService.create(cmd);
        return R.ok("配额已创建：" + quotaNo, quotaNo);
    }

    @SaCheckPermission("partner:quota:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerQuotaCmd cmd) {
        quotaService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:quota:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        quotaService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 契约 §4.6.3：占用配额（双闸 + 幂等） */
    @SaCheckPermission("partner:quota:edit")
    @PostMapping("/occupy")
    public R<Void> occupy(@RequestBody PartnerQuotaOccupyCmd cmd) {
        return R.ok(quotaService.occupy(cmd));
    }

    /** 契约 §4.6.4：释放配额（必填原因/单号） */
    @SaCheckPermission("partner:quota:edit")
    @PostMapping("/release")
    public R<Void> release(@RequestBody PartnerQuotaReleaseCmd cmd) {
        return R.ok(quotaService.release(cmd));
    }

    /** 契约 §4.6.6：调整配额上限（≥0 且 ≥已占用，写 adjust 留痕） */
    @SaCheckPermission("partner:quota:edit")
    @PostMapping("/adjust")
    public R<Void> adjust(@RequestBody PartnerQuotaAdjustCmd cmd) {
        return R.ok(quotaService.adjust(cmd));
    }

    /** 契约 §4.6.7：冻结/解冻（冻结必填原因；过期/结束不能冻结，写留痕） */
    @SaCheckPermission("partner:quota:edit")
    @PostMapping("/freeze")
    public R<Void> freeze(@RequestBody PartnerQuotaFreezeCmd cmd) {
        return R.ok(quotaService.freeze(cmd));
    }
}
package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerAccrualRunCmd;
import org.flowengine.partner.application.cmd.PartnerAccrualSettleCmd;
import org.flowengine.partner.application.cmd.PartnerIncentiveAccrualCmd;
import org.flowengine.partner.application.service.FePartnerIncentiveAccrualService;
import org.flowengine.partner.application.service.FePartnerIncentiveService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerIncentiveAccrual;
import org.flowengine.partner.domain.query.FePartnerIncentiveAccrualQuery;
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
 * 激励计提台账接口（契约 04 卷 §4.2 专项族 incentive / 附录 A.51：/partner/incentive/accrual）。
 *
 * <p>20261116-chenweihua：owner 档。通用 CRUD 为运维修正口径；
 * 执行计提 /run（partner:incentive:add）、确认 /{id}/confirm、兑现 /{id}/settle 走专项动作服务。
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerIncentiveAccrualController")
@RequestMapping("/partner/incentive/accrual")
@RequiredArgsConstructor
public class FePartnerIncentiveAccrualController {

    private final FePartnerIncentiveAccrualService incentiveAccrualService;
    private final FePartnerIncentiveService incentiveService;

    @SaCheckPermission("partner:incentive-accrual:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerIncentiveAccrual> list(@RequestParam(defaultValue = "1") int pageNum,
                                                         @RequestParam(defaultValue = "10") int pageSize,
                                                         FePartnerIncentiveAccrualQuery query) {
        PageResult<FePartnerIncentiveAccrual> result = incentiveAccrualService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:incentive-accrual:query")
    @GetMapping("/{id}")
    public R<FePartnerIncentiveAccrual> detail(@PathVariable String id) {
        return R.ok(incentiveAccrualService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:incentive-accrual:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerIncentiveAccrualCmd cmd) {
        return R.ok("操作成功", String.valueOf(incentiveAccrualService.create(cmd)));
    }

    @SaCheckPermission("partner:incentive-accrual:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerIncentiveAccrualCmd cmd) {
        incentiveAccrualService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:incentive-accrual:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        incentiveAccrualService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 契约 §4.2：执行计提（落库覆盖同政策旧记录），返回完整成功文案（含覆盖警告子句） */
    @SaCheckPermission("partner:incentive:add")
    @PostMapping("/run")
    public R<Void> run(@RequestBody PartnerAccrualRunCmd cmd) {
        return R.ok(incentiveService.run(cmd));
    }

    /** 契约 §4.2：伙伴确认，成功后伙伴门户可见 */
    @SaCheckPermission("partner:incentive:edit")
    @PostMapping("/{id}/confirm")
    public R<Void> confirm(@PathVariable String id) {
        incentiveService.confirm(PartnerIds.parse(id));
        return R.ok("已确认，伙伴门户可见");
    }

    /** 契约 §4.2：兑现（须已确认且幂等），deduct → 抵扣单 / cash → 付款单 */
    @SaCheckPermission("partner:incentive:edit")
    @PostMapping("/{id}/settle")
    public R<Void> settle(@PathVariable String id, @RequestBody PartnerAccrualSettleCmd cmd) {
        incentiveService.settle(PartnerIds.parse(id), cmd);
        String msg = "cash".equals(cmd.getPayoutType().trim()) ? "已生成付款单" : "已生成抵扣单";
        return R.ok(msg);
    }
}
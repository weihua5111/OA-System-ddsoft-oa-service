package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerIncentiveTxnCmd;
import org.flowengine.partner.application.service.FePartnerIncentiveTxnService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerIncentiveTxn;
import org.flowengine.partner.domain.query.FePartnerIncentiveTxnQuery;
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
 * 激励交易流水通用资源接口（契约 04 卷 §4.2 专项族 incentive / 附录 A.50：/partner/incentive/txn）。
 *
 * <p>20261116-chenweihua：owner 档，列表与单条操作均做 scope 收敛。
 * 接口形状统一 GET list / GET {id} / POST / PUT / DELETE；list 直接返回 TableDataInfo（顶层 rows）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerIncentiveTxnController")
@RequestMapping("/partner/incentive/txn")
@RequiredArgsConstructor
public class FePartnerIncentiveTxnController {

    private final FePartnerIncentiveTxnService incentiveTxnService;

    @SaCheckPermission("partner:incentive-txn:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerIncentiveTxn> list(@RequestParam(defaultValue = "1") int pageNum,
                                                     @RequestParam(defaultValue = "10") int pageSize,
                                                     FePartnerIncentiveTxnQuery query) {
        PageResult<FePartnerIncentiveTxn> result = incentiveTxnService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:incentive-txn:query")
    @GetMapping("/{id}")
    public R<FePartnerIncentiveTxn> detail(@PathVariable String id) {
        return R.ok(incentiveTxnService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:incentive-txn:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerIncentiveTxnCmd cmd) {
        return R.ok("操作成功", String.valueOf(incentiveTxnService.create(cmd)));
    }

    @SaCheckPermission("partner:incentive-txn:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerIncentiveTxnCmd cmd) {
        incentiveTxnService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:incentive-txn:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        incentiveTxnService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
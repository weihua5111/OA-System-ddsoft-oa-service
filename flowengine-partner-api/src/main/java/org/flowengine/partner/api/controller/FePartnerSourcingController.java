package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerQuoteShortlistCmd;
import org.flowengine.partner.application.cmd.PartnerRfqAwardCmd;
import org.flowengine.partner.application.cmd.PartnerRfqCancelCmd;
import org.flowengine.partner.application.cmd.PartnerRfqCmd;
import org.flowengine.partner.application.cmd.PartnerRfqInviteCmd;
import org.flowengine.partner.application.cmd.PartnerRfqQuoteCmd;
import org.flowengine.partner.application.service.FePartnerSourcingService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerAward;
import org.flowengine.partner.domain.entity.FePartnerRfq;
import org.flowengine.partner.domain.entity.FePartnerRfqQuote;
import org.flowengine.partner.domain.query.FePartnerAwardQuery;
import org.flowengine.partner.domain.query.FePartnerRfqQuery;
import org.flowengine.partner.domain.query.FePartnerRfqQuoteQuery;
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
 * 寻源域专项接口（契约 02 卷 §2.2/§2.3/§2.4：/partner/sourcing/rfq）。
 *
 * <p>20261115-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows）。
 * 询价单 CRUD + 邀请/取消，报价提交/入围/淘汰/比价读，定标/授标读。id 路径按 String 接收经 PartnerIds 转 Long。
 */
@Slf4j
@RestController("partnerSourcingController")
@RequestMapping("/partner/sourcing/rfq")
@RequiredArgsConstructor
public class FePartnerSourcingController {

    private final FePartnerSourcingService sourcingService;

    // ==================== 询价单 ====================

    @SaCheckPermission("partner:sourcing:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerRfq> list(@RequestParam(defaultValue = "1") int pageNum,
                                            @RequestParam(defaultValue = "10") int pageSize,
                                            FePartnerRfqQuery query) {
        PageResult<FePartnerRfq> result = sourcingService.pageRfq(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:sourcing:query")
    @GetMapping("/{id}")
    public R<FePartnerRfq> detail(@PathVariable String id) {
        return R.ok(sourcingService.detailRfq(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:sourcing:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerRfqCmd cmd) {
        return R.ok("操作成功", String.valueOf(sourcingService.createRfq(cmd)));
    }

    @SaCheckPermission("partner:sourcing:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerRfqCmd cmd) {
        sourcingService.updateRfq(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:sourcing:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        sourcingService.removeRfq(PartnerIds.parseList(ids));
        return R.ok();
    }

    @SaCheckPermission("partner:sourcing:edit")
    @PostMapping("/invite")
    public R<Void> invite(@RequestBody PartnerRfqInviteCmd cmd) {
        sourcingService.invite(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:sourcing:edit")
    @PostMapping("/cancel")
    public R<Void> cancel(@RequestBody PartnerRfqCancelCmd cmd) {
        sourcingService.cancel(cmd);
        return R.ok();
    }

    // ==================== 报价 ====================

    @SaCheckPermission("partner:sourcing:list")
    @GetMapping("/quote/list")
    public TableDataInfo<FePartnerRfqQuote> quoteList(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      FePartnerRfqQuoteQuery query) {
        PageResult<FePartnerRfqQuote> result = sourcingService.pageQuote(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:sourcing:query")
    @GetMapping("/quotes/{rfqId}")
    public R<List<FePartnerRfqQuote>> quotesByRfq(@PathVariable String rfqId) {
        return R.ok(sourcingService.quotesByRfq(PartnerIds.parse(rfqId)));
    }

    @SaCheckPermission("partner:sourcing:add")
    @PostMapping("/quote")
    public R<Void> submitQuote(@RequestBody PartnerRfqQuoteCmd cmd) {
        sourcingService.submitQuote(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:sourcing:edit")
    @PostMapping("/shortlist")
    public R<Void> shortlist(@RequestBody PartnerQuoteShortlistCmd cmd) {
        sourcingService.shortlist(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:sourcing:remove")
    @DeleteMapping("/quote/{ids}")
    public R<Void> removeQuote(@PathVariable String ids) {
        sourcingService.removeQuote(PartnerIds.parseList(ids));
        return R.ok();
    }

    // ==================== 授标 ====================

    @SaCheckPermission("partner:sourcing:list")
    @GetMapping("/award/list")
    public TableDataInfo<FePartnerAward> awardList(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                   FePartnerAwardQuery query) {
        PageResult<FePartnerAward> result = sourcingService.pageAward(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:sourcing:query")
    @GetMapping("/awards/{rfqId}")
    public R<List<FePartnerAward>> awardsByRfq(@PathVariable String rfqId) {
        return R.ok(sourcingService.awardsByRfq(PartnerIds.parse(rfqId)));
    }

    @SaCheckPermission("partner:sourcing:edit")
    @PostMapping("/award")
    public R<Void> award(@RequestBody PartnerRfqAwardCmd cmd) {
        sourcingService.award(cmd);
        return R.ok();
    }
}
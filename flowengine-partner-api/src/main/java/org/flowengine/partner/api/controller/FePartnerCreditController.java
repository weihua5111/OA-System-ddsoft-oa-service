package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerCreditCmd;
import org.flowengine.partner.application.service.FePartnerCreditService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerCredit;
import org.flowengine.partner.domain.query.FePartnerCreditQuery;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;

/**
 * 授信台账通用资源接口（契约 03 卷通用资源 credit / 附录 A.35 + §3.5：/partner/credit）。
 *
 * <p>20261116-chenweihua：接口形状统一 GET list / GET {id} / POST / PUT / DELETE；
 * list 直接返回 TableDataInfo（顶层 rows）。id 路径按 String 接收经 PartnerIds 转 Long。
 * 附加 GET /occupied?partnerId=：已占用额度（03 卷口径＝open 渠道订单合计，04 卷补配额占用）。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerCreditController")
@RequestMapping("/partner/credit")
@RequiredArgsConstructor
public class FePartnerCreditController {

    private final FePartnerCreditService creditService;

    @SaCheckPermission("partner:credit:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerCredit> list(@RequestParam(defaultValue = "1") int pageNum,
                                               @RequestParam(defaultValue = "10") int pageSize,
                                               FePartnerCreditQuery query) {
        PageResult<FePartnerCredit> result = creditService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:credit:query")
    @GetMapping("/{id}")
    public R<FePartnerCredit> detail(@PathVariable String id) {
        return R.ok(creditService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:credit:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerCreditCmd cmd) {
        return R.ok("操作成功", String.valueOf(creditService.create(cmd)));
    }

    @SaCheckPermission("partner:credit:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerCreditCmd cmd) {
        creditService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:credit:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        creditService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }

    /** 已占用额度（万元）：该伙伴 open 渠道订单合计（04 卷补配额占用） */
    @SaCheckPermission("partner:credit:list")
    @GetMapping("/occupied")
    public R<BigDecimal> occupied(@RequestParam(required = false) String partnerId) {
        Long pid = StringUtils.isBlank(partnerId) ? null : PartnerIds.parse(partnerId);
        return R.ok(creditService.occupied(pid));
    }
}

package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerSellOutSummaryCmd;
import org.flowengine.partner.application.service.FePartnerSellOutService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerSellOut;
import org.flowengine.partner.domain.query.FePartnerSellOutQuery;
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
 * 动销汇总通用资源接口（契约 03 卷通用资源 sellOut / 附录 A.46：/partner/sellOut）。
 *
 * <p>20261116-chenweihua：桥接简化形状，通用 CRUD；与专项终端动销订单（channel/sellout）是两个资源。
 * 入参为 PartnerSellOutSummaryCmd（避免与终端报单 PartnerSelloutCmd 在大小写不敏感文件系统同名冲突）。
 * 接口形状统一 GET list / GET {id} / POST / PUT / DELETE；list 直接返回 TableDataInfo（顶层 rows）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerSellOutController")
@RequestMapping("/partner/sellOut")
@RequiredArgsConstructor
public class FePartnerSellOutController {

    private final FePartnerSellOutService sellOutService;

    @SaCheckPermission("partner:sell-out:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerSellOut> list(@RequestParam(defaultValue = "1") int pageNum,
                                                @RequestParam(defaultValue = "10") int pageSize,
                                                FePartnerSellOutQuery query) {
        PageResult<FePartnerSellOut> result = sellOutService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:sell-out:query")
    @GetMapping("/{id}")
    public R<FePartnerSellOut> detail(@PathVariable String id) {
        return R.ok(sellOutService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:sell-out:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerSellOutSummaryCmd cmd) {
        return R.ok("操作成功", String.valueOf(sellOutService.create(cmd)));
    }

    @SaCheckPermission("partner:sell-out:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerSellOutSummaryCmd cmd) {
        sellOutService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:sell-out:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        sellOutService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}

package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerStoreCmd;
import org.flowengine.partner.application.service.FePartnerStoreService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerStore;
import org.flowengine.partner.domain.query.FePartnerStoreQuery;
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
 * 门店档案通用资源接口（契约 03 卷通用资源 store / 附录 A.47：/partner/store）。
 *
 * <p>20261116-chenweihua：桥接简化形状，通用 CRUD；与专项终端门店（channel/store）是两个资源。
 * 接口形状统一 GET list / GET {id} / POST / PUT / DELETE；list 直接返回 TableDataInfo（顶层 rows）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerStoreController")
@RequestMapping("/partner/store")
@RequiredArgsConstructor
public class FePartnerStoreController {

    private final FePartnerStoreService storeService;

    @SaCheckPermission("partner:store:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerStore> list(@RequestParam(defaultValue = "1") int pageNum,
                                              @RequestParam(defaultValue = "10") int pageSize,
                                              FePartnerStoreQuery query) {
        PageResult<FePartnerStore> result = storeService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:store:query")
    @GetMapping("/{id}")
    public R<FePartnerStore> detail(@PathVariable String id) {
        return R.ok(storeService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:store:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerStoreCmd cmd) {
        return R.ok("操作成功", String.valueOf(storeService.create(cmd)));
    }

    @SaCheckPermission("partner:store:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerStoreCmd cmd) {
        storeService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:store:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        storeService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}

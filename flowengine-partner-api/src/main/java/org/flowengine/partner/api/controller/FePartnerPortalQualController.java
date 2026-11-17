package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPortalQualCmd;
import org.flowengine.partner.application.cmd.PartnerPortalQualResubmitCmd;
import org.flowengine.partner.application.service.FePartnerPortalQualService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPortalQual;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 门户资质接口（契约 05 卷 §5.6：/partner/portal/qual，list/create/{id}/resubmit 三端点）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows），
 * partnerId 非空时按门户伙伴身份裁剪（PvPortalQuals.vue 读面补充）。create 回新 id（R.ok("操作成功", id)）；
 * resubmit 回成功文案（R.okMsg）。权限段 partner:portal:list/add/edit（门户域统一段，菜单迁移随收尾批补）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 */
@Slf4j
@RestController("partnerPortalQualController")
@RequestMapping("/partner/portal/qual")
@RequiredArgsConstructor
public class FePartnerPortalQualController {

    private final FePartnerPortalQualService qualService;

    @SaCheckPermission("partner:portal:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPortalQual> list(@RequestParam(defaultValue = "1") int pageNum,
                                                 @RequestParam(defaultValue = "10") int pageSize,
                                                 @RequestParam(required = false) Long partnerId) {
        PageResult<FePartnerPortalQual> result = qualService.page(pageNum, pageSize, partnerId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:portal:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerPortalQualCmd cmd) {
        return R.ok("操作成功", String.valueOf(qualService.create(cmd)));
    }

    @SaCheckPermission("partner:portal:edit")
    @PostMapping("/{id}/resubmit")
    public R<Void> resubmit(@PathVariable String id, @RequestBody PartnerPortalQualResubmitCmd cmd) {
        return R.okMsg(qualService.resubmit(PartnerIds.parse(id), cmd));
    }
}
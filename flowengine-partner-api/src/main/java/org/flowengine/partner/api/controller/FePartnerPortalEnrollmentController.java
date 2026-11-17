package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerPortalEnrollmentCmd;
import org.flowengine.partner.application.service.FePartnerPortalEnrollmentService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerPortalEnrollment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 课程报名接口（契约 05 卷 §5.6：/partner/portal/enrollment，list/create/progress 三端点）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows），
 * partnerId 非空时按门户伙伴身份裁剪。create 回新 id（R.ok("操作成功", id)）；progress 回成功文案（R.okMsg）。
 * 权限段 partner:portal:list/add/edit（门户域统一段，菜单迁移随收尾批补）。
 * id 路径按 String 接收经 PartnerIds 转 Long。</p>
 */
@Slf4j
@RestController("partnerPortalEnrollmentController")
@RequestMapping("/partner/portal/enrollment")
@RequiredArgsConstructor
public class FePartnerPortalEnrollmentController {

    private final FePartnerPortalEnrollmentService enrollmentService;

    @SaCheckPermission("partner:portal:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerPortalEnrollment> list(@RequestParam(defaultValue = "1") int pageNum,
                                                         @RequestParam(defaultValue = "10") int pageSize,
                                                         @RequestParam(required = false) Long partnerId) {
        PageResult<FePartnerPortalEnrollment> result = enrollmentService.page(pageNum, pageSize, partnerId);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:portal:add")
    @PostMapping
    public R<String> enroll(@RequestBody PartnerPortalEnrollmentCmd cmd) {
        return R.ok("操作成功", String.valueOf(enrollmentService.enroll(cmd)));
    }

    @SaCheckPermission("partner:portal:edit")
    @PostMapping("/{id}/progress")
    public R<Void> progress(@PathVariable String id) {
        return R.okMsg(enrollmentService.progress(PartnerIds.parse(id)));
    }
}

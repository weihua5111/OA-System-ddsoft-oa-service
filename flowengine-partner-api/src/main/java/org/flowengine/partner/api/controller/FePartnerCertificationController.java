package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerCertificationCmd;
import org.flowengine.partner.application.service.FePartnerCertificationService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerCertification;
import org.flowengine.partner.domain.query.FePartnerCertificationQuery;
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
 * 认证快照通用资源接口（契约 05 卷 §5.1 桥接 certification / 附录 A.43：/partner/certification）。
 *
 * <p>20261116-chenweihua：owner 档——列表经 PartnerDataScopeResolver 收敛（mine/dept/all），
 * 单条操作经 PartnerDocScopeGuard 守卫。list 直接返回 TableDataInfo（顶层 rows）。
 * 与专项生态认证 /partner/opportunity/cert 是两套形状，不复用。</p>
 *
 * @author flowengine
 */
@Slf4j
@RestController("partnerCertificationController")
@RequestMapping("/partner/certification")
@RequiredArgsConstructor
public class FePartnerCertificationController {

    private final FePartnerCertificationService certificationService;

    @SaCheckPermission("partner:certification:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerCertification> list(@RequestParam(defaultValue = "1") int pageNum,
                                                      @RequestParam(defaultValue = "10") int pageSize,
                                                      FePartnerCertificationQuery query) {
        PageResult<FePartnerCertification> result = certificationService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:certification:query")
    @GetMapping("/{id}")
    public R<FePartnerCertification> detail(@PathVariable String id) {
        return R.ok(certificationService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:certification:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerCertificationCmd cmd) {
        return R.ok("操作成功", String.valueOf(certificationService.create(cmd)));
    }

    @SaCheckPermission("partner:certification:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerCertificationCmd cmd) {
        certificationService.update(cmd);
        return R.ok();
    }

    @SaCheckPermission("partner:certification:remove")
    @DeleteMapping("/{ids}")
    public R<Void> remove(@PathVariable String ids) {
        certificationService.remove(PartnerIds.parseList(ids));
        return R.ok();
    }
}
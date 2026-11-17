package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerIdentityRegisterCmd;
import org.flowengine.partner.application.cmd.PartnerIdentityRegisterDecideCmd;
import org.flowengine.partner.application.service.FePartnerIdentityRegisterService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerIdentityRegister;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 门户注册申请接口（契约 05 卷 §5.6：/partner/identity/register，list/register/{id}/decide 三端点）。
 *
 * <p>20261116-chenweihua：Controller 只接收 → 转发 → 组装返回。list 直接返回 TableDataInfo（顶层 rows），
 * status 非空时按注册状态过滤（registrations/index.vue + register-status.vue 读面补充）。
 * register/decide 出参均 R&lt;RegisterRequest&gt;（R.ok(实体)）。权限段 partner:identity:list/add/edit
 * （identity 域统一段，菜单迁移随收尾批补；注册公开访问豁免属 06 身份域）。id 路径按 String 接收经 PartnerIds 转 Long。</p>
 */
@Slf4j
@RestController("partnerIdentityRegisterController")
@RequestMapping("/partner/identity/register")
@RequiredArgsConstructor
public class FePartnerIdentityRegisterController {

    private final FePartnerIdentityRegisterService registerService;

    @SaCheckPermission("partner:identity:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerIdentityRegister> list(@RequestParam(defaultValue = "1") int pageNum,
                                                         @RequestParam(defaultValue = "10") int pageSize,
                                                         @RequestParam(required = false) String status) {
        PageResult<FePartnerIdentityRegister> result = registerService.page(pageNum, pageSize, status);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:identity:add")
    @PostMapping
    public R<FePartnerIdentityRegister> register(@RequestBody PartnerIdentityRegisterCmd cmd) {
        return R.ok(registerService.register(cmd));
    }

    @SaCheckPermission("partner:identity:edit")
    @PostMapping("/{id}/decide")
    public R<FePartnerIdentityRegister> decide(@PathVariable String id, @RequestBody PartnerIdentityRegisterDecideCmd cmd) {
        return R.ok(registerService.decide(PartnerIds.parse(id), cmd));
    }
}
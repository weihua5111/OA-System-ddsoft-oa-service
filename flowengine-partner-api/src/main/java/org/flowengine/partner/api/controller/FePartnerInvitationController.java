package org.flowengine.partner.api.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.partner.application.cmd.PartnerInvitationCmd;
import org.flowengine.partner.application.service.FePartnerInvitationService;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.common.PartnerIds;
import org.flowengine.partner.domain.entity.FePartnerInvitation;
import org.flowengine.partner.domain.query.FePartnerInvitationQuery;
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
 * 伙伴邀请接口（契约 01 卷资源 invitation，owner 档）。
 * 20261115-chenweihua：list 直接返回 TableDataInfo（顶层 rows）；id 路径按 String 接收。显式 bean 名。
 * POST 即「发送邀请」（生成 token/inviteNo + 有效期）；
 * DELETE /{ids} 的契约语义是「取消邀请」（仅 pending 可取消，置 cancelled 而非逻辑删）。
 */
@Slf4j
@RestController("partnerInvitationController")
@RequestMapping("/partner/invitation")
@RequiredArgsConstructor
public class FePartnerInvitationController {

    private final FePartnerInvitationService invitationService;

    @SaCheckPermission("partner:invitation:list")
    @GetMapping("/list")
    public TableDataInfo<FePartnerInvitation> list(@RequestParam(defaultValue = "1") int pageNum,
                                                   @RequestParam(defaultValue = "10") int pageSize,
                                                   FePartnerInvitationQuery query) {
        PageResult<FePartnerInvitation> result = invitationService.page(pageNum, pageSize, query);
        return new TableDataInfo<>(result.getRows(), result.getTotal());
    }

    @SaCheckPermission("partner:invitation:query")
    @GetMapping("/{id}")
    public R<FePartnerInvitation> detail(@PathVariable String id) {
        return R.ok(invitationService.detail(PartnerIds.parse(id)));
    }

    @SaCheckPermission("partner:invitation:add")
    @PostMapping
    public R<String> create(@RequestBody PartnerInvitationCmd cmd) {
        return R.ok("操作成功", String.valueOf(invitationService.create(cmd)));
    }

    @SaCheckPermission("partner:invitation:edit")
    @PutMapping
    public R<Void> update(@RequestBody PartnerInvitationCmd cmd) {
        invitationService.update(cmd);
        return R.ok();
    }

    /** 取消邀请（契约 01 卷 §1.3）：仅 pending 可取消，置 cancelled，记录保留 */
    @SaCheckPermission("partner:invitation:remove")
    @DeleteMapping("/{ids}")
    public R<Void> cancel(@PathVariable String ids) {
        invitationService.cancel(PartnerIds.parseList(ids));
        return R.ok();
    }
}
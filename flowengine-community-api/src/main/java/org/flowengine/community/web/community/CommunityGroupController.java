/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.annotation.SaCheckLogin
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.Parameter
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.DeleteMapping
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.PutMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.community;

import cn.dev33.satoken.annotation.SaCheckLogin;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.community.dto.ApplyAuditDTO;
import org.flowengine.community.application.community.dto.ArticleAuditDTO;
import org.flowengine.community.application.community.dto.GroupCreateDTO;
import org.flowengine.community.application.community.dto.GroupQueryDTO;
import org.flowengine.community.application.community.dto.GroupUpdateDTO;
import org.flowengine.community.application.community.dto.LabelCreateDTO;
import org.flowengine.community.application.community.dto.MemberApplyDTO;
import org.flowengine.community.application.community.dto.MemberRoleUpdateDTO;
import org.flowengine.community.application.community.service.CommunityGroupService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.validation.annotation.Validated;

@RestController
@RequestMapping(value={"/fe/community-c/group"})
@Tag(name="\u793e\u533a\u5c0f\u7ec4", description="\u793e\u533a\u5c0f\u7ec4\u7528\u6237\u63a5\u53e3")
public class CommunityGroupController {
    private static final Logger log = LoggerFactory.getLogger(CommunityGroupController.class);
    private final CommunityGroupService communityGroupService;

    @GetMapping(value={"/list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u5c0f\u7ec4\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u5c0f\u7ec4\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u3001\u7c7b\u578b\u3001\u5206\u7c7b\u7b5b\u9009")
    public R<?> list(GroupQueryDTO query) {
        log.info("[Group] \u5206\u9875\u67e5\u8be2\u5c0f\u7ec4\u5217\u8868, query={}", (Object)query);
        return R.ok(this.communityGroupService.findGroupPage(query));
    }

    @GetMapping(value={"/search"})
    @Operation(summary="\u641c\u7d22\u5c0f\u7ec4", description="\u6839\u636e\u5173\u952e\u8bcd\u641c\u7d22\u5c0f\u7ec4")
    public R<?> search(@Parameter(description="\u5173\u952e\u8bcd") @RequestParam String keyword, @Parameter(description="\u9875\u7801") @RequestParam(defaultValue="1") int pageNo, @Parameter(description="\u6bcf\u9875\u5927\u5c0f") @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Group] \u641c\u7d22\u5c0f\u7ec4, keyword={}", (Object)keyword);
        return R.ok(this.communityGroupService.searchGroup(keyword, pageNo, pageSize));
    }

    @GetMapping(value={"/hot"})
    @Operation(summary="\u83b7\u53d6\u70ed\u95e8\u5c0f\u7ec4", description="\u83b7\u53d6\u70ed\u95e8\u5c0f\u7ec4\u6392\u884c\u699c")
    public R<?> hotGroups(@Parameter(description="\u5206\u7c7bID") @RequestParam(required=false) Long categoryId, @Parameter(description="\u9875\u7801") @RequestParam(defaultValue="1") int pageNo, @Parameter(description="\u6bcf\u9875\u5927\u5c0f") @RequestParam(defaultValue="10") int pageSize) {
        log.info("[Group] \u83b7\u53d6\u70ed\u95e8\u5c0f\u7ec4, categoryId={}", (Object)categoryId);
        return R.ok(this.communityGroupService.findHotGroups(categoryId, pageNo, pageSize));
    }

    @GetMapping(value={"/my"})
    @SaCheckLogin
    @Operation(summary="\u83b7\u53d6\u6211\u7684\u5c0f\u7ec4", description="\u83b7\u53d6\u6211\u52a0\u5165\u7684\u5c0f\u7ec4\u5217\u8868")
    public R<?> myGroups(@Parameter(description="\u9875\u7801") @RequestParam(defaultValue="1") int pageNo, @Parameter(description="\u6bcf\u9875\u5927\u5c0f") @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Group] \u83b7\u53d6\u6211\u7684\u5c0f\u7ec4");
        return R.ok(this.communityGroupService.findMyGroups(pageNo, pageSize));
    }

    @GetMapping(value={"/{id}"})
    @Operation(summary="\u83b7\u53d6\u5c0f\u7ec4\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u5c0f\u7ec4\u8be6\u60c5")
    public R<?> detail(@PathVariable Long id) {
        log.info("[Group] \u83b7\u53d6\u5c0f\u7ec4\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.communityGroupService.getGroupDetail(id));
    }

    @PostMapping
    @SaCheckLogin
    @Operation(summary="\u521b\u5efa\u5c0f\u7ec4", description="\u521b\u5efa\u65b0\u5c0f\u7ec4")
    public R<?> create(@Valid @RequestBody GroupCreateDTO dto) {
        log.info("[Group] \u521b\u5efa\u5c0f\u7ec4, groupName={}", (Object)dto.getGroupName());
        return R.ok((Object)this.communityGroupService.createGroup(dto));
    }

    @PutMapping(value={"/{id}"})
    @SaCheckLogin
    @Operation(summary="\u66f4\u65b0\u5c0f\u7ec4", description="\u66f4\u65b0\u5c0f\u7ec4\u4fe1\u606f")
    public R<?> update(@PathVariable Long id, @Valid @RequestBody GroupUpdateDTO dto) {
        log.info("[Group] \u66f4\u65b0\u5c0f\u7ec4, id={}", (Object)id);
        return this.communityGroupService.updateGroup(id, dto) ? R.ok() : R.fail((String)"\u66f4\u65b0\u5931\u8d25");
    }

    @DeleteMapping(value={"/{id}"})
    @SaCheckLogin
    @Operation(summary="\u5220\u9664\u5c0f\u7ec4", description="\u5220\u9664\u5c0f\u7ec4")
    public R<?> delete(@PathVariable Long id) {
        log.info("[Group] \u5220\u9664\u5c0f\u7ec4, id={}", (Object)id);
        return this.communityGroupService.deleteGroup(id) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @GetMapping(value={"/{id}/member/list"})
    @Operation(summary="\u83b7\u53d6\u5c0f\u7ec4\u6210\u5458\u5217\u8868", description="\u83b7\u53d6\u5c0f\u7ec4\u6210\u5458\u5217\u8868")
    public R<?> memberList(@PathVariable Long id, @Parameter(description="\u8eab\u4efd\u7b5b\u9009") @RequestParam(required=false) String identity, @Parameter(description="\u5173\u952e\u8bcd") @RequestParam(required=false) String keyword, @Parameter(description="\u9875\u7801") @RequestParam(defaultValue="1") int pageNo, @Parameter(description="\u6bcf\u9875\u5927\u5c0f") @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Group] \u83b7\u53d6\u5c0f\u7ec4\u6210\u5458\u5217\u8868, groupId={}", (Object)id);
        return R.ok(this.communityGroupService.findMemberPage(id, identity, keyword, pageNo, pageSize));
    }

    @PostMapping(value={"/{id}/member/apply"})
    @SaCheckLogin
    @Operation(summary="\u7533\u8bf7\u52a0\u5165", description="\u7533\u8bf7\u52a0\u5165\u5c0f\u7ec4")
    public R<?> applyJoin(@PathVariable Long id, @RequestBody(required=false) MemberApplyDTO dto) {
        log.info("[Group] \u7533\u8bf7\u52a0\u5165\u5c0f\u7ec4, groupId={}", (Object)id);
        if (dto == null) {
            dto = new MemberApplyDTO();
        }
        dto.setGroupId(id);
        dto.setApplyType("1");
        return R.ok((Object)this.communityGroupService.applyJoinGroup(dto));
    }

    @PostMapping(value={"/{id}/member/invite"})
    @SaCheckLogin
    @Operation(summary="\u9080\u8bf7\u52a0\u5165", description="\u9080\u8bf7\u7528\u6237\u52a0\u5165\u5c0f\u7ec4")
    public R<?> inviteJoin(@PathVariable Long id, @Valid @RequestBody MemberApplyDTO dto) {
        log.info("[Group] \u9080\u8bf7\u52a0\u5165\u5c0f\u7ec4, groupId={}, invitedUser={}", (Object)id, (Object)dto.getInvitedUserId());
        dto.setGroupId(id);
        dto.setApplyType("2");
        return R.ok((Object)this.communityGroupService.inviteJoinGroup(dto));
    }

    @PostMapping(value={"/{id}/member/approve"})
    @SaCheckLogin
    @Operation(summary="\u5ba1\u6279\u901a\u8fc7", description="\u5ba1\u6279\u901a\u8fc7\u7533\u8bf7")
    public R<?> approveApply(@PathVariable Long id, @Validated @RequestBody ApplyAuditDTO dto) {
        log.info("[Group] \u5ba1\u6279\u901a\u8fc7, applyId={}", (Object)dto.getApplyId());
        dto.setOperate(1);
        return this.communityGroupService.auditApply(dto) ? R.ok() : R.fail((String)"\u5ba1\u6279\u5931\u8d25");
    }

    @PostMapping(value={"/{id}/member/reject"})
    @SaCheckLogin
    @Operation(summary="\u5ba1\u6279\u62d2\u7edd", description="\u5ba1\u6279\u62d2\u7edd\u7533\u8bf7")
    public R<?> rejectApply(@PathVariable Long id, @Validated @RequestBody ApplyAuditDTO dto) {
        log.info("[Group] \u5ba1\u6279\u62d2\u7edd, applyId={}", (Object)dto.getApplyId());
        dto.setOperate(0);
        return this.communityGroupService.auditApply(dto) ? R.ok() : R.fail((String)"\u5ba1\u6279\u5931\u8d25");
    }

    @DeleteMapping(value={"/{id}/member/quit"})
    @SaCheckLogin
    @Operation(summary="\u9000\u51fa\u5c0f\u7ec4", description="\u9000\u51fa\u5f53\u524d\u6240\u5728\u5c0f\u7ec4")
    public R<?> quitGroup(@PathVariable Long id) {
        log.info("[Group] \u9000\u51fa\u5c0f\u7ec4, groupId={}", (Object)id);
        return this.communityGroupService.quitGroup(id) ? R.ok() : R.fail((String)"\u9000\u51fa\u5931\u8d25");
    }

    @DeleteMapping(value={"/{id}/member/{userId}"})
    @SaCheckLogin
    @Operation(summary="\u79fb\u9664\u6210\u5458", description="\u79fb\u9664\u5c0f\u7ec4\u6210\u5458")
    public R<?> removeMember(@PathVariable Long id, @PathVariable String userId) {
        log.info("[Group] \u79fb\u9664\u6210\u5458, groupId={}, userId={}", (Object)id, (Object)userId);
        return this.communityGroupService.removeMember(id, userId) ? R.ok() : R.fail((String)"\u79fb\u9664\u5931\u8d25");
    }

    @PutMapping(value={"/{id}/member/{userId}/role"})
    @SaCheckLogin
    @Operation(summary="\u8bbe\u7f6e\u89d2\u8272", description="\u8bbe\u7f6e\u6210\u5458\u89d2\u8272\u6216\u7981\u8a00")
    public R<?> setMemberRole(@PathVariable Long id, @PathVariable String userId, @Valid @RequestBody MemberRoleUpdateDTO dto) {
        log.info("[Group] \u8bbe\u7f6e\u89d2\u8272, groupId={}, userId={}", (Object)id, (Object)userId);
        dto.setMemberId(CommunityGroupController.parseLong(userId));
        return this.communityGroupService.updateMemberRole(dto) ? R.ok() : R.fail((String)"\u8bbe\u7f6e\u5931\u8d25");
    }

    @GetMapping(value={"/{id}/article/pending"})
    @SaCheckLogin
    @Operation(summary="\u83b7\u53d6\u5f85\u5ba1\u6838\u6587\u7ae0", description="\u83b7\u53d6\u5f85\u5ba1\u6838\u6587\u7ae0\u5217\u8868")
    public R<?> pendingArticles(@PathVariable Long id, @Parameter(description="\u9875\u7801") @RequestParam(defaultValue="1") int pageNo, @Parameter(description="\u6bcf\u9875\u5927\u5c0f") @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Group] \u83b7\u53d6\u5f85\u5ba1\u6838\u6587\u7ae0, groupId={}", (Object)id);
        return R.ok(this.communityGroupService.findPendingArticlePage(id, pageNo, pageSize));
    }

    @PostMapping(value={"/{id}/article/{aid}/approve"})
    @SaCheckLogin
    @Operation(summary="\u5ba1\u6838\u901a\u8fc7", description="\u5ba1\u6838\u6587\u7ae0\u901a\u8fc7")
    public R<?> approveArticle(@PathVariable Long id, @PathVariable Long aid, @RequestBody(required=false) ArticleAuditDTO dto) {
        log.info("[Group] \u5ba1\u6838\u901a\u8fc7\u6587\u7ae0, groupId={}, articleId={}", (Object)id, (Object)aid);
        if (dto == null) {
            dto = new ArticleAuditDTO();
        }
        dto.setArticleRelationId(aid);
        dto.setOperate(1);
        return this.communityGroupService.auditArticle(dto) ? R.ok() : R.fail((String)"\u5ba1\u6838\u5931\u8d25");
    }

    @PostMapping(value={"/{id}/article/{aid}/reject"})
    @SaCheckLogin
    @Operation(summary="\u5ba1\u6838\u62d2\u7edd", description="\u5ba1\u6838\u6587\u7ae0\u62d2\u7edd")
    public R<?> rejectArticle(@PathVariable Long id, @PathVariable Long aid, @RequestBody(required=false) ArticleAuditDTO dto) {
        log.info("[Group] \u5ba1\u6838\u62d2\u7edd\u6587\u7ae0, groupId={}, articleId={}", (Object)id, (Object)aid);
        if (dto == null) {
            dto = new ArticleAuditDTO();
        }
        dto.setArticleRelationId(aid);
        dto.setOperate(0);
        return this.communityGroupService.auditArticle(dto) ? R.ok() : R.fail((String)"\u5ba1\u6838\u5931\u8d25");
    }

    @PostMapping(value={"/{id}/article/{aid}/top"})
    @SaCheckLogin
    @Operation(summary="\u7f6e\u9876\u6587\u7ae0", description="\u7f6e\u9876/\u53d6\u6d88\u7f6e\u9876\u6587\u7ae0")
    public R<?> topArticle(@PathVariable Long id, @PathVariable Long aid, @RequestParam(defaultValue="true") boolean topFlag) {
        log.info("[Group] \u7f6e\u9876\u6587\u7ae0, groupId={}, articleId={}, top={}", new Object[]{id, aid, topFlag});
        return this.communityGroupService.updateArticleTop(id, aid, topFlag) ? R.ok() : R.fail((String)"\u64cd\u4f5c\u5931\u8d25");
    }

    @DeleteMapping(value={"/{id}/article/{aid}"})
    @SaCheckLogin
    @Operation(summary="\u79fb\u9664\u6587\u7ae0", description="\u4ece\u5c0f\u7ec4\u79fb\u9664\u6587\u7ae0")
    public R<?> removeArticle(@PathVariable Long id, @PathVariable Long aid) {
        log.info("[Group] \u79fb\u9664\u6587\u7ae0, groupId={}, articleId={}", (Object)id, (Object)aid);
        return this.communityGroupService.removeGroupArticle(id, aid) ? R.ok() : R.fail((String)"\u79fb\u9664\u5931\u8d25");
    }

    @GetMapping(value={"/{id}/label/list"})
    @Operation(summary="\u83b7\u53d6\u6807\u7b7e\u5217\u8868", description="\u83b7\u53d6\u5c0f\u7ec4\u6807\u7b7e\u5217\u8868")
    public R<?> labelList(@PathVariable Long id) {
        log.info("[Group] \u83b7\u53d6\u6807\u7b7e\u5217\u8868, groupId={}", (Object)id);
        return R.ok(this.communityGroupService.findLabels(id));
    }

    @PostMapping(value={"/{id}/label"})
    @SaCheckLogin
    @Operation(summary="\u521b\u5efa\u6807\u7b7e", description="\u521b\u5efa\u5c0f\u7ec4\u6807\u7b7e")
    public R<?> createLabel(@PathVariable Long id, @Valid @RequestBody LabelCreateDTO dto) {
        log.info("[Group] \u521b\u5efa\u6807\u7b7e, groupId={}, name={}", (Object)id, (Object)dto.getLabelName());
        dto.setGroupId(id);
        return R.ok((Object)this.communityGroupService.createLabel(dto));
    }

    @DeleteMapping(value={"/{id}/label/{labelId}"})
    @SaCheckLogin
    @Operation(summary="\u5220\u9664\u6807\u7b7e", description="\u5220\u9664\u5c0f\u7ec4\u6807\u7b7e")
    public R<?> deleteLabel(@PathVariable Long id, @PathVariable Long labelId) {
        log.info("[Group] \u5220\u9664\u6807\u7b7e, groupId={}, labelId={}", (Object)id, (Object)labelId);
        return this.communityGroupService.deleteLabel(labelId) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    private static Long parseLong(String s) {
        try {
            return Long.parseLong(s);
        }
        catch (Exception e) {
            return null;
        }
    }

    @Generated
    public CommunityGroupController(CommunityGroupService communityGroupService) {
        this.communityGroupService = communityGroupService;
    }
}

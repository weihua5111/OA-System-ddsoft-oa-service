/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.annotation.SaCheckPermission
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.common.log.annotation.Log
 *  org.flowengine.common.log.enums.BusinessType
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
package org.flowengine.community.web.admin;

import cn.dev33.satoken.annotation.SaCheckPermission;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.Generated;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.community.application.community.dto.ApplyAuditDTO;
import org.flowengine.community.application.community.dto.ArticleAuditDTO;
import org.flowengine.community.application.community.dto.GroupCreateDTO;
import org.flowengine.community.application.community.dto.GroupQueryDTO;
import org.flowengine.community.application.community.dto.GroupUpdateDTO;
import org.flowengine.community.application.community.dto.LabelCreateDTO;
import org.flowengine.community.application.community.dto.LabelUpdateDTO;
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

@RestController
@RequestMapping(value={"/fe/community-c/admin/group"})
@Tag(name="\u793e\u533a\u5c0f\u7ec4\u7ba1\u7406", description="\u793e\u533a\u5c0f\u7ec4\u540e\u53f0\u7ba1\u7406\u63a5\u53e3")
public class CommunityGroupAdminController {
    private static final Logger log = LoggerFactory.getLogger(CommunityGroupAdminController.class);
    private final CommunityGroupService communityGroupService;

    @PostMapping(value={"/list"})
    @SaCheckPermission(value={"community:group:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u5c0f\u7ec4\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u5c0f\u7ec4\u5217\u8868")
    public R<?> list(@RequestBody(required=false) GroupQueryDTO query) {
        log.info("[Admin-Group] \u5206\u9875\u67e5\u8be2\u5c0f\u7ec4\u5217\u8868, query={}", (Object)query);
        return R.ok(this.communityGroupService.findGroupPage(query));
    }

    @GetMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:group:query"})
    @Operation(summary="\u83b7\u53d6\u5c0f\u7ec4\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u5c0f\u7ec4\u8be6\u60c5")
    public R<?> detail(@PathVariable Long id) {
        log.info("[Admin-Group] \u83b7\u53d6\u5c0f\u7ec4\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.communityGroupService.getGroupDetail(id));
    }

    @PostMapping
    @SaCheckPermission(value={"community:group:add"})
    @Operation(summary="\u521b\u5efa\u5c0f\u7ec4", description="\u521b\u5efa\u65b0\u5c0f\u7ec4")
    @Log(title="\u793e\u533a\u5c0f\u7ec4", businessType=BusinessType.INSERT)
    public R<?> create(@Valid @RequestBody GroupCreateDTO dto) {
        log.info("[Admin-Group] \u521b\u5efa\u5c0f\u7ec4, name={}", (Object)dto.getGroupName());
        return R.ok((Object)this.communityGroupService.createGroup(dto));
    }

    @PutMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:group:edit"})
    @Operation(summary="\u66f4\u65b0\u5c0f\u7ec4", description="\u66f4\u65b0\u5c0f\u7ec4\u4fe1\u606f")
    @Log(title="\u793e\u533a\u5c0f\u7ec4", businessType=BusinessType.UPDATE)
    public R<?> update(@PathVariable Long id, @Valid @RequestBody GroupUpdateDTO dto) {
        log.info("[Admin-Group] \u66f4\u65b0\u5c0f\u7ec4, id={}", (Object)id);
        return this.communityGroupService.updateGroup(id, dto) ? R.ok() : R.fail((String)"\u66f4\u65b0\u5931\u8d25");
    }

    @DeleteMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:group:remove"})
    @Operation(summary="\u5220\u9664\u5c0f\u7ec4", description="\u5220\u9664\u5c0f\u7ec4")
    @Log(title="\u793e\u533a\u5c0f\u7ec4", businessType=BusinessType.DELETE)
    public R<?> delete(@PathVariable Long id) {
        log.info("[Admin-Group] \u5220\u9664\u5c0f\u7ec4, id={}", (Object)id);
        return this.communityGroupService.deleteGroup(id) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @GetMapping(value={"/{id}/member/list"})
    @SaCheckPermission(value={"community:group:query"})
    @Operation(summary="\u83b7\u53d6\u5c0f\u7ec4\u6210\u5458\u5217\u8868", description="\u83b7\u53d6\u5c0f\u7ec4\u6210\u5458\u5217\u8868")
    public R<?> memberList(@PathVariable Long id, @RequestParam(required=false) String identity, @RequestParam(required=false) String keyword, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Group] \u83b7\u53d6\u5c0f\u7ec4\u6210\u5458\u5217\u8868, groupId={}", (Object)id);
        return R.ok(this.communityGroupService.findMemberPage(id, identity, keyword, pageNo, pageSize));
    }

    @DeleteMapping(value={"/{id}/member/{userId}"})
    @SaCheckPermission(value={"community:group:edit"})
    @Operation(summary="\u79fb\u9664\u6210\u5458", description="\u4ece\u5c0f\u7ec4\u6210\u5458\u5217\u8868\u4e2d\u79fb\u9664\u6210\u5458")
    @Log(title="\u793e\u533a\u5c0f\u7ec4\u6210\u5458", businessType=BusinessType.DELETE)
    public R<?> removeMember(@PathVariable Long id, @PathVariable String userId) {
        log.info("[Admin-Group] \u79fb\u9664\u6210\u5458, groupId={}, userId={}", (Object)id, (Object)userId);
        return this.communityGroupService.removeMember(id, userId) ? R.ok() : R.fail((String)"\u79fb\u9664\u5931\u8d25");
    }

    @PutMapping(value={"/{id}/member/role"})
    @SaCheckPermission(value={"community:group:edit"})
    @Operation(summary="\u8bbe\u7f6e\u6210\u5458\u89d2\u8272", description="\u8bbe\u7f6e\u6210\u5458\u89d2\u8272\u6216\u7981\u8a00")
    @Log(title="\u793e\u533a\u5c0f\u7ec4\u6210\u5458", businessType=BusinessType.UPDATE)
    public R<?> updateMemberRole(@Valid @RequestBody MemberRoleUpdateDTO dto) {
        log.info("[Admin-Group] \u8bbe\u7f6e\u6210\u5458\u89d2\u8272, dto={}", (Object)dto);
        return this.communityGroupService.updateMemberRole(dto) ? R.ok() : R.fail((String)"\u8bbe\u7f6e\u5931\u8d25");
    }

    @GetMapping(value={"/{id}/apply/list"})
    @SaCheckPermission(value={"community:group:query"})
    @Operation(summary="\u83b7\u53d6\u7533\u8bf7\u5217\u8868", description="\u83b7\u53d6\u5c0f\u7ec4\u7533\u8bf7\u5217\u8868")
    public R<?> applyList(@PathVariable Long id, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Group] \u83b7\u53d6\u7533\u8bf7\u5217\u8868, groupId={}", (Object)id);
        return R.ok(this.communityGroupService.findPendingApplyPage(id, pageNo, pageSize));
    }

    @PostMapping(value={"/apply/audit"})
    @SaCheckPermission(value={"community:group:edit"})
    @Operation(summary="\u5ba1\u6279\u7533\u8bf7", description="\u5ba1\u6279\u52a0\u5165\u5c0f\u7ec4\u7684\u7533\u8bf7")
    @Log(title="\u793e\u533a\u5c0f\u7ec4\u7533\u8bf7", businessType=BusinessType.UPDATE)
    public R<?> auditApply(@Valid @RequestBody ApplyAuditDTO dto) {
        log.info("[Admin-Group] \u5ba1\u6279\u7533\u8bf7, applyId={}", (Object)dto.getApplyId());
        return this.communityGroupService.auditApply(dto) ? R.ok() : R.fail((String)"\u5ba1\u6279\u5931\u8d25");
    }

    @GetMapping(value={"/{id}/article/pending"})
    @SaCheckPermission(value={"community:group:query"})
    @Operation(summary="\u83b7\u53d6\u5f85\u5ba1\u6838\u6587\u7ae0", description="\u83b7\u53d6\u5c0f\u7ec4\u5f85\u5ba1\u6838\u6587\u7ae0\u5217\u8868")
    public R<?> pendingArticles(@PathVariable Long id, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Group] \u83b7\u53d6\u5f85\u5ba1\u6838\u6587\u7ae0, groupId={}", (Object)id);
        return R.ok(this.communityGroupService.findPendingArticlePage(id, pageNo, pageSize));
    }

    @PostMapping(value={"/article/audit"})
    @SaCheckPermission(value={"community:group:edit"})
    @Operation(summary="\u5ba1\u6838\u6587\u7ae0", description="\u5ba1\u6838\u5c0f\u7ec4\u6587\u7ae0")
    @Log(title="\u793e\u533a\u5c0f\u7ec4\u6587\u7ae0", businessType=BusinessType.UPDATE)
    public R<?> auditArticle(@Valid @RequestBody ArticleAuditDTO dto) {
        log.info("[Admin-Group] \u5ba1\u6838\u6587\u7ae0, relationId={}", (Object)dto.getArticleRelationId());
        return this.communityGroupService.auditArticle(dto) ? R.ok() : R.fail((String)"\u5ba1\u6838\u5931\u8d25");
    }

    @PutMapping(value={"/{id}/article/{articleId}/top"})
    @SaCheckPermission(value={"community:group:edit"})
    @Operation(summary="\u7f6e\u9876\u6587\u7ae0", description="\u8bbe\u7f6e/\u53d6\u6d88\u6587\u7ae0\u7f6e\u9876")
    @Log(title="\u793e\u533a\u5c0f\u7ec4\u6587\u7ae0", businessType=BusinessType.UPDATE)
    public R<?> topArticle(@PathVariable Long id, @PathVariable Long articleId, @RequestParam(defaultValue="true") boolean topFlag) {
        log.info("[Admin-Group] \u7f6e\u9876\u6587\u7ae0, groupId={}, articleId={}, top={}", new Object[]{id, articleId, topFlag});
        return this.communityGroupService.updateArticleTop(id, articleId, topFlag) ? R.ok() : R.fail((String)"\u64cd\u4f5c\u5931\u8d25");
    }

    @DeleteMapping(value={"/{id}/article/{articleId}"})
    @SaCheckPermission(value={"community:group:edit"})
    @Operation(summary="\u79fb\u9664\u6587\u7ae0", description="\u4ece\u5c0f\u7ec4\u79fb\u9664\u6587\u7ae0")
    @Log(title="\u793e\u533a\u5c0f\u7ec4\u6587\u7ae0", businessType=BusinessType.DELETE)
    public R<?> removeArticle(@PathVariable Long id, @PathVariable Long articleId) {
        log.info("[Admin-Group] \u79fb\u9664\u6587\u7ae0, groupId={}, articleId={}", (Object)id, (Object)articleId);
        return this.communityGroupService.removeGroupArticle(id, articleId) ? R.ok() : R.fail((String)"\u79fb\u9664\u5931\u8d25");
    }

    @GetMapping(value={"/{id}/label/list"})
    @SaCheckPermission(value={"community:group:query"})
    @Operation(summary="\u83b7\u53d6\u6807\u7b7e\u5217\u8868", description="\u83b7\u53d6\u5c0f\u7ec4\u6807\u7b7e\u5217\u8868")
    public R<?> labelList(@PathVariable Long id) {
        log.info("[Admin-Group] \u83b7\u53d6\u6807\u7b7e\u5217\u8868, groupId={}", (Object)id);
        return R.ok(this.communityGroupService.findLabels(id));
    }

    @PostMapping(value={"/label"})
    @SaCheckPermission(value={"community:group:add"})
    @Operation(summary="\u521b\u5efa\u6807\u7b7e", description="\u521b\u5efa\u5c0f\u7ec4\u6807\u7b7e")
    @Log(title="\u793e\u533a\u5c0f\u7ec4\u6807\u7b7e", businessType=BusinessType.INSERT)
    public R<?> createLabel(@Valid @RequestBody LabelCreateDTO dto) {
        log.info("[Admin-Group] \u521b\u5efa\u6807\u7b7e, groupId={}, name={}", (Object)dto.getGroupId(), (Object)dto.getLabelName());
        return R.ok((Object)this.communityGroupService.createLabel(dto));
    }

    @PutMapping(value={"/label/{id}"})
    @SaCheckPermission(value={"community:group:edit"})
    @Operation(summary="\u66f4\u65b0\u6807\u7b7e", description="\u66f4\u65b0\u5c0f\u7ec4\u6807\u7b7e")
    @Log(title="\u793e\u533a\u5c0f\u7ec4\u6807\u7b7e", businessType=BusinessType.UPDATE)
    public R<?> updateLabel(@PathVariable Long id, @Valid @RequestBody LabelUpdateDTO dto) {
        log.info("[Admin-Group] \u66f4\u65b0\u6807\u7b7e, id={}", (Object)id);
        return this.communityGroupService.updateLabel(id, dto) ? R.ok() : R.fail((String)"\u66f4\u65b0\u5931\u8d25");
    }

    @DeleteMapping(value={"/label/{id}"})
    @SaCheckPermission(value={"community:group:remove"})
    @Operation(summary="\u5220\u9664\u6807\u7b7e", description="\u5220\u9664\u5c0f\u7ec4\u6807\u7b7e")
    @Log(title="\u793e\u533a\u5c0f\u7ec4\u6807\u7b7e", businessType=BusinessType.DELETE)
    public R<?> deleteLabel(@PathVariable Long id) {
        log.info("[Admin-Group] \u5220\u9664\u6807\u7b7e, id={}", (Object)id);
        return this.communityGroupService.deleteLabel(id) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @Generated
    public CommunityGroupAdminController(CommunityGroupService communityGroupService) {
        this.communityGroupService = communityGroupService;
    }
}

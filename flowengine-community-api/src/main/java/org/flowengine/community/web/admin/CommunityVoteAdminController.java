/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  cn.dev33.satoken.annotation.SaCheckPermission
 *  io.swagger.v3.oas.annotations.Operation
 *  io.swagger.v3.oas.annotations.tags.Tag
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.satoken.utils.LoginHelper
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.common.log.annotation.Log
 *  org.flowengine.common.log.enums.BusinessType
 *  org.flowengine.community.application.community.service.CommunityService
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
import java.util.Map;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.community.application.community.dto.VoteCreateDTO;
import org.flowengine.community.application.community.service.CommunityService;
import org.flowengine.community.config.CommunityIdempotentService;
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
@RequestMapping(value={"/fe/community-c/admin/vote"})
@Tag(name="\u793e\u533a\u6295\u7968\u7ba1\u7406", description="\u793e\u533a\u6295\u7968\u540e\u53f0\u7ba1\u7406\u63a5\u53e3")
public class CommunityVoteAdminController {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(CommunityVoteAdminController.class);
    private final CommunityService communityService;
    private final CommunityIdempotentService idempotentService;

    @GetMapping(value={"/list"})
    @SaCheckPermission(value={"community:vote:list"})
    @Operation(summary="\u5206\u9875\u67e5\u8be2\u6295\u7968\u5217\u8868", description="\u5206\u9875\u67e5\u8be2\u6295\u7968\u5217\u8868\uff0c\u652f\u6301\u5173\u952e\u8bcd\u3001\u72b6\u6001\u7b5b\u9009")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer state, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Admin-Vote] \u5206\u9875\u67e5\u8be2\u6295\u7968\u5217\u8868, keyword={}, state={}", (Object)keyword, (Object)state);
        return R.ok((Object)this.communityService.findVotePage(keyword, state, pageNo, pageSize));
    }

    @GetMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:vote:query"})
    @Operation(summary="\u83b7\u53d6\u6295\u7968\u8be6\u60c5", description="\u6839\u636eID\u83b7\u53d6\u6295\u7968\u8be6\u60c5")
    public R<?> detail(@PathVariable Long id) {
        log.info("[Admin-Vote] \u83b7\u53d6\u6295\u7968\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.communityService.getVoteDetail(id));
    }

    @GetMapping(value={"/{id}/edit"})
    @SaCheckPermission(value={"community:vote:query"})
    @Operation(summary="\u83b7\u53d6\u6295\u7968\u8be6\u60c5\uff08\u7f16\u8f91\uff09", description="\u6839\u636eID\u83b7\u53d6\u6295\u7968\u8be6\u60c5\u7528\u4e8e\u7f16\u8f91")
    public R<?> detailForEdit(@PathVariable Long id) {
        String operatorUserId = this.currentUserId();
        log.info("[Admin-Vote] \u83b7\u53d6\u6295\u7968\u8be6\u60c5\uff08\u7f16\u8f91\uff09, id={}, operator={}", (Object)id, (Object)operatorUserId);
        return R.ok((Object)this.communityService.getVoteDetailForEdit(id, operatorUserId));
    }

    @PostMapping
    @SaCheckPermission(value={"community:vote:add"})
    @Operation(summary="\u521b\u5efa\u6295\u7968", description="\u521b\u5efa\u65b0\u6295\u7968")
    @Log(title="\u793e\u533a\u6295\u7968", businessType=BusinessType.INSERT)
    public R<?> add(@RequestBody @Valid VoteCreateDTO dto) {
        String userId = this.currentUserId();
        String userName = this.currentUserName();
        String userPhoto = this.currentUserPhoto();
        log.info("[Admin-Vote] \u521b\u5efa\u6295\u7968, operator={}", (Object)userId);
        Long id = this.communityService.createVote(dto, userId, userName, userPhoto);
        return R.ok((Object)id);
    }

    @PutMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:vote:edit"})
    @Operation(summary="\u4fee\u6539\u6295\u7968", description="\u4fee\u6539\u6295\u7968\u4fe1\u606f")
    @Log(title="\u793e\u533a\u6295\u7968", businessType=BusinessType.UPDATE)
    public R<?> update(@PathVariable Long id, @RequestBody @Valid VoteCreateDTO dto) {
        dto.setId(id);
        String userId = this.currentUserId();
        String userName = this.currentUserName();
        log.info("[Admin-Vote] \u4fee\u6539\u6295\u7968, id={}, operator={}", (Object)id, (Object)userId);
        Long result = this.communityService.updateVote(dto, userId, userName);
        return R.ok((Object)result);
    }

    @DeleteMapping(value={"/{id}"})
    @SaCheckPermission(value={"community:vote:remove"})
    @Operation(summary="\u5220\u9664\u6295\u7968", description="\u5220\u9664\u6295\u7968")
    @Log(title="\u793e\u533a\u6295\u7968", businessType=BusinessType.DELETE)
    public R<?> delete(@PathVariable Long id) {
        String userId = this.currentUserId();
        log.info("[Admin-Vote] \u5220\u9664\u6295\u7968, id={}, operator={}", (Object)id, (Object)userId);
        return this.communityService.deleteVote(id, userId) ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25");
    }

    @PostMapping(value={"/{id}/publish"})
    @SaCheckPermission(value={"community:vote:edit"})
    @Operation(summary="\u53d1\u5e03\u6295\u7968", description="\u53d1\u5e03\u6295\u7968")
    @Log(title="\u793e\u533a\u6295\u7968", businessType=BusinessType.UPDATE)
    public R<?> publish(@PathVariable Long id) {
        String userId = this.currentUserId();
        log.info("[Admin-Vote] \u53d1\u5e03\u6295\u7968, id={}, operator={}", (Object)id, (Object)userId);
        return this.communityService.updateVoteState(id, userId, Integer.valueOf(2)) ? R.ok() : R.fail((String)"\u53d1\u5e03\u5931\u8d25");
    }

    @PostMapping(value={"/{id}/end"})
    @SaCheckPermission(value={"community:vote:edit"})
    @Operation(summary="\u7ed3\u675f\u6295\u7968", description="\u7ed3\u675f\u6295\u7968")
    @Log(title="\u793e\u533a\u6295\u7968", businessType=BusinessType.UPDATE)
    public R<?> end(@PathVariable Long id) {
        String userId = this.currentUserId();
        log.info("[Admin-Vote] \u7ed3\u675f\u6295\u7968, id={}, operator={}", (Object)id, (Object)userId);
        return this.communityService.updateVoteState(id, userId, Integer.valueOf(4)) ? R.ok() : R.fail((String)"\u7ed3\u675f\u5931\u8d25");
    }

    @PostMapping(value={"/updateState"})
    @SaCheckPermission(value={"community:vote:edit"})
    @Operation(summary="\u66f4\u65b0\u6295\u7968\u72b6\u6001", description="\u66f4\u65b0\u6295\u7968\u72b6\u6001")
    @Log(title="\u793e\u533a\u6295\u7968", businessType=BusinessType.UPDATE)
    public R<?> updateState(@RequestBody Map<String, Object> dto) {
        Long id = dto.get("id") instanceof Number ? ((Number)dto.get("id")).longValue() : Long.parseLong(dto.get("id").toString());
        Integer state = dto.get("state") instanceof Number ? ((Number)dto.get("state")).intValue() : Integer.parseInt(dto.get("state").toString());
        String userId = this.currentUserId();
        log.info("[Admin-Vote] \u66f4\u65b0\u6295\u7968\u72b6\u6001, id={}, state={}, operator={}", new Object[]{id, state, userId});
        return this.communityService.updateVoteState(id, userId, state) ? R.ok() : R.fail((String)"\u66f4\u65b0\u5931\u8d25");
    }

    @GetMapping(value={"/{id}/statistics"})
    @SaCheckPermission(value={"community:vote:query"})
    @Operation(summary="\u83b7\u53d6\u6295\u7968\u7edf\u8ba1", description="\u83b7\u53d6\u6295\u7968\u7edf\u8ba1\u6570\u636e")
    public R<?> statistics(@PathVariable Long id) {
        log.info("[Admin-Vote] \u83b7\u53d6\u6295\u7968\u7edf\u8ba1, id={}", (Object)id);
        return R.ok((Object)this.communityService.getVoteStatistics(id));
    }

    @GetMapping(value={"/{id}/participants"})
    @SaCheckPermission(value={"community:vote:query"})
    @Operation(summary="\u83b7\u53d6\u6295\u7968\u53c2\u4e0e\u540d\u5355", description="\u83b7\u53d6\u6295\u7968\u53c2\u4e0e\u4eba\u5458\u5217\u8868")
    public R<?> participants(@PathVariable Long id) {
        log.info("[Admin-Vote] \u83b7\u53d6\u6295\u7968\u53c2\u4e0e\u540d\u5355, id={}", (Object)id);
        return R.ok((Object)this.communityService.getVoteParticipants(id, 1, 20));
    }

    @GetMapping(value={"/statistics"})
    @SaCheckPermission(value={"community:vote:list"})
    @Operation(summary="\u83b7\u53d6\u6295\u7968\u7edf\u8ba1\u6982\u89c8", description="\u83b7\u53d6\u6295\u7968\u7edf\u8ba1\u6982\u89c8")
    public R<?> statisticsOverview() {
        log.info("[Admin-Vote] \u83b7\u53d6\u6295\u7968\u7edf\u8ba1\u6982\u89c8");
        return R.ok((Object)this.communityService.getVoteStatisticsOverview());
    }

    private String currentUserId() {
        try {
            return String.valueOf(LoginHelper.getUserId());
        }
        catch (Exception e) {
            throw new IllegalStateException("\u672a\u83b7\u53d6\u5230\u767b\u5f55\u7ba1\u7406\u5458\u4fe1\u606f\uff0c\u8bf7\u5148\u767b\u5f55", e);
        }
    }

    private String currentUserName() {
        try {
            return LoginHelper.getUsername();
        }
        catch (Exception e) {
            throw new IllegalStateException("\u672a\u83b7\u53d6\u5230\u767b\u5f55\u7ba1\u7406\u5458\u4fe1\u606f\uff0c\u8bf7\u5148\u767b\u5f55", e);
        }
    }

    private String currentUserPhoto() {
        return null;
    }

    @Generated
    public CommunityVoteAdminController(CommunityService communityService, CommunityIdempotentService idempotentService) {
        this.communityService = communityService;
        this.idempotentService = idempotentService;
    }
}

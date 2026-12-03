/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  io.github.resilience4j.ratelimiter.annotation.RateLimiter
 *  jakarta.validation.Valid
 *  lombok.Generated
 *  org.flowengine.common.satoken.utils.LoginHelper
 *  org.flowengine.common.core.domain.R
 *  org.flowengine.community.application.community.service.CommunityService
 *  org.slf4j.Logger
 *  org.slf4j.LoggerFactory
 *  org.springframework.web.bind.annotation.GetMapping
 *  org.springframework.web.bind.annotation.PathVariable
 *  org.springframework.web.bind.annotation.PostMapping
 *  org.springframework.web.bind.annotation.RequestBody
 *  org.springframework.web.bind.annotation.RequestMapping
 *  org.springframework.web.bind.annotation.RequestParam
 *  org.springframework.web.bind.annotation.RestController
 */
package org.flowengine.community.web.community;

import io.github.resilience4j.ratelimiter.annotation.RateLimiter;
import jakarta.validation.Valid;
import lombok.Generated;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.core.domain.R;
import org.flowengine.community.application.community.dto.VoteCreateDTO;
import org.flowengine.community.application.community.dto.VoteSubmitDTO;
import org.flowengine.community.application.community.service.CommunityService;
import org.flowengine.community.config.CommunityIdempotentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import cn.dev33.satoken.annotation.SaCheckLogin;

@RestController
@RequestMapping(value={"/fe/community-c/vote"})
@SaCheckLogin
public class CommunityVoteController {
    @Generated
    private static final Logger log = LoggerFactory.getLogger(CommunityVoteController.class);
    private final CommunityService communityService;
    private final CommunityIdempotentService idempotentService;

    @GetMapping(value={"/list"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> list(@RequestParam(required=false) String keyword, @RequestParam(required=false) Integer state, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        log.info("[Vote] \u67e5\u8be2\u6295\u7968\u5217\u8868, keyword={}, state={}, pageNo={}, pageSize={}", new Object[]{keyword, state, pageNo, pageSize});
        return R.ok((Object)this.communityService.findVotePage(keyword, state, pageNo, pageSize));
    }

    @GetMapping(value={"/detail/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> detail(@PathVariable Long id) {
        log.info("[Vote] \u83b7\u53d6\u6295\u7968\u8be6\u60c5, id={}", (Object)id);
        return R.ok((Object)this.communityService.getVoteDetail(id));
    }

    @PostMapping(value={"/create"})
    @RateLimiter(name="communityArticleCreateLimiter")
    public R<?> create(@Valid @RequestBody VoteCreateDTO dto) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        log.info("[Vote] \u521b\u5efa\u6295\u7968, userId={}, title={}", (Object)userId, (Object)dto.getTitle());
        return R.ok((Object)this.communityService.createVote(dto, userId, userName, this.currentUserPhoto()));
    }

    @PostMapping(value={"/update"})
    @RateLimiter(name="communityArticleCreateLimiter")
    public R<?> update(@Valid @RequestBody VoteCreateDTO dto) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        log.info("[Vote] \u66f4\u65b0\u6295\u7968, userId={}, voteId={}", (Object)userId, (Object)dto.getId());
        return R.ok((Object)this.communityService.updateVote(dto, userId, userName));
    }

    @PostMapping(value={"/submit"})
    @RateLimiter(name="communityVoteLimiter")
    public R<?> submit(@Valid @RequestBody VoteSubmitDTO dto) {
        String userId = LoginHelper.getUserId().toString();
        String userName = LoginHelper.getUsername();
        Long voteId = dto.getVoteId();
        log.info("[Vote] \u63d0\u4ea4\u6295\u7968, voteId={}, userId={}", (Object)voteId, (Object)userId);
        String idempotentKey = "vote:submit:" + voteId + ":" + userId;
        if (!this.idempotentService.validateAndConsumeToken(idempotentKey)) {
            log.warn("[Vote] \u6295\u7968\u91cd\u590d\u63d0\u4ea4, voteId={}, userId={}", (Object)voteId, (Object)userId);
            return R.fail((String)"\u8bf7\u52ff\u91cd\u590d\u63d0\u4ea4\u6295\u7968");
        }
        boolean success = this.communityService.submitVote(dto, userId, userName);
        return success ? R.ok() : R.fail((String)"\u6295\u7968\u5931\u8d25\uff0c\u8bf7\u7a0d\u540e\u91cd\u8bd5");
    }

    @PostMapping(value={"/delete/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> delete(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Vote] \u5220\u9664\u6295\u7968, id={}, userId={}", (Object)id, (Object)userId);
        boolean success = this.communityService.deleteVote(id, userId);
        return success ? R.ok() : R.fail((String)"\u5220\u9664\u5931\u8d25\uff0c\u60a8\u53ef\u80fd\u6ca1\u6709\u6743\u9650");
    }

    @PostMapping(value={"/publish/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> publish(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Vote] \u53d1\u5e03\u6295\u7968, id={}, userId={}", (Object)id, (Object)userId);
        boolean success = this.communityService.updateVoteState(id, userId, Integer.valueOf(2));
        return success ? R.ok() : R.fail((String)"\u53d1\u5e03\u5931\u8d25");
    }

    @PostMapping(value={"/end/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> end(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Vote] \u7ed3\u675f\u6295\u7968, id={}, userId={}", (Object)id, (Object)userId);
        boolean success = this.communityService.updateVoteState(id, userId, Integer.valueOf(4));
        return success ? R.ok() : R.fail((String)"\u7ed3\u675f\u5931\u8d25");
    }

    @PostMapping(value={"/updateState"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> updateState(@RequestBody VoteSubmitStateDTO dto) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Vote] \u66f4\u65b0\u6295\u7968\u72b6\u6001, id={}, state={}, userId={}", new Object[]{dto.getId(), dto.getState(), userId});
        boolean success = this.communityService.updateVoteState(dto.getId(), userId, dto.getState());
        return success ? R.ok() : R.fail((String)"\u66f4\u65b0\u72b6\u6001\u5931\u8d25");
    }

    @GetMapping(value={"/edit/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> edit(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Vote] \u7f16\u8f91\u6295\u7968\u83b7\u53d6\u6570\u636e, id={}, userId={}", (Object)id, (Object)userId);
        return R.ok((Object)this.communityService.getVoteDetailForEdit(id, userId));
    }

    @GetMapping(value={"/statistics/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> statistics(@PathVariable Long id) {
        log.info("[Vote] \u83b7\u53d6\u6295\u7968\u7edf\u8ba1, id={}", (Object)id);
        return R.ok((Object)this.communityService.getVoteStatistics(id));
    }

    @GetMapping(value={"/userVoteSummary/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> userVoteSummary(@PathVariable Long id) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Vote] \u83b7\u53d6\u7528\u6237\u6295\u7968\u7ed3\u679c, id={}, userId={}", (Object)id, (Object)userId);
        return R.ok((Object)this.communityService.getUserVoteSummary(id, userId));
    }

    @GetMapping(value={"/homeTotalNum"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> homeTotalNum() {
        log.info("[Vote] \u83b7\u53d6\u9996\u9875\u7edf\u8ba1\u6570\u91cf");
        String userId = LoginHelper.getUserId() != null ? LoginHelper.getUserId().toString() : null;
        return R.ok((Object)this.communityService.getVoteHomeTotalNum(userId));
    }

    @GetMapping(value={"/myParticipate"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> myParticipate(@RequestParam(required=false) String keyword, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Vote] \u83b7\u53d6\u6211\u53c2\u4e0e\u7684\u6295\u7968, userId={}, keyword={}", (Object)userId, (Object)keyword);
        return R.ok((Object)this.communityService.getMyParticipateVote(userId, keyword, pageNo, pageSize));
    }

    @GetMapping(value={"/myAlreadyParticipate"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> myAlreadyParticipate(@RequestParam(required=false) String keyword, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Vote] \u83b7\u53d6\u6211\u5df2\u53c2\u4e0e\u7684\u6295\u7968, userId={}", (Object)userId);
        return R.ok((Object)this.communityService.getMyAlreadyParticipateVote(userId, keyword, pageNo, pageSize));
    }

    @GetMapping(value={"/myCreate"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> myCreate(@RequestParam(required=false) String keyword, @RequestParam(defaultValue="1") int pageNo, @RequestParam(defaultValue="20") int pageSize) {
        String userId = LoginHelper.getUserId().toString();
        log.info("[Vote] \u83b7\u53d6\u6211\u53d1\u8d77\u7684\u6295\u7968, userId={}", (Object)userId);
        return R.ok((Object)this.communityService.getMyCreateVote(userId, keyword, pageNo, pageSize));
    }

    @GetMapping(value={"/preview/{id}"})
    @RateLimiter(name="communityCommonLimiter")
    public R<?> preview(@PathVariable Long id) {
        String userId = LoginHelper.getUserId() != null ? LoginHelper.getUserId().toString() : null;
        log.info("[Vote] \u9884\u89c8\u6295\u7968, id={}", (Object)id);
        return R.ok((Object)this.communityService.getVoteDetailForEdit(id, userId));
    }

    private String currentUserPhoto() {
        return null;
    }

    @Generated
    public CommunityVoteController(CommunityService communityService, CommunityIdempotentService idempotentService) {
        this.communityService = communityService;
        this.idempotentService = idempotentService;
    }

    public static class VoteSubmitStateDTO {
        private Long id;
        private Integer state;

        @Generated
        public VoteSubmitStateDTO() {
        }

        @Generated
        public Long getId() {
            return this.id;
        }

        @Generated
        public Integer getState() {
            return this.state;
        }

        @Generated
        public void setId(Long id) {
            this.id = id;
        }

        @Generated
        public void setState(Integer state) {
            this.state = state;
        }

        @Generated
        public boolean equals(Object o) {
            if (o == this) {
                return true;
            }
            if (!(o instanceof VoteSubmitStateDTO)) {
                return false;
            }
            VoteSubmitStateDTO other = (VoteSubmitStateDTO)o;
            if (!other.canEqual(this)) {
                return false;
            }
            Long this$id = this.getId();
            Long other$id = other.getId();
            if (this$id == null ? other$id != null : !((Object)this$id).equals(other$id)) {
                return false;
            }
            Integer this$state = this.getState();
            Integer other$state = other.getState();
            return !(this$state == null ? other$state != null : !((Object)this$state).equals(other$state));
        }

        @Generated
        protected boolean canEqual(Object other) {
            return other instanceof VoteSubmitStateDTO;
        }

        @Generated
        public int hashCode() {
            int PRIME = 59;
            int result = 1;
            Long $id = this.getId();
            result = result * 59 + ($id == null ? 43 : ((Object)$id).hashCode());
            Integer $state = this.getState();
            result = result * 59 + ($state == null ? 43 : ((Object)$state).hashCode());
            return result;
        }

        @Generated
        public String toString() {
            return "CommunityVoteController.VoteSubmitStateDTO(id=" + this.getId() + ", state=" + this.getState() + ")";
        }
    }
}

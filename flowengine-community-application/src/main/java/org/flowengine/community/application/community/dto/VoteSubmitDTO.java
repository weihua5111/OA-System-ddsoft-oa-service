package org.flowengine.community.application.community.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 投票提交DTO
 * <p>
 * 对齐旧后台 saveUserVoteResults(String id, String ids, String results) 参数：
 * - id: 投票选项ID（逗号分隔，旧格式）
 * - ids: 投票选项ID列表
 * - results: 投票结果（逗号分隔的选项索引，旧格式）
 * <p>
 * 新版使用 voteListIds 作为结构化参数，Service 层自动进行 min/max choice 校验
 */
@Schema(description = "投票提交")
public class VoteSubmitDTO {

    /** 投票ID */
    @NotNull(message = "投票ID不能为空")
    @Schema(description = "投票ID")
    private Long voteId;

    /** 选择的投票选项ID列表 */
    @NotNull(message = "投票选项不能为空")
    @Schema(description = "选择的投票选项ID列表")
    private List<Long> voteListIds;

    public VoteSubmitDTO() {
    }

    public Long getVoteId() {
        return voteId;
    }

    public void setVoteId(Long voteId) {
        this.voteId = voteId;
    }

    public List<Long> getVoteListIds() {
        return voteListIds;
    }

    public void setVoteListIds(List<Long> voteListIds) {
        this.voteListIds = voteListIds;
    }
}

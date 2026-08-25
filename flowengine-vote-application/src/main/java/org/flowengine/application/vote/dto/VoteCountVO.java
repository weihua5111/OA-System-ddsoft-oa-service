package org.flowengine.application.vote.dto;

import lombok.Data;

/**
 * 20260417-投票得票数VO
 */
@Data
public class VoteCountVO {

    /** 外部得票数 */
    private Integer yVoteNum;

    /** 内部得票数 */
    private Integer nVoteNum;

    /** 总得票数 */
    private Integer totalVoteNum;
}

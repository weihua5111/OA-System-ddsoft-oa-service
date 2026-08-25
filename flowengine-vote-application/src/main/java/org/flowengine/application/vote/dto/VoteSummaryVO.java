package org.flowengine.application.vote.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/**
 * 20260417-投票汇总VO
 */
@Data
public class VoteSummaryVO {

    /** 每个选项的得票数列表 */
    private List<VoteCountVO> voteNums;

    /** 提交的用户人数 */
    private Integer submitUserNum;

    /** 标题 */
    private String title;

    /** 投票说明 */
    private String explain;

    /** 最后一个用户提交的时间 */
    private String lastSubmitTime;

    /** 最大可投票用户数 */
    private Integer maxUserNum;
}

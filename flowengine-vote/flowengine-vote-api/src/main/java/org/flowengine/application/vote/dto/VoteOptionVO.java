package org.flowengine.application.vote.dto;

import lombok.Data;

import java.util.List;

/**
 * 20260417-投票选项VO
 */
@Data
public class VoteOptionVO {

    /** 主键ID */
    private Long id;

    /** 投票ID */
    private Long parentId;

    /** 选项标题/问题 */
    private String contentTitle;

    /** 选择类型 */
    private String choiceType;

    /** 选择类型名称 */
    private String choiceTypeName;

    /** 多选时最少要选多少个 */
    private Integer minChoiceNum;

    /** 多选时最大可以选多少个 */
    private Integer maxChoiceNum;

    /** 提交状态 */
    private String submitState;

    /** 用户选择的答案 */
    private String answer;

    /** 选项内容列表 */
    private List<String> content;

    /** 该选项的得票数统计 */
    private List<VoteCountVO> voteNums;

    /** 投票人数 */
    private Integer userVotes;
}

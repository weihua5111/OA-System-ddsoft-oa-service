package org.flowengine.application.vote.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260417-投票VO（视图对象）
 */
@Data
public class VoteVO {

    /** 主键ID */
    private Long id;

    /** 投票标题 */
    private String title;

    /** 投票说明 */
    private String explain;

    /** 投票状态 */
    private Integer state;

    /** 状态名称 */
    private String stateName;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 是否所有人都有权限 */
    private Integer authAllUser;

    /** 每日最大可投票次数 */
    private Integer everydayMaxNum;

    /** 创建人ID */
    private String createUser;

    /** 创建人名称 */
    private String createUserName;

    /** 创建人头像 */
    private String createUserPhoto;

    /** 提交状态 */
    private String submitState;

    /** 投票提交后显示的内容 */
    private String showContent;

    /** 关联的活动ID */
    private String activityId;

    /** 背景图片 */
    private String backgroundPhoto;

    /** 总投票人数 */
    private Integer userVotes;

    /** 投票选项列表 */
    private List<VoteOptionVO> voteList;

    /** 有权限访问的用户列表 */
    private List<AuthUserVO> authUserList;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

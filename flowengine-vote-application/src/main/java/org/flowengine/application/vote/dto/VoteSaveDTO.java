package org.flowengine.application.vote.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260417-投票保存请求DTO
 */
@Data
public class VoteSaveDTO {

    /** 主键ID（更新时传入） */
    private Long id;

    /** 投票标题 */
    @NotBlank(message = "投票标题不能为空")
    @Size(max = 200, message = "投票标题长度不能超过200")
    private String title;

    /** 投票说明 */
    @Size(max = 1000, message = "投票说明长度不能超过1000")
    private String explain;

    /** 开始时间 */
    @NotNull(message = "开始时间不能为空")
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 是否所有人都有权限：0-否 1-是 */
    private Integer authAllUser;

    /** 每日最大可投票次数 */
    private Integer everydayMaxNum;

    /** 投票提交后显示的内容 */
    private String showContent;

    /** 关联的活动ID */
    private String activityId;

    /** 背景图片 */
    private String backgroundPhoto;

    /** 有权限访问的用户ID列表 */
    private List<Long> authUserIds;

    /** 投票选项列表 */
    @NotNull(message = "投票选项不能为空")
    private List<VoteOptionDTO> voteList;
}

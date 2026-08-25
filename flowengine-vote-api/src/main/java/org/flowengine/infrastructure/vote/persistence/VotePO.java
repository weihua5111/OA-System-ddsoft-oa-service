package org.flowengine.infrastructure.vote.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 20260417-投票持久化对象
 * 对应数据库表 sys_vote
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_vote")
public class VotePO extends BaseDO {

    private static final long serialVersionUID = 1L;

    /** 主键 */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 投票标题 */
    private String title;

    /** 投票说明 */
    private String explain;

    /** 投票状态：1-未发布 2-已发布 3-已开始 4-已结束 */
    private Integer state;

    /** 开始时间 */
    private LocalDateTime startTime;

    /** 结束时间 */
    private LocalDateTime endTime;

    /** 是否所有人都有权限：0-否 1-是 */
    private Integer authAllUser;

    /** 每日最大可投票次数 */
    private Integer everydayMaxNum;

    /** 创建人ID */
    private String createUser;

    /** 投票提交后显示的内容 */
    private String showContent;

    /** 关联的活动ID */
    private String activityId;

    /** 背景图片 */
    private String backgroundPhoto;

    /** 备注 */
    private String remark;
}

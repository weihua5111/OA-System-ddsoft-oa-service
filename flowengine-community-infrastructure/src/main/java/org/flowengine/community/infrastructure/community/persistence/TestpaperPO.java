package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 试卷主表实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("testpaper")
public class TestpaperPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 试卷标题
     */
    private String title;

    /**
     * 试卷说明
     */
    private String description;

    /**
     * 总分
     */
    private Integer totalScore;

    /**
     * 及格分
     */
    private Integer passScore;

    /**
     * 时间限制(分钟)，0表示不限制
     */
    private Integer timeLimit;

    /**
     * 是否随机题目：0否 1是
     */
    private Integer isShuffle;

    /**
     * 是否显示答案：0否 1是
     */
    private Integer showAnswer;

    /**
     * 试卷状态：1未发布 2已发布 3已开始 4已结束
     */
    private Integer state;

    /**
     * 是否所有人可参与：0否 1是
     */
    private Integer authAllUser;

    /**
     * 指定可参与用户ID列表，JSON格式
     */
    private String authUserIds;

    /**
     * 答案显示方式：0提交后立刻显示 1考试结束后显示
     */
    private Integer answerShowMode;

    /**
     * 是否可见排名：0不可以 1可以
     */
    private Integer seeAllScore;

    /**
     * 背景图URL
     */
    private String backgroundPhoto;

    /**
     * 提醒方式：1系统消息 2IM消息
     */
    private String remindMode;

    /**
     * 提前提醒分钟数
     */
    private Integer remindTime;

    /**
     * 分数等级JSON字符串
     */
    private String scoreGrade;

    /**
     * 已提交人数
     */
    private Integer submitCount;
}

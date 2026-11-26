package org.flowengine.answer.application.dto;

import lombok.Data;

import java.util.List;

/**
 * 问题列表/详情基类 VO。
 * 20261126-chenweihua：ID 一律 String（write-numbers-as-strings 下 Long 也会序列化为字符串，
 * VO 直接 String 最稳）；计数数值 int（null 归 0）；时间 String（yyyy-MM-dd HH:mm:ss）。
 * 字段与 Task 13 前端 types 逐字对齐。
 */
@Data
public class QuestionVO {

    private String id;

    private String title;

    private String categoryId;

    private String categoryName;

    private String authorId;

    private String authorName;

    /** open/resolved/closed */
    private String status;

    private int viewCount;

    private int answerCount;

    private int likeCount;

    private int collectCount;

    private int bountyPoints;

    /** none/active/settled/refunded */
    private String bountyStatus;

    /** yyyy-MM-dd HH:mm:ss，可空 */
    private String bountyDeadline;

    private String acceptedAnswerId;

    /** 置顶标记 char(1)：0 否 / 1 是 */
    private String isTop;

    private List<String> tags;

    private Boolean isLiked;

    private Boolean isCollected;

    /** yyyy-MM-dd HH:mm:ss */
    private String createTime;
}

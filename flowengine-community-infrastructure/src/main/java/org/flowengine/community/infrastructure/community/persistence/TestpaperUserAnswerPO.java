package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 试卷用户答案表实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("testpaper_user_answer")
public class TestpaperUserAnswerPO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 试卷ID
     */
    private String testpaperId;

    /**
     * 题目ID
     */
    private String questionId;

    /**
     * 用户ID
     */
    private String userId;

    /**
     * 用户名称
     */
    private String userName;

    /**
     * 用户答案
     */
    private String userAnswer;

    /**
     * 是否正确：0错误 1正确
     */
    private String isCorrect;

    /**
     * 本题得分
     */
    private Integer score;

    /**
     * 用户本试卷总分
     */
    private Integer totalScore;

    /**
     * 答题时间
     */
    private LocalDateTime answerDate;

    /**
     * 提交时间
     */
    private LocalDateTime submitTime;
}

package org.flowengine.community.infrastructure.community.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 试卷模板PO
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("qs_testpaper_template")
public class TestpaperTemplatePO extends CommunityBasePO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableField("name")
    private String name;

    @TableField("code")
    private String code;

    @TableField("type")
    private Integer type;

    @TableField("description")
    private String description;

    @TableField("total_score")
    private Integer totalScore;

    @TableField("pass_score")
    private Integer passScore;

    @TableField("time_limit")
    private Integer timeLimit;

    @TableField("question_structure")
    private String questionStructure;

    @TableField("status")
    private Integer status;

    @TableField("is_shuffle")
    private Integer isShuffle;

    @TableField("show_answer")
    private Integer showAnswer;

    @TableField("publish_time")
    private LocalDateTime publishTime;
}

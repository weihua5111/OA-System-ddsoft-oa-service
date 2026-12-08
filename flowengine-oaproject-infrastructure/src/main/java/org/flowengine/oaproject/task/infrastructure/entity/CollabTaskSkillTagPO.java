package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskSkillTag;

/**
 * 技能标签持久化实体（collab_task_skill_tag，B-P3-03）
 *
 * <p>同一张表承载两种维度：user_id 为用户技能；task_id 为任务技能要求。
 *
 */
@Data
@TableName("collab_task_skill_tag")
public class CollabTaskSkillTagPO implements CollabTaskSkillTag, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 用户技能（用户维度） */
    private Long userId;

    /** 任务技能要求（任务维度） */
    private Long taskId;

    /** 技能标签 */
    private String tag;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}
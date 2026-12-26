package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** 协同任务主表映射，供统一任务查询、拆分草稿与验收迁移。 */
@Data
@TableName("collab_task")
public class CollabTask implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String taskNo;
    private String title;
    private String description;
    private String type;
    private String category;
    private Integer status;
    private Integer priority;
    private Long parentId;
    private Long rootId;
    private Integer level;
    private Long ownerId;
    private Long creatorId;
    private Long deptId;
    private Long projectId;
    private LocalDateTime planStart;
    private LocalDateTime planEnd;
    private LocalDateTime dueDate;
    private LocalDateTime completeTime;
    private Integer progress;
    private String acceptanceCriteria;
    private String tags;
    private Integer version;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String tenantId;
    private String source;
    private Long sourceId;
    private String bizType;
    private Long bizId;
    private String pmStatus;
    private String pmStatusCategory;
}

package org.flowengine.oaproject.task.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务持久化实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_task")
public class OaTaskPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String taskNo;
    private String title;
    private String comment;
    private String memo;
    private Integer status;
    private String statusName;
    private Integer priority;
    private String emergenry;
    private String emergenryName;
    private String type;
    private String typeName;
    private Integer workHour;
    private LocalDateTime startDate;
    private LocalDateTime deadline;
    private String color;
    private String label;
    private Integer commentType;
    private Integer isTask;
    private String readFlag;
    private Long executorId;
    private String executorName;
    private String executorPhoto;
    private Long operatorId;
    private String operatorName;
    private Long parentId;
    private Long projectId;
    private String projectName;
    private Long projectStageId;
    private String projectStageName;
    private Long nodeId;
    private String nodeName;
    private String contentUrl;
    private String appContentUrl;
    private LocalDateTime finishDate;
    private Long finishUserId;
    private String finishUserName;
    private Integer progress;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private Long tenantId;
}
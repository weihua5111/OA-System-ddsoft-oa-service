package org.flowengine.admin.domain.model.oa.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA里程碑实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("fe_oa_project_milestone")
public class FeOaMilestoneEntity implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    private String projectId;
    private String name;
    private String description;
    private LocalDateTime deadline;
    private LocalDateTime finishDate;
    private Integer status;
    private Long leaderId;
    private String leaderName;
    private String leaderPhoto;
    private Integer taskCount;
    private Integer completedTaskCount;
    private Integer progress;
    private Integer sort;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private String delFlag;
    private String remark;
}

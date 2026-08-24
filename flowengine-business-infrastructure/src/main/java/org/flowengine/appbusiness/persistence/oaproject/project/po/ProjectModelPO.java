package org.flowengine.appbusiness.persistence.oaproject.project.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * OA项目模板实体
 * 
 * @author 陈伟华
 * @since 2026-03-30
 */
@Data
@EqualsAndHashCode(callSuper = false)
@TableName("fe_oa_project_model")
public class ProjectModelPO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long createDept;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /**
     * 删除标志（0-正常，1-删除）
     */
    private String delFlag;

    /**
     * 模板名称
     */
    private String modelName;

    /**
     * 模板描述
     */
    private String modelDesc;

    /**
     * 模板类型
     */
    private String modelType;

    /**
     * 封面图
     */
    private String coverImage;

    /**
     * 使用次数
     */
    private Integer useCount;

    /**
     * 是否公开(0否/1是)
     */
    private String isPublic;

    /**
     * 模板明细列表(非数据库字段)
     */
    @TableField(exist = false)
    private List<ProjectModelDetailPO> detailList;
}

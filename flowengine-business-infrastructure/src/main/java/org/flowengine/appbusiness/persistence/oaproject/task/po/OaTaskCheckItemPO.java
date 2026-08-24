package org.flowengine.appbusiness.persistence.oaproject.task.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OA任务检查清单持久化实体
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("oa_task_check_list")
public class OaTaskCheckItemPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private Long createBy;
    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private Long updateBy;
    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 检查项ID */
    private Long id;

    /** 任务ID */
    private Long taskId;

    /** 检查项内容 */
    private String content;

    /** 是否完成: 0否 1是 */
    private Integer isChecked;

    /** 排序 */
    private Integer sort;

    /** 检查时间 */
    private LocalDateTime checkDate;

    /** 检查用户ID */
    private Long checkUserId;

    /** 检查用户名称 */
    private String checkUserName;

    /** 租户ID */
    private Long tenantId;

    /** 备注 */
    private String remark;

    /** 删除标志 */
    @TableLogic
    private String delFlag;
}

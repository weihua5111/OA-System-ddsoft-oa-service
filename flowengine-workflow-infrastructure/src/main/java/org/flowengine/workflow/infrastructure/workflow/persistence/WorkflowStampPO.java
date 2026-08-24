package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 印章持久化对象 - 对应 fe_workflow_stamp 表
 */
@Data
@TableName("fe_workflow_stamp")
public class WorkflowStampPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户ID */
    private Long userId;

    /** 印章名称 */
    private String stampName;

    /** 印章图片路径 */
    private String stampPath;

    /** 印章类型: PERSONAL-个人, COMPANY-公司 */
    private String stampType;

    /** 是否默认: 0-否, 1-是 */
    private Boolean isDefault;

    /** 宽度 */
    private Integer width;

    /** 高度 */
    private Integer height;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;
}

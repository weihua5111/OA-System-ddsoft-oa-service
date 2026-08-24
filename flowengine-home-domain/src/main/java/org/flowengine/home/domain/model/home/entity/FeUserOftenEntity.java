package org.flowengine.home.domain.model.home.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-用户常用联系人实体
 */
@Data
@TableName("fe_user_often")
public class FeUserOftenEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 用户ID */
    private String userId;

    /** 常用联系人ID */
    private String oftenUserId;

    /** 常用联系人名称 */
    private String oftenUserName;

    /** 使用次数 */
    private Integer useCount;

    /** 最后使用时间 */
    private LocalDateTime lastUseTime;

    /** 创建人 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志 */
    @TableLogic
    private String delFlag;

    /** 租户编码 */
    private String tenantCode;
}

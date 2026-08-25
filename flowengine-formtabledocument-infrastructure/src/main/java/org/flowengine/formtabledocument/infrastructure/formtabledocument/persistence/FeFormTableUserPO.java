package org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.time.LocalDateTime;

/**
 * 20260329-陈伟华-表格用户权限PO实体
 */
@Data
@TableName("fe_form_table_user")
public class FeFormTableUserPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 文档ID */
    private Long docId;

    /** 用户ID */
    private String userId;

    /** 编辑权限(1有权限0无权限) */
    private String editPermission;

    /** 只读权限(1有权限0无权限) */
    private String readPermission;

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

    /** 用户名称(非数据库字段) */
    @TableField(exist = false)
    private String userName;
}

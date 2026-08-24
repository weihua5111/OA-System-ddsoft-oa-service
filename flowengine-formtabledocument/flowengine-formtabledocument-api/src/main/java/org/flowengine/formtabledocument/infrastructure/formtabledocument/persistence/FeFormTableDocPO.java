package org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.io.Serial;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 20260329-陈伟华-表格文档PO实体
 */
@Data
@TableName("fe_form_table_doc")
public class FeFormTableDocPO {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 文档名称 */
    private String docName;

    /** 文档类型 */
    private String docType;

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

    /** 关联的用户权限列表(非数据库字段) */
    @TableField(exist = false)
    private List<FeFormTableUserPO> userPermissions;

    /** 创建者名称(非数据库字段) */
    @TableField(exist = false)
    private String createUserName;

    /** 更新者名称(非数据库字段) */
    @TableField(exist = false)
    private String updateUserName;

    /** 编辑用户ID列表(非数据库字段) */
    @TableField(exist = false)
    private List<String> editUserIds;

    /** 只读用户ID列表(非数据库字段) */
    @TableField(exist = false)
    private List<String> readUserIds;

    /** 编辑用户名称列表(非数据库字段) */
    @TableField(exist = false)
    private List<String> editUserNames;

    /** 只读用户名称列表(非数据库字段) */
    @TableField(exist = false)
    private List<String> readUserNames;
}

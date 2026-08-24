package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-表格使用权限 PO
 */
@Data
@TableName("form_table_design_user")
public class FormTableDesignUserPO {

    /** 主键ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 表单ID */
    private Integer formId;

    /** 用户ID */
    private String userId;

    /** 创建者 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 删除标志 */
    private Integer delFlag;
}

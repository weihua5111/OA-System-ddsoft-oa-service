package org.flowengine.crm.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * CRM 邮件模板持久化对象（fe_crm_email_template）。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_email_template", autoResultMap = true)
public class FeCrmEmailTemplatePO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String templateTitle;

    private String templateContent;

    private Long categoryId;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    private Long updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
}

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
 * CRM 模板分类持久化对象（fe_crm_template_category）。
 *
 * <p>规范 R1/R2：表映射注解只允许出现在基础设施侧，领域实体保持纯 JavaBean。
 */
@Data
@Accessors(chain = true)
@TableName(value = "fe_crm_template_category", autoResultMap = true)
public class FeCrmTemplateCategoryPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String categoryName;

    private String categoryType;

    private String enabled;

    private String remark;

    private Integer sortOrder;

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

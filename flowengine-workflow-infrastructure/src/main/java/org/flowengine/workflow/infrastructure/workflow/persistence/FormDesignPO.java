package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 表单设计持久化对象 - 对应 fe_wf_form_design 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_form_design")
public class FormDesignPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 表单名称 */
    private String name;

    /** 表单编码 */
    private String code;

    /** 表单版本号 */
    private Integer version;

    /** 表单JSON配置 */
    private String json;

    /** 表单状态: 0-草稿, 1-已部署 */
    private Integer status;

    /** 表单描述 */
    private String description;

    /** 租户ID */
    private Long tenantId;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 备注 */
    private String remark;
}

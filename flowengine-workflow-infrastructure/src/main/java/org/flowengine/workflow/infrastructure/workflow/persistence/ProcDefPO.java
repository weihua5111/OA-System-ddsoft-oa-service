package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 流程定义持久化对象 - 对应 fe_wf_proc_def 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_proc_def")
public class ProcDefPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义Key */
    private String procDefKey;

    /** 流程定义名称 */
    private String procDefName;

    /** 流程定义版本 */
    private Integer version;

    /** 流程分类ID */
    private String categoryId;

    /** 流程分类名称 */
    private String categoryName;

    /** 流程描述 */
    private String description;

    /** 流程状态: 0-草稿, 1-已发布, 2-禁用 */
    private Integer status;

    /** BPMN流程JSON */
    private String modelEditorJson;

    /** 流程SVG图形 */
    private String modelSvgXml;

    /** 表单配置JSON */
    private String formJson;

    /** 表单类型: custom-自定义表单, flowable-Flowable表单 */
    private String formType;

    /** 是否支持外部调用: Y-是, N-否 */
    private String externalUse;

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

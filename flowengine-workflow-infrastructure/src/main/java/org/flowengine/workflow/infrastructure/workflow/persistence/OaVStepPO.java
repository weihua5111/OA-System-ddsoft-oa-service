package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * OA虚拟步骤配置持久化对象
 * 用于存储虚拟步骤配置信息
 */
@Data
@TableName("fe_wf_oa_vstep")
public class OaVStepPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 模型ID - DB 列名为 modelid */
    @TableField("modelid")
    private String modelid;

    /** 步骤ID - DB 列名为 stepid */
    @TableField("stepid")
    private String stepid;

    /** 虚拟步骤ID - DB 列名为 vstepid */
    @TableField("vstepid")
    private Integer vstepid;

    /** 虚拟步骤名称 - DB 列名为 vstepname */
    @TableField("vstepname")
    private String vstepname;

    /** 类型: normal-普通, condition-条件, end-结束 */
    private String type;

    /** 条件表达式 - DB 列名为 condition_expr */
    @TableField("condition_expr")
    private String conditionExpr;

    /** 分配类型: user-指定用户, role-指定角色, dept-指定部门 - DB 列名为 assign_type */
    @TableField("assign_type")
    private String assignType;

    /** 分配值 - DB 列名为 assign_value */
    @TableField("assign_value")
    private String assignValue;

    /** 步骤配置JSON */
    private String stepConfig;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}

package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 流程按钮配置持久化对象 - 对应 fe_wf_button_config 表
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_button_config")
public class FlowButtonConfigPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 主键ID - 雪花算法生成
     */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /**
     * 按钮ID - 雪花算法生成
     */
    @TableField("button_id")
    private Long buttonId;

    /**
     * 流程定义ID
     */
    @TableField("definition_id")
    private String definitionId;

    /**
     * 步骤ID - 关联步骤定义
     */
    @TableField("step_id")
    private Long stepId;

    /**
     * 流程实例ID - 运行时关联
     */
    @TableField("proc_id")
    private String procId;

    /**
     * 按钮类型: SYSTEM-系统按钮, CUSTOM-自定义按钮
     */
    @TableField("button_type")
    private String buttonType;

    /**
     * 按钮编码
     */
    @TableField("button_code")
    private String buttonCode;

    /**
     * 按钮名称
     */
    @TableField("button_name")
    private String buttonName;

    /**
     * 按钮图标
     */
    @TableField("button_icon")
    private String buttonIcon;

    /**
     * 按钮颜色
     */
    @TableField("button_color")
    private String buttonColor;

    /**
     * 按钮动作: NONE-无, SUBMIT-提交, APPROVE-核准, REJECT-驳回, TRANSFER-转交, DELEGATE-委托, ADD_SIGN-加签
     */
    @TableField("button_action")
    private String buttonAction;

    /**
     * 动作参数JSON
     */
    @TableField("action_params")
    private String actionParams;

    /**
     * 是否可见: 0-不可见, 1-可见
     */
    @TableField("is_visible")
    private Integer isVisible;

    /**
     * 是否启用: 0-禁用, 1-启用
     */
    @TableField("is_enabled")
    private Integer isEnabled;

    /**
     * 排序号
     */
    @TableField("sort_order")
    private Integer sortOrder;

    /**
     * 创建人
     */
    @TableField("create_by")
    private String createBy;

    /**
     * 创建时间
     */
    @TableField("create_time")
    private LocalDateTime createTime;

    /**
     * 更新人
     */
    @TableField("update_by")
    private String updateBy;

    /**
     * 更新时间
     */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /**
     * 删除标志: 0-未删除, 1-已删除
     */
    @TableLogic
    @TableField("del_flag")
    private Integer delFlag;

    /**
     * 备注
     */
    @TableField("remark")
    private String remark;

    /**
     * 按钮配置JSON - 扩展配置存储
     */
    @TableField("config")
    private String config;
}

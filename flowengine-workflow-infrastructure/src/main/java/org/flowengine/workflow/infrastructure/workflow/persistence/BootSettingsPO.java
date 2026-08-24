package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 引导配置持久化对象 - 与旧系统 trunk 100%对齐
 * 对应 fe_wf_guide_config 表
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
@TableName("fe_wf_guide_config")
public class BootSettingsPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义ID */
    @TableField("definition_id")
    private String definitionId;

    /** 关联的步骤ID */
    @TableField("step_id")
    private Long stepId;

    /** 流程实例ID(运行时使用) */
    @TableField("proc_id")
    private String procId;

    /** 引导类型: TOOLTIP-提示, STEP-步骤引导, MODAL-弹窗 */
    @TableField("guide_type")
    private String guideType;

    /** 引导标题 */
    @TableField("title")
    private String title;

    /** 引导内容 */
    @TableField("content")
    private String content;

    /** 引导顺序 */
    @TableField("guide_order")
    private Integer guideOrder;

    /** 附件URL */
    @TableField("attachment_url")
    private String attachmentUrl;

    /** 触发条件(JSON) */
    @TableField("trigger_condition")
    private String triggerCondition;

    /** 引导配置(JSON) */
    @TableField("guide_config")
    private String guideConfig;

    /** 是否启用: 0-禁用, 1-启用 */
    @TableField("is_enabled")
    private Integer isEnabled;

    /** 创建人 */
    @TableField("create_by")
    private String createBy;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新人 */
    @TableField("update_by")
    private String updateBy;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /** 删除标志: 0-未删除, 1-已删除 */
    @TableField("del_flag")
    private Integer delFlag;

    /** 备注 */
    @TableField("remark")
    private String remark;

    // ========== 与旧系统 trunk 100%对齐的字段 ==========

    /** 引导新建状态: 0-关闭, 1-开启 */
    @TableField("boot_create_status")
    private String bootCreateStatus;

    /** 传统新建状态: 0-关闭, 1-开启 */
    @TableField("tradition_create_status")
    private String traditionCreateStatus;

    /** 引导新建文案 */
    @TableField("boot_create_value")
    private String bootCreateValue;

    /** 传统新建文案 */
    @TableField("tradition_create_value")
    private String traditionCreateValue;

    /** 样式选择: 1/2/3 */
    @TableField("css")
    private String css;

    /** Tab样式: 1-横, 2-竖 */
    @TableField("tab_css")
    private String tabCss;

    /** 背景图片 */
    @TableField("background_picture")
    private String backgroundPicture;

    /** 头部设置(JSON字符串) */
    @TableField("head_setting")
    private String headSetting;

    /** Tab设置(JSON字符串) */
    @TableField("tab_setting")
    private String tabSetting;

    /** 右区设置(JSON字符串) */
    @TableField("right_setting")
    private String rightSetting;
}

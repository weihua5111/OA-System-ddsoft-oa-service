package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 20260402-应用持久化对象
 * 对应表: fe_app
 * 迁移自 jeespring-formdesign/FormApplication.java
 *
 * @author 陈伟华
 */
@Data
@TableName("fe_app")
public class AppPO implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 应用ID
     * 注意：数据库列为 bigint，使用 Long 类型可让 MyBatis-Plus 生成的
     * insert / updateById 的 id 参数以 bigint 绑定，避免 Postgres 报
     * “operator does not exist: bigint = character varying”
     */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 唯一标识 */
    @TableField("uuid")
    private String uuid;

    /** 应用名称 */
    @TableField("app_name")
    private String appName;

    /** 应用简介 */
    @TableField("app_noun")
    private String appNoun;

    /** 来源 */
    @TableField("source")
    private String source;

    /** 链接类型 */
    @TableField("link_type")
    private String linkType;

    /** 链接路径 */
    @TableField("link_url")
    private String linkUrl;

    /** 打开方式 */
    @TableField("open_mode")
    private String openMode;

    /** 表单ID */
    @TableField("table_form_id")
    private String tableFormId;

    /** 数据选择器ID */
    @TableField("data_selector_id")
    private String dataSelectorId;

    /** 业务流程ID */
    @TableField("bus_flow_id")
    private String busFlowId;

    /** 业务流程步骤ID */
    @TableField("bus_flow_step_id")
    private String busFlowStepId;

    /** Web图标 */
    @TableField("web_icon")
    private String webIcon;

    /** App图标 */
    @TableField("app_icon")
    private String appIcon;

    /** 应用分类ID */
    @TableField("app_group")
    private String appGroup;

    /** 角标路径 */
    @TableField("subscript_url")
    private String subscriptUrl;

    /** App显示状态 */
    @TableField("app_show_status")
    private Integer appShowStatus;

    /** 排序号 */
    @TableField("sort_no")
    private Integer sortNo;

    /** 菜单ID */
    @TableField("menu_id")
    private String menuId;

    /** 流程模型ID */
    @TableField("model_id")
    private String modelId;

    /** 流程打开方式 */
    @TableField("oa_open_type")
    private String oaOpenType;

    /** 应用说明 */
    @TableField("app_description")
    private String appDescription;

    /** 价格 */
    @TableField("price")
    private BigDecimal price;

    /** 是否试用 */
    @TableField("is_trial")
    private Integer isTrial;

    /** 试用天数 */
    @TableField("trial_day")
    private Integer trialDay;

    /** 试用版本 */
    @TableField("trial_vesion")
    private String trialVesion;

    /** 电脑截图 */
    @TableField("computer_icon")
    private String computerIcon;

    /** 手机截图 */
    @TableField("phone_icon")
    private String phoneIcon;

    /** 平板截图 */
    @TableField("table_icon")
    private String tableIcon;

    /** 弹窗高度 */
    @TableField("pop_up_height")
    private String popUpHeight;

    /** 弹窗宽度 */
    @TableField("pop_up_width")
    private String popUpWidth;

    /** 创建者 */
    @TableField("create_by")
    private String createBy;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField("update_by")
    private String updateBy;

    /** 更新时间 */
    @TableField("update_time")
    private LocalDateTime updateTime;

    /**
     * 删除标志：0正常/1删除
     * 注意：数据库列类型为 varchar，逻辑删除条件由手写 SQL(del_flag = '0') 控制，
     * 不使用 @TableLogic 自动拼接（避免 Postgres 出现 character varying = integer 类型不匹配）
     */
    @TableField("del_flag")
    private String delFlag;

    /** 备注 */
    @TableField("remark")
    private String remark;

    /** 角标数（非数据库字段） */
    @TableField(exist = false)
    private Integer num;
}

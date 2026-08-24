package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 流程定义持久化对象 - 对应 oa_procinfo 表
 */
@Data
@TableName("fe_wf_proc_info")
public class ProcInfoPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 流程定义ID */
    private String procId;

    /** 流程键 */
    @TableField("key")
    private String procKey;

    /** 版本号 */
    private Integer version;

    /**
     * 业务版本号：与 fe_wf_model.proc_version 同源；保留与 Flowable 引擎的同步映射。
     * 启动时强一致：fe_wf_proc_info.version = fe_wf_model.proc_version = act_re_procdef.version_。
     */
    @TableField("proc_version")
    private Integer procVersion;

    /** 流程名称 */
    private String name;

    /** 流程分类ID */
    private Long cateid;

    /** 模型ID */
    private String modelid;

    /** 部署ID */
    private String deployid;

    /** 启动步骤ID */
    private String stepid;

    /** 启动表单ID */
    private String formid;

    /** 表单版本 */
    private String frmver;

    /** 创建人 */
    private String creator;

    /** 创建时间 */
    @TableField("create_time")
    private LocalDateTime creatime;

    /** 流程描述 */
    private String description;

    /** 最新状态: 0-不是, 1-是 */
    private Integer latest;

    /** 状态: 0-禁用, 1-启用 */
    private Integer status;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /** 启动流程APP按钮: 0-false, 1-true */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer startFlowAppButton;

    /** 本流程不在公共待办已办抄送中显示: 0-不显示, 1-显示 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private Integer isDisplay;

    /** 常规按钮 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String flowAppButton;

    /** 自定义按钮 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String customButton;

    /** 头部位置 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String headPosition;

    /** 页面上下间距 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String upAndDownSpacing;

    /** 圆角度 */
    @com.baomidou.mybatisplus.annotation.TableField(exist = false)
    private String originalAngle;
}

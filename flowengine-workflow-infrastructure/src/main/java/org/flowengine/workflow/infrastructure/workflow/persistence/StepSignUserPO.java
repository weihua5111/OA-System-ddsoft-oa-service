package org.flowengine.workflow.infrastructure.workflow.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import java.time.LocalDateTime;

/**
 * 步骤会签人员持久化对象 - 对应 fe_wf_step_sign_user 表
 */
@Data
@TableName("fe_wf_step_sign_user")
public class StepSignUserPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 主键ID */
    private String stepSignUserId;

    /**
     * 20260801-修复：fe_wf_step_sign_user.step_sign_user_id 是 NOT NULL，
     * 但"指定人员"等流程代码忘 setStepSignUserId 会触发 PG 唯一性+NOT NULL 错。
     * 这里手动重写 setter：调用方没传时自动生成 UUID。
     * @Data Lombok 不会重写已有 setter，因此本方法可生效。
     */
    public void setStepSignUserId(String stepSignUserId) {
        this.stepSignUserId = (stepSignUserId == null || stepSignUserId.isEmpty())
                ? java.util.UUID.randomUUID().toString().replace("-", "")
                : stepSignUserId;
    }

    public String getStepSignUserId() {
        return this.stepSignUserId;
    }

    /** 实例ID */
    private String instId;

    /**
     * 流程Key。20261127-chenweihua 纠正：查库确认 fe_wf_step_sign_user 实有 proc_key 列，
     * 原注释「表中无此列」系误报。exist=false 仅让 MyBatis-Plus 自动 CRUD 跳过该列
     * （写入链路不维护它），自定义 @Select 仍正常查询并映射该列，两者不冲突。
     */
    @TableField(exist = false)
    private String procKey;

    /** 步骤ID */
    private String stepId;

    /** 办理人ID */
    private String userId;

    /** 办理人类型: 1-主办人, 2-经办人 */
    private Integer userType;

    /** 排序号 */
    private Integer sortNo;

    /** 办理状态: 0-未办理, 1-已办理 */
    private Integer dealStatus;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 查看时间 */
    private LocalDateTime readTime;

    /** 办理时间 */
    private LocalDateTime dealTime;

    /** 显示状态: 0-不显示, 1-显示 */
    private Integer showStatus;

    /** 跳过状态: 0-否, 1-是 */
    private Integer jumpStatus;

    /** 临时经办人状态: 0-否, 1-是 */
    private Integer tempStatus;

    /** 转交状态: 0-否, 1-是 */
    private Integer transferStatus;

    /** 任务ID */
    private String taskId;

    /** 催办次数 */
    private Integer urgeNum;

    /** 删除标志: 0-正常, 1-已删除 */
    private Integer delFlag;

    /**
     * 业务版本号（20260729-版本化部署）：step_sign_user 创建时所属 fe_wf_model.proc_version。
     * 用于把待办锁到启动时的版本，避免新部署版本污染老实例的待办处理。
     */
    @TableField("proc_version")
    private Integer procVersion;

    /**
     * 模型ID（20260729-版本化部署）：step_sign_user 创建时所属 fe_wf_model.id。
     * 冗余存储，便于按 model.id 反查对应版本的 step_setting 配置。
     */
    @TableField("model_id")
    private String modelId;

    // ==================== 兼容oa-jees…系统的getter方法 ====================

    /** 兼容oa-jees…系统 getOpinion() */
    public String getOpinion() {
        return null;
    }

    /** 兼容oa-jees…系统 getTaskName() */
    public String getTaskName() {
        return null;
    }

    /** 兼容oa-jees…系统 getDealResult() */
    public String getDealResult() {
        return null;
    }

    /** 兼容oa-jees…系统 getInstid() */
    public String getInstid() {
        return this.instId;
    }

    /** 兼容oa-jees…系统 setInstid() */
    public void setInstid(String instid) {
        this.instId = instid;
    }

    /** 兼容oa-jees…系统 getStepid() */
    public String getStepid() {
        return this.stepId;
    }

    /** 兼容oa-jees…系统 setStepid() */
    public void setStepid(String stepid) {
        this.stepId = stepid;
    }

    /** Getter for stepId (used by services) */
    public String getStepId() {
        return this.stepId;
    }
}

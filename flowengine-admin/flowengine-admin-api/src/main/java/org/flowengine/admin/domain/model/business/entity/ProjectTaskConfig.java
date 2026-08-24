package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - 项目任务配置实体
 * 参照若依 CreateTask和CreateProject实现
 *
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_project_task_config")
public class ProjectTaskConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 配置类型 ====================
    /** 配置类型：task-任务配置，project-项目配置 */
    private String configType;

    /** 配置名称 */
    private String configName;

    // ==================== 任务配置 ====================
    /** 优先级 */
    private Integer priority;

    /** 相关项目开启 */
    private Integer relatedProjectsEnabled;

    /** 项目目标开启 */
    private Integer targetEnabled;

    /** 相关阶段开启 */
    private Integer stageEnabled;

    /** 子任务开启 */
    private Integer subtaskEnabled;

    /** 父任务开启 */
    private Integer parentTaskEnabled;

    /** 开启评论开启 */
    private Integer commentEnabled;

    /** 相关数据开启 */
    private Integer dataEnabled;

    /** 任务类型开启 */
    private Integer taskTypeEnabled;

    /** 重要程度开启 */
    private Integer degreeEnabled;

    /** 开启目标开启 */
    private Integer openTargetEnabled;

    /** 完成操作人开启 */
    private Integer operatorEnabled;

    /** 工时开启 */
    private Integer manHourEnabled;

    /** OKR目标开启 */
    private Integer orkTargetEnabled;

    /** 抄送开启 */
    private Integer ccEnabled;

    /** 清单开启 */
    private Integer inventoryEnabled;

    /** 手写开启 */
    private Integer handwriteEnabled;

    /** 备注开启 */
    private Integer remarksEnabled;

    /** 定期任务开启 */
    private Integer termTaskEnabled;

    /** 标签开启 */
    private Integer tagEnabled;

    // ==================== 项目配置 ====================
    /** 项目优先级 */
    private Integer projectPriority;

    /** 相关项目开启 */
    private Integer projectRelatedEnabled;

    /** 项目目标开启 */
    private Integer projectTargetEnabled;

    /** 相关阶段开启 */
    private Integer projectStageEnabled;

    /** 子项目开启 */
    private Integer subProjectEnabled;

    /** 父项目开启 */
    private Integer parentProjectEnabled;

    /** 开启评论开启 */
    private Integer projectCommentEnabled;

    /** 相关数据开启 */
    private Integer projectDataEnabled;

    /** 项目类型开启 */
    private Integer projectTypeEnabled;

    /** 重要程度开启 */
    private Integer projectDegreeEnabled;

    /** 开启目标开启 */
    private Integer projectOpenTargetEnabled;

    /** 监督人开启 */
    private Integer supervisorEnabled;

    /** 工时开启 */
    private Integer projectManHourEnabled;

    /** 对应客户开启 */
    private Integer clientEnabled;

    /** 客户类型开启 */
    private Integer clientTypeEnabled;

    /** 标签开启 */
    private Integer projectTagEnabled;

    /** OKR目标开启 */
    private Integer projectOrkTargetEnabled;

    // ==================== 权限配置 ====================
    /** 关联部门ID(JSON数组) */
    private String deptIds;

    /** 关联用户ID(JSON数组) */
    private String userIds;

    /** 关联角色ID(JSON数组) */
    private String roleIds;

    // ==================== 通用字段 ====================
    /** 排序 */
    private Integer sort;

    /** 备注 */
    private String remark;

    /** 租户ID */
    private Long tenantId;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志：0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // ==================== 显式 setter 方法（JDK 25 兼容性）====================
    public void setEnabled(String enabled) {
        // ProjectTaskConfig 不直接有 enabled 字段，需要时可通过其他方式处理
        // 这里提供兼容方法以满足某些框架期望
    }

    // ==================== 常量定义 ====================
    public static final String CONFIG_TYPE_TASK = "task";
    public static final String CONFIG_TYPE_PROJECT = "project";

    public static final Integer PRIORITY_LOW = 1;
    public static final Integer PRIORITY_NORMAL = 2;
    public static final Integer PRIORITY_HIGH = 3;
    public static final Integer PRIORITY_URGENT = 4;
}


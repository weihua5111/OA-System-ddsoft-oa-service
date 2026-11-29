package org.flowengine.okr.infrastructure.integration.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 项目表只读投影（pm_project）。
 *
 * <p>20261128-chenweihua：旧项目表 fe_oa_project 已随旧项目管理模块下线，
 * OKR 的「关联项目」改读新 PM 模块的 pm_project，仍然只读、不经 Controller。
 *
 * <p><b>为什么只读</b>：OKR 只需项目名称/编号/进度/状态做展示，不写项目。
 * 「只读」在这里是约定而非技术限制，因此把 PO 放在 integration 包并命名为 Read 语义，
 * 保证评审时能一眼看出它不该被写路径使用。
 *
 * <p><b>列映射说明</b>：pm_project 的列名与旧表不同，这里显式用 @TableField 对齐：
 * projectNo → project_code、projectName → name、startDate → planned_start、
 * endDate → planned_end、budget → budget_total；manager_id 在 pm_project 是 bigint，
 * 故 managerId 直接用 Long（旧表是 varchar，历史上才会出现字符串解析逻辑）。
 */
@Data
@Accessors(chain = true)
@TableName("pm_project")
public class OaProjectReadPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 项目编号，对应 pm_project.project_code */
    @TableField("project_code")
    private String projectNo;

    /** 项目名称，对应 pm_project.name */
    @TableField("name")
    private String projectName;

    /** 项目进度 0-100，只读展示，绝不参与 KR 评分 */
    private Integer progress;

    /** 项目状态：draft / pending_review / reviewing / approved / rejected / active / archived / cancelled */
    private String status;

    /** 负责人 id，pm_project.manager_id 是 bigint */
    private Long managerId;

    /** 计划开始日期，对应 pm_project.planned_start */
    @TableField("planned_start")
    private LocalDate startDate;

    /** 计划结束日期，对应 pm_project.planned_end */
    @TableField("planned_end")
    private LocalDate endDate;

    /** 预算总额，对应 pm_project.budget_total */
    @TableField("budget_total")
    private BigDecimal budget;

    /** 供选择器「无关键词时返回最新若干条」排序用 */
    private LocalDateTime createTime;

    /** 逻辑删除标记：'0' 未删 / '2' 已删 */
    private String delFlag;
}

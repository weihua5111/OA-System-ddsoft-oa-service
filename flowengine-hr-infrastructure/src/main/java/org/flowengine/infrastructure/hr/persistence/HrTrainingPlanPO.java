package org.flowengine.infrastructure.hr.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 培训计划持久化对象（表 hr_training_plan）。
 *
 * <p>规范 R1/R2（ADR-0006）：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 JavaBean。
 * 列集与剥离前域实体逐字一致：仅 @TableName + @TableId(ASSIGN_ID)，无 fill/@TableLogic/@Version，
 * 逻辑删与乐观锁由仓储实现显式处理。
 */
@Data
@Accessors(chain = true)
@TableName("hr_training_plan")
public class HrTrainingPlanPO {

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 计划名称（契约 name） */
    private String name;

    /** 计划年度（契约 year；year 非保留字照 B0 先例保留原名） */
    private Integer year;

    /** 课程 hr_course.id 数组 JSON 文本（契约 courseIds），整块读写；报名课程须在清单内由应用层校验 */
    private String courseIds;

    /** 培训预算（元，契约 budget） */
    private BigDecimal budget;

    /** 适用部门 sys_dept.dept_id 数组 JSON 文本（契约 scopeDeptIds），整块读写 */
    private String scopeDeptIds;

    /** 状态机（契约逐字）：draft 草稿 / active 进行中 / closed 已关闭 */
    private String status;

    /** 审批流程实例 id（契约 processInstanceId；审批预留，对接 Flowable 前恒空，DTO 空串与 null 应用层互映射） */
    private String processInstanceId;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    private String delFlag;

    /** 租户 id */
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}

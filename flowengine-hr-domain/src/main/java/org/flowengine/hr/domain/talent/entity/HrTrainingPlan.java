package org.flowengine.hr.domain.talent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 培训计划（表 hr_training_plan，V20261117_11）。
 * 20261117-chenweihua：年度×课程清单×预算×部门范围；active 才可报名、报名课程须在 course_ids
 * 清单内均由应用层保证；状态机 draft/active/closed；审批预留对接 Flowable；
 * year 为 PG 非保留字照 B0 先例保留原名。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_training_plan")
public class HrTrainingPlan implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 计划名称（契约 name） */
    private String name;

    /** 计划年度（契约 year；year 非保留字照 B0 先例保留原名） */
    private Integer year;

    /** 课程 hr_course.id 数组 JSON 文本（契约 courseIds），整块读写；报名课程须在清单内由应用层校验 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String courseIds;

    /** 培训预算（元，契约 budget） */
    private BigDecimal budget;

    /** 适用部门 sys_dept.dept_id 数组 JSON 文本（契约 scopeDeptIds），整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String scopeDeptIds;

    /** 状态机（契约逐字）：draft 草稿 / active 进行中 / closed 已关闭 */
    private String status;

    /** 审批流程实例 id（契约 processInstanceId；审批预留，对接 Flowable 前恒空，DTO 空串与 null 应用层互映射） */
    private String processInstanceId;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}

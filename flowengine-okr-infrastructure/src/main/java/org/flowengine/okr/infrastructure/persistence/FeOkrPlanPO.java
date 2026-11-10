package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OKR 计划持久化对象（fe_okr_plan）。
 * 开发时间：2026-11-10 作者：chenweihua
 *
 * <p>规范 §5.3：表映射注解只出现在 infrastructure 侧 PO，领域实体保持纯 POJO；
 * 规范 §5.7：主键雪花 ID，条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_okr_plan")
public class FeOkrPlanPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long krId;

    private Long objectiveId;

    private Long cycleId;

    private String title;

    /**
     * 计划说明 / 起止日：这三列都是「用户能主动清空」的可空列，
     * 故显式声明 updateStrategy=IGNORED（20261110-chenweihua）。
     *
     * <p>全局配置是 insertStrategy/updateStrategy/whereStrategy = NOT_NULL
     * （common-mybatis.yml），意味着 updateById 会**跳过值为 null 的列**。
     * 于是「把说明框删空、把日期清空」再保存时，SQL 里根本没有这一列，
     * 库里旧值原样留着 —— 页面刷新后看着像「没保存成功」，实际是清了个寂寞。
     * IGNORED 让这三列无条件写回（含 NULL）。MyBatis-Plus 3.5.17 里 IGNORED 已废弃，
     * 等价写法是 FieldStrategy.ALWAYS（与 WorkflowModelPO 的既有口径一致）。
     *
     * <p>为什么可以安全地无条件写：本表的 update 一律是
     * 「按 id 查出完整实体 → 改字段 → updateById」，实体里的 null 只可能是
     * 用户真的清空了，不可能是「没加载到」。insert 侧不受影响（列本身可空）。
     */
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String description;

    /** 计划附件 JSON 数组，列名 attach_json（20261110-chenweihua 新增，与目标同构） */
    @TableField("attach_json")
    private String attachJson;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate startDate;

    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalDate endDate;

    private Long ownerId;

    private Long deptId;

    private Integer sortOrder;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

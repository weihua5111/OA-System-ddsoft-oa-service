package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import java.time.LocalDateTime;

/**
 * 20261010-chenweihua
 * OKR 变更留痕持久化对象（fe_okr_change_log）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §5.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 *
 * <p>本表含 jsonb 列，统一由 {@code @TableField(typeHandler = JsonbTypeHandler.class)} 承接。 */
@Data
@Accessors(chain = true)
@TableName("fe_okr_change_log")
public class FeOkrChangeLogPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long cycleId;

    private String targetType;

    private Long targetId;

    private String action;

    private String fieldName;

    /** jsonb 列：必须挂 JsonbTypeHandler，否则 MyBatis 走 setString 写库直接报
        「列的类型为 jsonb，但表达式的类型为 character varying」 */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String beforeValue;

    /** jsonb 列：必须挂 JsonbTypeHandler，否则 MyBatis 走 setString 写库直接报
        「列的类型为 jsonb，但表达式的类型为 character varying」 */
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String afterValue;

    private String changeReason;

    private Long operatorId;

    private String operatorName;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}

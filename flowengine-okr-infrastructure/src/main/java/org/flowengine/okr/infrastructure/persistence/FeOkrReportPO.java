package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * OKR 报告表实体（fe_okr_report）
 * 20261110-chenweihua
 * <p>id 显式标 {@code ASSIGN_ID}：建表脚本里主键是裸 bigint、无自增序列，
 * 漏了注解 MyBatis-Plus 会退化成数据库自增语义，插入直接报 null primary key。
 * <p>公共列（del_flag / tenant_id / version / create_* / update_*）由 DDL 默认值 + 应用层
 * 手工 {@code setDelFlag("0")} 兜住，本模块其它 PO 同样没有 fill 策略与乐观锁注解，保持一致。
 * <p>只有落库字段：领域实体上的 reporterName 是 @Translation 展示字段，这里不能有，
 * 否则 MyBatis-Plus 会把它当成一个不存在的列拼进 SQL。
 */
@Data
@TableName("fe_okr_report")
public class FeOkrReportPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 源类型：objective / key_result */
    private String sourceType;

    private Long sourceId;

    private Long objectiveId;

    private Long cycleId;

    /** 报告类型：day / week / month / review */
    private String reportType;

    private LocalDate periodStart;

    private String keepText;

    private String problemText;

    private String tryText;

    private String unfinishedText;

    private String planText;

    private String confidence;

    /** draft 草稿 / submitted 已提交 */
    private String status;

    private String delFlag;
    private String tenantId;
    private Integer version;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}

package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * OKR 通用关联表实体（fe_okr_relation）
 * 20261110-chenweihua
 * <p>id 显式标 {@code ASSIGN_ID}：建表脚本里主键是裸 bigint、无自增序列，
 * 漏了注解 MyBatis-Plus 会退化成数据库自增语义，插入直接报 null primary key。
 * <p>公共列（del_flag / tenant_id / version / create_* / update_*）由 DDL 默认值 + 应用层
 * 手工 {@code setDelFlag("0")} 兜住，本模块其它 PO 同样没有 fill 策略与乐观锁注解，保持一致。
 */
@Data
@TableName("fe_okr_relation")
public class FeOkrRelationPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 源类型：objective / key_result */
    private String sourceType;

    private Long sourceId;

    /** 目标类型：task / project / schedule / flow_instance / contract / customer / objective / key_result */
    private String targetType;

    private Long targetId;

    private String delFlag;
    private String tenantId;
    private Integer version;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}

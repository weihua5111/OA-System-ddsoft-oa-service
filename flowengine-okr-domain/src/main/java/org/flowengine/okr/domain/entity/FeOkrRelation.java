package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * OKR 通用关联：{@code (sourceType, sourceId) —— (targetType, targetId)} 的多对多关系。
 *
 * <p>为什么要它：老表 {@code fe_okr_task_link} 只有 {@code key_result_id + task_id} 两根定死的列，
 * 关键结果之外的目标、以及项目/日程/流程实例/合同/客户这几类对象都无处安放，
 * 再加列只会把老表变成一张空值稀疏表，故独立建一张类型可扩展的通用关联表。
 *
 * <p>方向语义：source 侧恒为 OKR 对象（objective / key_result），target 侧为被关联的业务对象；
 * 查询只按 source 维度出列表（见 RelationApplicationService#listBySource），
 * 反向查询（按 target 找 source）当前无场景，故未建索引，等有真实需求再补，避免为不存在的查询付写开销。
 *
 * <p>纯 POJO，不带 ORM 注解（本模块规范 §5.1：领域模型不依赖持久层框架），
 * 表映射在 infrastructure 的 FeOkrRelationPO。id 为雪花 ID，序列化成字符串（write-numbers-as-strings），
 * 前端拿到的一直是 string，不存在 JS 精度丢位问题。
 */
@Data
@Accessors(chain = true)
public class FeOkrRelation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 源类型：objective / key_result，取值见 RelationSourceTypeEnum */
    private String sourceType;

    /** 源对象 id（目标 id 或关键结果 id） */
    private Long sourceId;

    /** 目标类型：task / project / schedule / flow_instance / contract / customer / objective / key_result */
    private String targetType;

    /** 目标对象 id，跨域主键，含义由 targetType 决定 */
    private Long targetId;

    private String delFlag;
    private String tenantId;
    private Integer version;
    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
}

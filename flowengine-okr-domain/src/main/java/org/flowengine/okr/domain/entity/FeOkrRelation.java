package org.flowengine.okr.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.okr.domain.enums.RelationSourceTypeEnum;
import org.flowengine.okr.domain.enums.RelationTargetTypeEnum;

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

    // ==================== 领域规则 ====================

    /**
     * 源类型白名单校验，并归一化成枚举里的小写 code。
     * 归一化不是可选：唯一索引建在字符串列上，前端传 "Objective" 与 "objective"
     * 会被索引视为两条不同记录，重复关联就拦不住了。
     */
    public static String requireSourceType(String raw) {
        if (!RelationSourceTypeEnum.contains(raw)) {
            throw new ServiceException("关联源类型不支持：" + raw + "，仅支持 objective(目标) / key_result(关键结果)");
        }
        return RelationSourceTypeEnum.ofCode(raw).getCode();
    }

    /** 目标类型白名单校验 + 归一化，理由同 {@link #requireSourceType}。 */
    public static String requireTargetType(String raw) {
        if (!RelationTargetTypeEnum.contains(raw)) {
            throw new ServiceException("关联目标类型不支持：" + raw
                    + "，仅支持 task / project / schedule / flow_instance / contract / customer / objective / key_result");
        }
        return RelationTargetTypeEnum.ofCode(raw).getCode();
    }

    /** 目标侧是否 OKR 对象（只有这两类才落 OKR 表校验存在性与成环）。 */
    public static boolean isOkrTarget(String targetType) {
        return RelationTargetTypeEnum.OBJECTIVE.getCode().equals(targetType)
                || RelationTargetTypeEnum.KEY_RESULT.getCode().equals(targetType);
    }

    /**
     * 端点完整性：两端 id 必填，且不能自己指向自己。
     * 自关联不拦的话详情页会出现目标挂自己的荒谬条目。
     * 调用前两端类型须已归一化（{@link #requireSourceType} / {@link #requireTargetType}）。
     */
    public void requireEndpoints() {
        if (sourceId == null || targetId == null) {
            throw new ServiceException("关联的源对象与目标对象 id 不能为空");
        }
        if (sourceType.equals(targetType) && sourceId.equals(targetId)) {
            throw new ServiceException("不能与自身建立关联");
        }
    }
}

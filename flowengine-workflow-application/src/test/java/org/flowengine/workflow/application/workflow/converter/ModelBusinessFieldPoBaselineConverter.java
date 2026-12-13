package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.workflow.dto.ModelBusinessFields;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

/**
 * <b>仅测试作用域</b>的「业务表单字段 → WorkflowModelPO」写入映射基线
 * （AD-002 第十六批从 {@link ModelBusinessFieldConverter} 平移下移）。
 * <p>
 * 背景：ModelBusinessFieldConverter 的 PO 版 applyCreateFields/applyUpdateFields 生产零调用
 * （ModelApplicationService 已改用 applyCreateFieldsToDomain/applyUpdateFieldsToDomain），
 * 但 ModelBusinessFieldConverterDomainEquivalenceTest 仍以「MapStruct 生成的 PO 目标写入」
 * 为口径基准做 setter 集差分。为让 application 生产代码断开 infrastructure 依赖，
 * 这两个方法连同 {@code @BeanMapping} 注解逐字迁移到本接口，仅供测试使用。
 * <p>
 * 纪律：注解与签名必须与迁移前逐字一致，否则等价性测试的「旧口径」即被篡改。
 */
@Mapper
public interface ModelBusinessFieldPoBaselineConverter {

    ModelBusinessFieldPoBaselineConverter INSTANCE = Mappers.getMapper(ModelBusinessFieldPoBaselineConverter.class);

    /**
     * 创建场景：把业务表单字段写入新建的 PO，源为 null 的字段不覆盖。
     *
     * @param fields 业务表单字段（{@code ModelCreateDTO} 继承自它）
     * @param po     已由调用方填好 modelKey/status/version 的新建 PO
     * @return 同一个 po 实例（MapStruct 对 {@code @MappingTarget} 原地写入）
     */
    @BeanMapping(
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
            unmappedTargetPolicy = ReportingPolicy.IGNORE)
    WorkflowModelPO applyCreateFields(ModelBusinessFields fields, @MappingTarget WorkflowModelPO po);

    /**
     * 更新场景：把业务表单字段无条件写入已有 PO，null 也写（清空生效）。
     *
     * @param fields 业务表单字段（{@code ModelUpdateDTO} 继承自它）
     * @param po     从数据库查出的现有 PO；本方法不碰的字段保持原值
     * @return 同一个 po 实例
     */
    @BeanMapping(
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.SET_TO_NULL,
            unmappedTargetPolicy = ReportingPolicy.IGNORE)
    WorkflowModelPO applyUpdateFields(ModelBusinessFields fields, @MappingTarget WorkflowModelPO po);
}

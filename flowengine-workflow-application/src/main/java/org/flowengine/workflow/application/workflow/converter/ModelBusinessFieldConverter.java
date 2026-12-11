package org.flowengine.workflow.application.workflow.converter;

import org.flowengine.workflow.application.model.dto.FlowModelDTO;
import org.flowengine.workflow.application.workflow.dto.ModelBusinessFields;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;
import org.mapstruct.ReportingPolicy;
import org.mapstruct.factory.Mappers;

/**
 * 流程模型「业务表单字段」的唯一映射入口。
 * <p>
 * <b>包位置说明</b>：本类含 PO 写入方法（applyCreateFields/applyUpdateFields），
 * 按 A0-2 分批开灯纪律放在 {@code workflow.converter}（与 {@link WorkflowPOConverter}
 * 同包，属后续批次整改范围）；{@code model} 包是已点亮的 batch1，不得引入 PO 依赖。
 * <p>
 * <b>解决的问题</b>：业务表单字段原先在 create / update / 回显三条路径上
 * 各手写一遍字段搬运清单。新增字段漏改某条路径 → 静默少存 / 不回显，
 * 编译与测试全部通过，只有线上数据丢失才能发现。
 * <p>
 * <b>本转换器如何让漂移不可能发生</b>：
 * <ol>
 *   <li>字段清单只有一处：{@link ModelBusinessFields}。create 与 update 都从它映射，
 *       两个 DTO 不可能各自少一个字段。</li>
 *   <li>写入与回显都是 MapStruct 按字段名自动生成，不存在手写搬运行。</li>
 *   <li>{@link #toFlowModelDTO} 使用 {@code unmappedTargetPolicy = ERROR}：
 *       领域模型 {@code WorkflowModel} 一旦新增字段而 {@link FlowModelDTO} 没同步暴露，
 *       <b>直接编译失败</b>，必须显式 ignore 或补上映射，绝不会静默漏掉。</li>
 * </ol>
 * <p>
 * <b>null 语义（关键）</b>：
 * <ul>
 *   <li>创建 {@link #applyCreateFields}：IGNORE。目标 PO 是新建对象，
 *       modelKey / status / version 等由调用方先行设置，不能被 null 冲掉。</li>
 *   <li>更新 {@link #applyUpdateFields}：SET_TO_NULL。业务弹窗是「全量提交」语义，
 *       用户清空定价/试用天数/分类标签后必须真的落库为 NULL；
 *       旧实现是 {@code if (dto.getX() != null)} 跳过，导致清空无效、旧值残留。</li>
 * </ul>
 * 两个方法都只映射 {@link ModelBusinessFields} 里的字段，
 * modelKey / modelEditorJson / formJson / formType 没有来源，MapStruct 不会生成赋值语句，
 * 因此业务弹窗保存不会误伤 BPMN XML 与表单配置。
 *
 */
@Mapper(componentModel = "spring")
public interface ModelBusinessFieldConverter {

    ModelBusinessFieldConverter INSTANCE = Mappers.getMapper(ModelBusinessFieldConverter.class);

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

    // ==================== AD-002 第八批端口化：领域模型目标版本 ====================
    // 与上方 PO 版本共用同一字段清单（ModelBusinessFields）与同一 null 策略；
    // domain WorkflowModel 的业务字段与 PO 同名同型，MapStruct 按名生成等价赋值。
    // 生成代码 setter 集差分由 ModelBusinessFieldConverterDomainEquivalenceTest 钉死。

    /**
     * 创建场景（领域目标）：把业务表单字段写入新建的领域模型，源为 null 的字段不覆盖。
     *
     * @param fields 业务表单字段（{@code ModelCreateDTO} 继承自它）
     * @param model  已由调用方填好 modelKey/status/version 的新建领域模型
     * @return 同一个 model 实例（MapStruct 对 {@code @MappingTarget} 原地写入）
     */
    @BeanMapping(
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
            unmappedTargetPolicy = ReportingPolicy.IGNORE)
    WorkflowModel applyCreateFieldsToDomain(ModelBusinessFields fields, @MappingTarget WorkflowModel model);

    /**
     * 更新场景（领域目标）：把业务表单字段无条件写入已有领域模型，null 也写（清空生效）。
     *
     * @param fields 业务表单字段（{@code ModelUpdateDTO} 继承自它）
     * @param model  从数据库查出的现有领域模型；本方法不碰的字段保持原值
     * @return 同一个 model 实例
     */
    @BeanMapping(
            nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.SET_TO_NULL,
            unmappedTargetPolicy = ReportingPolicy.IGNORE)
    WorkflowModel applyUpdateFieldsToDomain(ModelBusinessFields fields, @MappingTarget WorkflowModel model);

    /**
     * 回显场景：领域模型 → 前端详情 DTO。
     * <p>
     * {@code unmappedTargetPolicy = ERROR} 是本类的核心约束：
     * 领域模型新增字段时必须在此显式决策（映射或 ignore），否则编译报错。
     * <p>
     * 下列字段需要显式声明，原因写在各自注解上：
     * <ul>
     *   <li>{@code id}：领域是 Long，DTO 是 String，避免 JS 精度丢失。</li>
     *   <li>{@code name} / {@code key}：DTO 用 name / key，领域用 modelName / modelKey。</li>
     *   <li>{@code xml} / {@code svgXml}：DTO 命名与领域不同。</li>
     *   <li>{@code lastUpdateTime}：DTO 里有两个时间字段，需要区分 updateTime / lastUpdateTime。</li>
     *   <li>{@code createBy} / {@code updateBy}：领域是 SaToken 字符串，DTO 是 Long。</li>
     *   <li>{@code categoryName} / {@code deploymentId} / {@code createByName}：领域模型上没有，
     *       由各自的 Service 在业务层补齐（分类名/createBy 名称需要查库）。</li>
     * </ul>
     *
     * @param model 领域模型
     * @return 前端详情 DTO
     */
    @BeanMapping(unmappedTargetPolicy = ReportingPolicy.ERROR)
    @Mapping(target = "id", expression = "java(String.valueOf(model.getId()))")
    @Mapping(target = "name", source = "modelName")
    @Mapping(target = "key", source = "modelKey")
    @Mapping(target = "xml", source = "bpmnXml")
    @Mapping(target = "svgXml", source = "modelSvgXml")
    @Mapping(target = "lastUpdateTime", source = "updateTime")
    @Mapping(target = "createBy", expression = "java(parseSaTokenUserId(model.getCreateBy()))")
    @Mapping(target = "updateBy", expression = "java(parseSaTokenUserId(model.getUpdateBy()))")
    @Mapping(target = "categoryName", ignore = true)
    @Mapping(target = "deploymentId", ignore = true)
    @Mapping(target = "createByName", ignore = true)
    FlowModelDTO toFlowModelDTO(WorkflowModel model);

    /**
     * 把 SaToken 风格的 userId 字符串（{@code "sys_user:1"} 或 {@code "1"}）解析为 Long。
     * 解析失败（含 null / 空串 / 非数字）返回 null，保证 DTO 不因脏数据炸掉。
     * <p>
     * 与 {@code WorkflowPOConverter#parseSaTokenUserId} 同源，保持全模块一致。
     */
    default Long parseSaTokenUserId(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.trim();
        int colonIdx = v.indexOf(':');
        if (colonIdx >= 0 && colonIdx < v.length() - 1) {
            v = v.substring(colonIdx + 1);
        }
        try {
            return Long.parseLong(v);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}

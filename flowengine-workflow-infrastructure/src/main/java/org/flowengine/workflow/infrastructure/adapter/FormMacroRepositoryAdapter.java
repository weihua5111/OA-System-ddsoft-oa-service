package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.FormMacro;
import org.flowengine.workflow.domain.repository.FormMacroRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.FormMacroMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.FormMacroPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 表单宏仓储适配器实现（DDD Infrastructure 层）
 * 通过 FormMacroMapper 操作 fe_wf_form_macro 表。
 * <p>
 * 20261013-A0-2 架构整改：application 层不再穿透 Mapper/PO。
 * <p>
 * <b>薄委托</b>：本类只做 PO ↔ 领域模型互转，SQL 过滤条件一字不加不减——
 * {@code AND del_flag = 0}、{@code ORDER BY create_time DESC}、软删里的
 * {@code update_time = CURRENT_TIMESTAMP} 全部留在 Mapper 里，
 * 避免同一条过滤口径出现两份实现后各自漂移。
 * <p>
 * {@code configJson} 原样搬运，不在此处做 JSON 解析：解析/序列化是应用层职责，
 * 在适配器里做会改变行为。
 * <p>
 * 刻意不加 {@code @Primary}：本仓存在 CQRS 多实现并存的历史设计，端口注入靠类型消歧，
 * 不在适配器层替上游做选择。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class FormMacroRepositoryAdapter implements FormMacroRepository {

    private final FormMacroMapper formMacroMapper;

    @Override
    public FormMacro save(FormMacro formMacro) {
        FormMacroPO po = convertToPO(formMacro);
        // 20261013-A0-2 自增主键由数据库回填到 po 上，随后转回领域模型带回 id
        formMacroMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public int updateById(FormMacro formMacro) {
        return formMacroMapper.updateById(convertToPO(formMacro));
    }

    @Override
    public Optional<FormMacro> findByMacroId(String macroId) {
        return Optional.ofNullable(convertToDomain(formMacroMapper.selectByMacroId(macroId)));
    }

    @Override
    public List<FormMacro> findActiveList() {
        return convertToDomainList(formMacroMapper.selectActiveList());
    }

    @Override
    public int softDeleteByMacroId(String macroId, String userId) {
        return formMacroMapper.softDeleteByMacroId(macroId, userId);
    }

    /**
     * PO 转领域模型（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private FormMacro convertToDomain(FormMacroPO po) {
        if (po == null) {
            return null;
        }
        return FormMacro.builder()
                .id(po.getId())
                .macroId(po.getMacroId())
                .name(po.getName())
                .type(po.getType())
                .formula(po.getFormula())
                .configJson(po.getConfigJson())
                .previewHtml(po.getPreviewHtml())
                .status(po.getStatus())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .build();
    }

    /**
     * 领域模型转 PO（逐字段手写，不用反射/BeanUtils，避免静默漏字段）
     */
    private FormMacroPO convertToPO(FormMacro formMacro) {
        if (formMacro == null) {
            return null;
        }
        FormMacroPO po = new FormMacroPO();
        po.setId(formMacro.getId());
        po.setMacroId(formMacro.getMacroId());
        po.setName(formMacro.getName());
        po.setType(formMacro.getType());
        po.setFormula(formMacro.getFormula());
        po.setConfigJson(formMacro.getConfigJson());
        po.setPreviewHtml(formMacro.getPreviewHtml());
        po.setStatus(formMacro.getStatus());
        po.setCreateBy(formMacro.getCreateBy());
        po.setCreateTime(formMacro.getCreateTime());
        po.setUpdateBy(formMacro.getUpdateBy());
        po.setUpdateTime(formMacro.getUpdateTime());
        po.setDelFlag(formMacro.getDelFlag());
        return po;
    }

    private List<FormMacro> convertToDomainList(List<FormMacroPO> poList) {
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }
}

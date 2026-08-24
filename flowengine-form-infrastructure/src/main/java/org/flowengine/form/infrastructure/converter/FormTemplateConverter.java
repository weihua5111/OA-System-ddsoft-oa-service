package org.flowengine.form.infrastructure.converter;

import org.flowengine.form.domain.model.aggregate.FormTemplate;
import org.mapstruct.*;

import java.util.List;

/**
 * 表单模板转换器
 * <p>
 * 使用 MapStruct 实现 FormTemplate PO ↔ Domain 双向转换。
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Mapper(componentModel = "spring", unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface FormTemplateConverter {

    FormTemplate toDomain(org.flowengine.form.infrastructure.persistence.po.FormTemplatePO po);

    org.flowengine.form.infrastructure.persistence.po.FormTemplatePO toPO(FormTemplate domain);

    List<FormTemplate> toDomainList(List<org.flowengine.form.infrastructure.persistence.po.FormTemplatePO> poList);

    List<org.flowengine.form.infrastructure.persistence.po.FormTemplatePO> toPOList(List<FormTemplate> domainList);
}

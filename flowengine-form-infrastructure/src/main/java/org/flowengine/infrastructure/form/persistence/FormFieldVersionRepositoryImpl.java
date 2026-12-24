package org.flowengine.infrastructure.form.persistence;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.form.aggregate.FormFieldVersion;
import org.flowengine.domain.model.form.repository.FormFieldVersionRepository;
import org.flowengine.infrastructure.form.mapper.FormFieldVersionMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 表单字段版本仓储实现 - FormFieldVersion操作
 * 按领域对象拆分，单一职责
 *
 */
@Repository
@RequiredArgsConstructor
public class FormFieldVersionRepositoryImpl implements FormFieldVersionRepository {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormFieldVersionRepositoryImpl.class);

    private final FormFieldVersionMapper fieldVersionMapper;

    @Override
    public List<FormFieldVersion> findByFormId(String formId) {
        List<FormFieldVersionPO> list = fieldVersionMapper.selectByFormId(formId);
        return list.stream().map(this::convertToFieldVersion).toList();
    }

    @Override
    public FormFieldVersion save(FormFieldVersion version) {
        FormFieldVersionPO po = convertToFieldVersionPO(version);
        fieldVersionMapper.insert(po);
        return convertToFieldVersion(po);
    }

    @Override
    public boolean deleteById(String id) {
        return fieldVersionMapper.deleteById(id) > 0;
    }

    @Override
    public int selectMaxVersionNo(String formId, String fieldProp) {
        return fieldVersionMapper.selectMaxVersionNo(formId, fieldProp);
    }

    private FormFieldVersion convertToFieldVersion(FormFieldVersionPO po) {
        if (po == null) return null;
        return FormFieldVersion.builder()
                .id(po.getId())
                .formId(po.getFormId())
                .fieldProp(po.getFieldProp())
                .versionNo(po.getVersionNo())
                .versionName(po.getVersionName())
                .versionDesc(po.getVersionDesc())
                .fieldContent(po.getFieldContent())
                .contentLength(po.getContentLength())
                .createBy(po.getCreateBy())
                .createByName(po.getCreateByName())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag())
                .remark(po.getRemark())
                .build();
    }

    private FormFieldVersionPO convertToFieldVersionPO(FormFieldVersion domain) {
        if (domain == null) return null;
        FormFieldVersionPO po = new FormFieldVersionPO();
        po.setId(domain.getId());
        po.setFormId(domain.getFormId());
        po.setFieldProp(domain.getFieldProp());
        po.setVersionNo(domain.getVersionNo());
        po.setVersionName(domain.getVersionName());
        po.setVersionDesc(domain.getVersionDesc());
        po.setFieldContent(domain.getFieldContent());
        po.setContentLength(domain.getContentLength());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateByName(domain.getCreateByName());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setDelFlag(domain.getDelFlag());
        po.setRemark(domain.getRemark());
        return po;
    }
}

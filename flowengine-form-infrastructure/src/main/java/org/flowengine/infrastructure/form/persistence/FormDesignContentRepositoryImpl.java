package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.form.aggregate.FormDesignContent;
import org.flowengine.domain.model.form.repository.FormDesignContentRepository;
import org.flowengine.infrastructure.form.mapper.FormDesignContentMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 表单设计内容仓储实现 - FormDesignContent操作
 * 按领域对象拆分，单一职责
 *
 */
@Repository
@RequiredArgsConstructor
public class FormDesignContentRepositoryImpl implements FormDesignContentRepository {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDesignContentRepositoryImpl.class);

    private final FormDesignContentMapper contentMapper;

    @Override
    public Optional<FormDesignContent> findByFormId(Integer formId) {
        FormDesignContentPO po = contentMapper.selectLatestByFormId(formId);
        return Optional.ofNullable(convertToContent(po));
    }

    @Override
    public Optional<FormDesignContent> findByFormIdAndVersion(Integer formId, Integer version) {
        FormDesignContentPO po = contentMapper.selectByFormIdAndVersion(formId, version);
        return Optional.ofNullable(convertToContent(po));
    }

    @Override
    public List<org.flowengine.domain.model.form.aggregate.FormDesignContent> findByFormIdWithPage(Integer formId, int offset, int limit) {
        return contentMapper.selectByFormIdWithPage(formId, offset, limit)
                .stream()
                .map(this::convertToContent)
                .toList();
    }

    @Override
    public FormDesignContent save(FormDesignContent content) {
        FormDesignContentPO po = convertToContentPO(content);
        contentMapper.insert(po);
        return convertToContent(po);
    }

    @Override
    public boolean deleteByVersion(Integer version) {
        return contentMapper.deleteById(version) > 0;
    }

    @Override
    public boolean deleteByFormIdAndVersion(Integer formId, Integer version) {
        // 使用 MyBatis-Plus 的条件构造器按 formId + formVersion 删除
        LambdaQueryWrapper<FormDesignContentPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(FormDesignContentPO::getFormId, formId);
        wrapper.eq(FormDesignContentPO::getFormVersion, version);
        return contentMapper.delete(wrapper) > 0;
    }

    @Override
    public int countByFormIdAndVersion(Integer formId, Integer version) {
        return contentMapper.countByFormIdAndVersion(formId, version);
    }

    @Override
    public int countByFormId(Integer formId) {
        return contentMapper.countByFormId(formId);
    }

    @Override
    public boolean deleteByFormId(Integer formId) {
        return contentMapper.deleteByFormId(formId) > 0;
    }

    @Override
    public int selectMaxVersionByFormId(Integer formId) {
        return contentMapper.selectMaxVersionByFormId(formId);
    }

    private FormDesignContent convertToContent(FormDesignContentPO po) {
        if (po == null) return null;
        return FormDesignContent.builder()
                .formId(po.getFormId())
                .formVersion(po.getFormVersion())
                .formContent(po.getFormContent())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .remark(po.getRemark())
                .build();
    }

    private FormDesignContentPO convertToContentPO(FormDesignContent domain) {
        if (domain == null) return null;
        FormDesignContentPO po = new FormDesignContentPO();
        po.setFormId(domain.getFormId());
        po.setFormVersion(domain.getFormVersion());
        po.setFormContent(domain.getFormContent());
        po.setCreateBy(domain.getCreateBy());
        po.setCreateTime(domain.getCreateTime());
        po.setUpdateBy(domain.getUpdateBy());
        po.setUpdateTime(domain.getUpdateTime());
        po.setRemark(domain.getRemark());
        return po;
    }
}

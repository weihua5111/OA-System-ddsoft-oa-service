package org.flowengine.form.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.form.domain.model.aggregate.FormTemplate;
import org.flowengine.form.domain.repository.FormTemplateRepository;
import org.flowengine.form.infrastructure.mapper.FormTemplateMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 表单模板仓储实现
 * <p>
 * DDD Infrastructure 层，实现领域层 FormTemplate 聚合根的持久化逻辑。
 * 委托 MyBatis Mapper 操作 fe_form_template 表。
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class FormTemplateRepositoryImpl implements FormTemplateRepository {

    private final FormTemplateMapper mapper;

    @Override
    public Optional<FormTemplate> findById(String id) {
        return Optional.ofNullable(mapper.selectById(id));
    }

    @Override
    public Optional<FormTemplate> findByName(String name) {
        return Optional.ofNullable(mapper.selectByName(name));
    }

    @Override
    public List<FormTemplate> findByCategoryId(String categoryId) {
        return mapper.selectByCategoryId(categoryId);
    }

    @Override
    public List<FormTemplate> findAll() {
        return mapper.selectAll();
    }

    @Override
    public FormTemplate save(FormTemplate template) {
        mapper.insert(template);
        return template;
    }

    @Override
    public FormTemplate update(FormTemplate template) {
        mapper.updateById(template);
        return template;
    }

    @Override
    public void deleteById(String id) {
        mapper.deleteById(id);
    }

    @Override
    public long count() {
        return mapper.countAll();
    }
}

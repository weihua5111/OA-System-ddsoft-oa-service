package org.flowengine.form.infrastructure.repository.formmarket;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.aggregate.FormTemplate;
import org.flowengine.form.domain.repository.formmarket.FormTemplateStorePort;
import org.flowengine.form.infrastructure.mapper.FormTemplateMapper;
import org.springframework.stereotype.Repository;

import java.io.Serializable;
import java.util.List;

/**
 * 表单模板持久化适配器。
 *
 * <p>保留 MyBatis 细节，向应用层只暴露 domain 端口。</p>
 */
@Repository
@RequiredArgsConstructor
public class FormTemplateStorePortImpl implements FormTemplateStorePort {

    private final FormTemplateMapper mapper;

    @Override
    public FormTemplate selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    public int insert(FormTemplate entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(FormTemplate entity) {
        return mapper.updateById(entity);
    }

    @Override
    public int delete(Wrapper<FormTemplate> wrapper) {
        return mapper.delete(wrapper);
    }

    @Override
    public FormTemplate selectOne(Wrapper<FormTemplate> wrapper) {
        return mapper.selectOne(wrapper);
    }

    @Override
    public List<FormTemplate> selectList(Wrapper<FormTemplate> wrapper) {
        return mapper.selectList(wrapper);
    }

    @Override
    public Page<FormTemplate> selectPage(Page<FormTemplate> page, Wrapper<FormTemplate> wrapper) {
        return mapper.selectPage(page, wrapper);
    }
}

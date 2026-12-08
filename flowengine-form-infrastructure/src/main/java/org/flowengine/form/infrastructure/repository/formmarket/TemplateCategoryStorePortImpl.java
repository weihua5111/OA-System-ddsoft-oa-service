package org.flowengine.form.infrastructure.repository.formmarket;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.aggregate.TemplateCategory;
import org.flowengine.form.domain.repository.formmarket.TemplateCategoryStorePort;
import org.flowengine.form.infrastructure.mapper.TemplateCategoryMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 模板分类持久化适配器。
 *
 * <p>保留 MyBatis 细节，向应用层只暴露 domain 端口。</p>
 */
@Repository
@RequiredArgsConstructor
public class TemplateCategoryStorePortImpl implements TemplateCategoryStorePort {

    private final TemplateCategoryMapper mapper;

    @Override
    public List<TemplateCategory> selectList(Wrapper<TemplateCategory> wrapper) {
        return mapper.selectList(wrapper);
    }
}

package org.flowengine.form.infrastructure.repository.formmarket;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.aggregate.FormTemplateFavorite;
import org.flowengine.form.domain.repository.formmarket.FormTemplateFavoriteStorePort;
import org.flowengine.form.infrastructure.mapper.FormTemplateFavoriteMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 模板收藏持久化适配器。
 *
 * <p>保留 MyBatis 细节，向应用层只暴露 domain 端口。</p>
 */
@Repository
@RequiredArgsConstructor
public class FormTemplateFavoriteStorePortImpl implements FormTemplateFavoriteStorePort {

    private final FormTemplateFavoriteMapper mapper;

    @Override
    public FormTemplateFavorite selectOne(Wrapper<FormTemplateFavorite> wrapper) {
        return mapper.selectOne(wrapper);
    }

    @Override
    public int insert(FormTemplateFavorite entity) {
        return mapper.insert(entity);
    }

    @Override
    public int delete(Wrapper<FormTemplateFavorite> wrapper) {
        return mapper.delete(wrapper);
    }

    @Override
    public List<FormTemplateFavorite> selectList(Wrapper<FormTemplateFavorite> wrapper) {
        return mapper.selectList(wrapper);
    }
}

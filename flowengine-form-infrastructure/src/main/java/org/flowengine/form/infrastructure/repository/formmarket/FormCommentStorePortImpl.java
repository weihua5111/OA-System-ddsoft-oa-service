package org.flowengine.form.infrastructure.repository.formmarket;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.aggregate.FormComment;
import org.flowengine.form.domain.repository.formmarket.FormCommentStorePort;
import org.flowengine.form.infrastructure.mapper.FormCommentMapper;
import org.springframework.stereotype.Repository;

/**
 * 表单评论持久化适配器。
 *
 * <p>保留 MyBatis 细节，向应用层只暴露 domain 端口。</p>
 */
@Repository
@RequiredArgsConstructor
public class FormCommentStorePortImpl implements FormCommentStorePort {

    private final FormCommentMapper mapper;

    @Override
    public Page<FormComment> selectPage(Page<FormComment> page, Wrapper<FormComment> wrapper) {
        return mapper.selectPage(page, wrapper);
    }

    @Override
    public int insert(FormComment entity) {
        return mapper.insert(entity);
    }
}

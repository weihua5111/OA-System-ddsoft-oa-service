package org.flowengine.form.infrastructure.repository.formmarket;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.aggregate.OnlineForm;
import org.flowengine.form.domain.repository.formmarket.OnlineFormStorePort;
import org.flowengine.form.infrastructure.mapper.OnlineFormMapper;
import org.springframework.stereotype.Repository;

import java.io.Serializable;

/**
 * 在线表单持久化适配器。
 *
 * <p>保留 MyBatis 细节，向应用层只暴露 domain 端口。</p>
 */
@Repository
@RequiredArgsConstructor
public class OnlineFormStorePortImpl implements OnlineFormStorePort {

    private final OnlineFormMapper mapper;

    @Override
    public OnlineForm selectById(Serializable id) {
        return mapper.selectById(id);
    }

    @Override
    public int insert(OnlineForm entity) {
        return mapper.insert(entity);
    }

    @Override
    public int updateById(OnlineForm entity) {
        return mapper.updateById(entity);
    }

    @Override
    public Page<OnlineForm> selectPage(Page<OnlineForm> page, Wrapper<OnlineForm> wrapper) {
        return mapper.selectPage(page, wrapper);
    }
}

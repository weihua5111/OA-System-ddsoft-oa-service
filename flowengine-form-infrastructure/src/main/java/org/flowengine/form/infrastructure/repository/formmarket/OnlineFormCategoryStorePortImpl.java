package org.flowengine.form.infrastructure.repository.formmarket;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.form.domain.model.aggregate.OnlineFormCategory;
import org.flowengine.form.domain.repository.formmarket.OnlineFormCategoryStorePort;
import org.flowengine.form.infrastructure.mapper.OnlineFormCategoryMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 在线表单分类持久化适配器。
 *
 * <p>保留 MyBatis 细节，向应用层只暴露 domain 端口。</p>
 */
@Repository
@RequiredArgsConstructor
public class OnlineFormCategoryStorePortImpl implements OnlineFormCategoryStorePort {

    private final OnlineFormCategoryMapper mapper;

    @Override
    public List<OnlineFormCategory> selectList(Wrapper<OnlineFormCategory> wrapper) {
        return mapper.selectList(wrapper);
    }
}

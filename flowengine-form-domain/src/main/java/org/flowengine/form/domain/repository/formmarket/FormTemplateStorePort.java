package org.flowengine.form.domain.repository.formmarket;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.form.domain.model.aggregate.FormTemplate;

import java.io.Serializable;
import java.util.List;

/**
 * 表单模板持久化端口。
 *
 * <p>签名与 BaseMapper 保持一致，使应用层能在不改查询逻辑的前提下
 * 只依赖领域端口；MyBatis 细节留在 infrastructure 适配器内。</p>
 */
public interface FormTemplateStorePort {

    FormTemplate selectById(Serializable id);

    int insert(FormTemplate entity);

    int updateById(FormTemplate entity);

    int delete(Wrapper<FormTemplate> wrapper);

    FormTemplate selectOne(Wrapper<FormTemplate> wrapper);

    List<FormTemplate> selectList(Wrapper<FormTemplate> wrapper);

    Page<FormTemplate> selectPage(Page<FormTemplate> page, Wrapper<FormTemplate> wrapper);
}

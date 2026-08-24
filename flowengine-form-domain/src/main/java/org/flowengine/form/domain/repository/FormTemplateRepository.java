package org.flowengine.form.domain.repository;

import org.flowengine.form.domain.model.aggregate.FormTemplate;

import java.util.List;
import java.util.Optional;

/**
 * 表单模板仓储接口
 * <p>
 * DDD 领域层定义的仓储接口，由基础设施层（Infrastructure）实现。
 *
 * @author 陈伟华
 */
public interface FormTemplateRepository {

    /**
     * 根据ID查询
     */
    Optional<FormTemplate> findById(String id);

    /**
     * 根据名称查询
     */
    Optional<FormTemplate> findByName(String name);

    /**
     * 根据分类ID查询
     */
    List<FormTemplate> findByCategoryId(String categoryId);

    /**
     * 查询所有
     */
    List<FormTemplate> findAll();

    /**
     * 保存（新增或更新）
     */
    FormTemplate save(FormTemplate template);

    /**
     * 更新
     */
    FormTemplate update(FormTemplate template);

    /**
     * 根据ID删除
     */
    void deleteById(String id);

    /**
     * 统计总数
     */
    long count();
}

package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.form.domain.model.aggregate.TemplateCategory;

import java.util.List;

/**
 * 模板分类 Mapper
 *
 * @author 陈伟华
 * @date 2026-04-16
 */
public interface TemplateCategoryMapper extends BaseMapper<TemplateCategory> {

    /**
     * 根据编码查询
     */
    TemplateCategory selectByCode(String code);

    /**
     * 查询所有分类（按排序）
     */
    List<TemplateCategory> selectAllOrderBySort();

    /**
     * 更新分类下的模板数量
     */
    void updateTemplateCount(String id, Integer count);
}

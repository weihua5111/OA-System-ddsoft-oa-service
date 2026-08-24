package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.form.domain.model.aggregate.FormTemplate;

import java.util.List;

/**
 * 表单模板 Mapper
 * <p>
 * MyBatis-Plus BaseMapper，定义表单模板数据访问方法。
 *
 * @author 陈伟华
 * @date 2026-04-09
 */
public interface FormTemplateMapper extends BaseMapper<FormTemplate> {

    /**
     * 根据模板名称查询
     */
    FormTemplate selectByName(@Param("name") String name);

    /**
     * 根据分类ID查询模板列表
     */
    List<FormTemplate> selectByCategoryId(@Param("categoryId") String categoryId);

    /**
     * 查询所有模板
     */
    List<FormTemplate> selectAll();

    /**
     * 统计模板总数
     */
    long countAll();
}

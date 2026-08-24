package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.form.domain.model.aggregate.FormCategory;

import java.util.List;

/**
 * 20260730-陈伟华-表单分类 Mapper
 *
 * @author 陈伟华
 * @date 2026-04-16
 */
@Mapper
public interface FormCategoryMapper extends BaseMapper<FormCategory> {

    /**
     * 根据编码查询
     */
    FormCategory selectByCode(String code);

    /**
     * 查询所有分类（按排序）
     */
    List<FormCategory> selectAllOrderBySort();

    /**
     * 更新分类下的表单数量
     */
    void updateFormCount(Long id, Integer count);
}

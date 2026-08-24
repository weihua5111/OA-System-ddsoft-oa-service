package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.form.domain.model.aggregate.OnlineFormCategory;

import java.util.List;

/**
 * 在线表单分类 Mapper
 *
 * @author 陈伟华
 * @date 2026-04-16
 */
public interface OnlineFormCategoryMapper extends BaseMapper<OnlineFormCategory> {

    /**
     * 根据编码查询
     */
    OnlineFormCategory selectByCode(String code);

    /**
     * 查询所有分类（按排序）
     */
    List<OnlineFormCategory> selectAllOrderBySort();
}

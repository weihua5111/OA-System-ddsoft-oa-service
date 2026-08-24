package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.form.domain.model.aggregate.OnlineForm;

import java.util.List;

/**
 * 在线表单 Mapper
 *
 * @author 陈伟华
 * @date 2026-04-16
 */
public interface OnlineFormMapper extends BaseMapper<OnlineForm> {

    /**
     * 根据名称查询
     */
    OnlineForm selectByName(String name);

    /**
     * 根据分类ID查询表单列表
     */
    List<OnlineForm> selectByCategoryId(String categoryId);

    /**
     * 查询用户创建的表单列表
     */
    List<OnlineForm> selectByCreateBy(String createBy);

    /**
     * 查询已发布的表单列表
     */
    List<OnlineForm> selectPublished();

    /**
     * 统计用户表单数量
     */
    long countByCreateBy(String createBy);
}

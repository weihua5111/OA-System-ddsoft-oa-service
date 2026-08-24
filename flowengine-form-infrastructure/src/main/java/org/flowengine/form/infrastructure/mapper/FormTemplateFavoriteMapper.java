package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.form.domain.model.aggregate.FormTemplateFavorite;

/**
 * 表单模板收藏 Mapper
 *
 * @author 陈伟华
 * @date 2026-04-16
 */
public interface FormTemplateFavoriteMapper extends BaseMapper<FormTemplateFavorite> {

    /**
     * 根据模板ID和用户ID查询收藏记录
     */
    FormTemplateFavorite selectByTemplateIdAndUserId(String templateId, Long userId);

    /**
     * 检查是否已收藏
     */
    boolean existsByTemplateIdAndUserId(String templateId, Long userId);

    /**
     * 根据用户ID查询收藏列表
     */
    java.util.List<FormTemplateFavorite> selectByUserId(Long userId);
}

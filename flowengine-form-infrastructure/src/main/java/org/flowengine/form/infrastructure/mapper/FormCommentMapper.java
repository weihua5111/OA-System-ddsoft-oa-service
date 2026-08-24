package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.form.domain.model.aggregate.FormComment;

import java.util.List;

/**
 * 表单评论 Mapper
 *
 * @author 陈伟华
 * @date 2026-04-16
 */
public interface FormCommentMapper extends BaseMapper<FormComment> {

    /**
     * 根据表单ID查询评论列表
     */
    List<FormComment> selectByFormId(String formId);

    /**
     * 根据用户ID查询评论列表
     */
    List<FormComment> selectByUserId(Long userId);

    /**
     * 查询评论的平均评分
     */
    Double selectAvgRatingByFormId(String formId);

    /**
     * 统计表单评论数
     */
    long countByFormId(String formId);
}

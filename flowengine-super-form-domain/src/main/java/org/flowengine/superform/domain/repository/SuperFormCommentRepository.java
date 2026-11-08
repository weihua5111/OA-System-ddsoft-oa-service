package org.flowengine.superform.domain.repository;

import org.flowengine.superform.domain.model.entity.SuperFormComment;

import java.util.List;

/**
 * 超级表单实例评论仓储接口（DDD Domain 层）
 * <p>
 * 20261108-chenweihua：新增评论仓储接口。
 */
public interface SuperFormCommentRepository {

    /** 按实例ID查询评论（正序：先发的在上面） */
    List<SuperFormComment> selectByInstanceId(Long instanceId);

    /** 查询单条评论 */
    SuperFormComment selectById(Long id);

    /** 新增 */
    int insert(SuperFormComment entity);

    /** 逻辑删除 */
    int deleteById(Long id);
}

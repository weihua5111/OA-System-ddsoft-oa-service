package org.flowengine.infrastructure.superform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.superform.domain.model.entity.SuperFormComment;

/**
 * 超级表单实例评论 Mapper
 * <p>
 * 20261108-chenweihua：新增评论 Mapper，条件查询在 RepositoryImpl 中用
 * LambdaQueryWrapper 拼装，此处不写 XML。
 */
@Mapper
public interface SuperFormCommentMapper extends BaseMapper<SuperFormComment> {
}

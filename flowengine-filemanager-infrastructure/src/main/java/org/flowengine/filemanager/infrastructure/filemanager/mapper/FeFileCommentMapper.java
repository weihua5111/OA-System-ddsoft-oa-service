package org.flowengine.filemanager.infrastructure.filemanager.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileCommentPO;

/**
 * 20261115-chenweihua：P2-07 文件评论 Mapper。
 */
@Mapper
public interface FeFileCommentMapper extends BaseMapper<FeFileCommentPO> {
}
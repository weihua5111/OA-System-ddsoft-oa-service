package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.community.vo.MicroblogCommentVO;
import org.flowengine.admin.domain.model.community.entity.MicroblogCommentEntity;

/**
 * 微博评论Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface MicroblogCommentMapper extends BaseMapper<MicroblogCommentEntity> {

    /**
     * 分页查询评论列表
     */
    IPage<MicroblogCommentVO> selectCommentPage(Page<MicroblogCommentVO> page, @Param("microblogId") Long microblogId);
}

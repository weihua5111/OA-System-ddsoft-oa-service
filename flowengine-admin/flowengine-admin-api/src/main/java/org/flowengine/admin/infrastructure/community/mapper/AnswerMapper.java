package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.flowengine.admin.domain.model.community.entity.AnswerEntity;

/**
 * 回答Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface AnswerMapper extends BaseMapper<AnswerEntity> {

    /**
     * 分页查询回答列表
     */
    IPage<AnswerVO> selectAnswerPage(Page<AnswerVO> page, @Param("questionId") Long questionId);

    /**
     * 查询问题是否已采纳答案
     */
    Integer selectAcceptedCount(@Param("questionId") Long questionId);
}

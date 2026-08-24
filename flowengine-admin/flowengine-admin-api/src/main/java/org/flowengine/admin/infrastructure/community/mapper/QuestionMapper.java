package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.community.dto.QuestionQueryDTO;
import org.flowengine.admin.application.community.vo.QuestionVO;
import org.flowengine.admin.domain.model.community.entity.QuestionEntity;

/**
 * 问题Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface QuestionMapper extends BaseMapper<QuestionEntity> {

    /**
     * 分页查询问题列表
     */
    IPage<QuestionVO> selectQuestionPage(Page<QuestionVO> page, @Param("dto") QuestionQueryDTO dto);

    /**
     * 查询我的问题列表
     */
    IPage<QuestionVO> selectMyQuestionPage(Page<QuestionVO> page, @Param("userId") Long userId, @Param("dto") QuestionQueryDTO dto);
}

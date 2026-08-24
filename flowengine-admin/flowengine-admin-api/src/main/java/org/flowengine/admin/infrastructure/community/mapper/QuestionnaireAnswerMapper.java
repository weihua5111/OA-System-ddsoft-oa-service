package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.flowengine.admin.domain.model.community.entity.QuestionnaireAnswerEntity;

/**
 * 问卷回答Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface QuestionnaireAnswerMapper extends BaseMapper<QuestionnaireAnswerEntity> {

    /**
     * 分页查询回答列表
     */
    IPage<AnswerVO> selectAnswerPage(Page<AnswerVO> page, @Param("questionnaireId") Long questionnaireId);

    /**
     * 查询用户的回答记录
     */
    IPage<AnswerVO> selectMyAnswerPage(Page<AnswerVO> page, @Param("userId") Long userId);
}

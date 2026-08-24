package org.flowengine.admin.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.application.community.dto.QuestionnaireQueryDTO;
import org.flowengine.admin.application.community.vo.QuestionnaireVO;
import org.flowengine.admin.domain.model.community.entity.QuestionnaireEntity;

/**
 * 问卷调查Mapper接口
 *
 * @author 陈伟华
 */
@Mapper
public interface QuestionnaireMapper extends BaseMapper<QuestionnaireEntity> {

    /**
     * 分页查询问卷列表
     */
    IPage<QuestionnaireVO> selectQuestionnairePage(Page<QuestionnaireVO> page, @Param("dto") QuestionnaireQueryDTO dto);

    /**
     * 分页查询我的问卷列表
     */
    IPage<QuestionnaireVO> selectMyQuestionnairePage(Page<QuestionnaireVO> page, @Param("userId") Long userId, @Param("dto") QuestionnaireQueryDTO dto);
}

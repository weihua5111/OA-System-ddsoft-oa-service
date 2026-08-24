package org.flowengine.admin.application.community.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.community.dto.AnswerQueryDTO;
import org.flowengine.admin.application.community.dto.AnswerSubmitDTO;
import org.flowengine.admin.application.community.vo.AnswerVO;

/**
 * 问卷答案服务接口
 *
 * @author 陈伟华
 */
public interface IQuestionnaireAnswerService {

    /**
     * 提交问卷答案
     */
    Long submitAnswer(Long questionnaireId, AnswerSubmitDTO dto);

    /**
     * 获取答案列表
     */
    IPage<AnswerVO> getAnswerList(AnswerQueryDTO dto);

    /**
     * 获取答案详情
     */
    AnswerVO getAnswerDetail(Long answerId);

    /**
     * 获取我的答案
     */
    IPage<AnswerVO> getMyAnswers(AnswerQueryDTO dto);

    /**
     * 删除答案
     */
    boolean deleteAnswer(Long answerId);
}

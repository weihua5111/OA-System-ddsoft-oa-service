package org.flowengine.admin.application.community.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.community.dto.AnswerQueryDTO;
import org.flowengine.admin.application.community.dto.AnswerSubmitDTO;
import org.flowengine.admin.application.community.service.IQuestionnaireAnswerService;
import org.flowengine.admin.application.community.vo.AnswerVO;
import org.flowengine.admin.domain.model.community.entity.QuestionnaireAnswerEntity;
import org.flowengine.admin.domain.model.community.entity.QuestionnaireEntity;
import org.flowengine.admin.domain.model.community.repository.QuestionnaireRepository;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.admin.infrastructure.community.mapper.QuestionnaireAnswerMapper;
import org.flowengine.admin.infrastructure.community.mapper.QuestionnaireMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 问卷答案服务实现类
 *
 * @author 陈伟华
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionnaireAnswerServiceImpl implements IQuestionnaireAnswerService {

    private final QuestionnaireAnswerMapper answerMapper;
    private final QuestionnaireRepository questionnaireRepository;
    private final QuestionnaireMapper questionnaireMapper;
    private final SysUserMapper sysUserMapper;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long submitAnswer(Long questionnaireId, AnswerSubmitDTO dto) {
        // 校验问卷
        var questionnaire = questionnaireRepository.findById(questionnaireId)
            .orElseThrow(() -> new ServiceException("问卷不存在"));

        if (!"published".equals(questionnaire.getStatus())) {
            throw new ServiceException("问卷当前状态不允许提交");
        }

        // 检查是否在答题时间范围内
        LocalDateTime now = LocalDateTime.now();
        if (questionnaire.getStartTime() != null && now.isBefore(questionnaire.getStartTime())) {
            throw new ServiceException("问卷尚未开始");
        }
        if (questionnaire.getEndTime() != null && now.isAfter(questionnaire.getEndTime())) {
            throw new ServiceException("问卷已结束");
        }

        // 检查是否允许多次答题
        Long userId = StpUtil.getLoginIdAsLong();
        if (!QuestionnaireEntity.ALLOW_MULTIPLE_YES.equals(questionnaire.getAllowMultiple())) {
            LambdaQueryWrapper<QuestionnaireAnswerEntity> answerWrapper = new LambdaQueryWrapper<>();
            answerWrapper.eq(QuestionnaireAnswerEntity::getQuestionnaireId, questionnaireId)
                        .eq(QuestionnaireAnswerEntity::getUserId, userId);
            if (answerMapper.selectCount(answerWrapper) > 0) {
                throw new ServiceException("该问卷只允许提交一次答案");
            }
        }

        // 获取用户名信息
        SysUserEntity user = sysUserMapper.selectById(userId);
        String userName = "匿名用户";
        if (user != null && !QuestionnaireEntity.IS_ANONYMOUS_YES.equals(questionnaire.getIsAnonymous())) {
            userName = user.getUserName();
        }

        // 创建答案记录
        QuestionnaireAnswerEntity answer = new QuestionnaireAnswerEntity();
        answer.setQuestionnaireId(questionnaireId);
        if (QuestionnaireEntity.IS_ANONYMOUS_YES.equals(questionnaire.getIsAnonymous())) {
            answer.setUserId(null);
        } else {
            answer.setUserId(userId);
        }
        answer.setUserName(userName);
        answer.setUserAvatar(user != null ? user.getAvatar() : null);
        answer.setIpAddress(dto.getIpAddress());
        answer.setSubmitTime(now);
        try {
            answer.setAnswers(objectMapper.writeValueAsString(dto.getAnswers()));
        } catch (JsonProcessingException e) {
            log.error("序列化答案失败", e);
            throw new ServiceException("提交失败：答案序列化错误");
        }
        answer.setCreateTime(now);
        answer.setUpdateTime(now);
        answer.setDelFlag("0");
        answer.setTenantCode("default");

        answerMapper.insert(answer);

        // 更新问卷的回答数量
        questionnaire.setAnswerCount(questionnaire.getAnswerCount() + 1);
        questionnaire.setUpdateTime(now);
        questionnaireRepository.updateById(questionnaire);

        return answer.getId();
    }

    @Override
    public IPage<AnswerVO> getAnswerList(AnswerQueryDTO dto) {
        Page<AnswerVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        return answerMapper.selectAnswerPage(page, dto.getQuestionnaireId());
    }

    @Override
    public AnswerVO getAnswerDetail(Long answerId) {
        QuestionnaireAnswerEntity answer = answerMapper.selectById(answerId);
        if (answer == null) {
            throw new ServiceException("答案不存在");
        }

        AnswerVO vo = new AnswerVO();
        vo.setId(answer.getId());
        vo.setQuestionnaireId(answer.getQuestionnaireId());
        vo.setUserId(answer.getUserId());
        vo.setUserName(answer.getUserName());
        vo.setUserAvatar(answer.getUserAvatar());
        vo.setIpAddress(answer.getIpAddress());
        vo.setSubmitTime(answer.getSubmitTime());
        vo.setCreateTime(answer.getCreateTime());

        if (answer.getAnswers() != null) {
            try {
                vo.setAnswers(objectMapper.readValue(answer.getAnswers(), new TypeReference<Map<String, Object>>() {}));
            } catch (JsonProcessingException e) {
                log.error("反序列化答案失败", e);
                throw new ServiceException("获取答案详情失败：答案反序列化错误");
            }
        }

        return vo;
    }

    @Override
    public IPage<AnswerVO> getMyAnswers(AnswerQueryDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        Page<AnswerVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        return answerMapper.selectMyAnswerPage(page, userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAnswer(Long answerId) {
        QuestionnaireAnswerEntity answer = answerMapper.selectById(answerId);
        if (answer == null) {
            throw new ServiceException("答案不存在");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        if (!userId.equals(answer.getUserId())) {
            throw new ServiceException("无权限删除他人答案");
        }

        // 更新问卷的回答数量
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(answer.getQuestionnaireId());
        if (questionnaire != null && questionnaire.getAnswerCount() > 0) {
            questionnaire.setAnswerCount(questionnaire.getAnswerCount() - 1);
            questionnaire.setUpdateTime(LocalDateTime.now());
            questionnaireRepository.updateById(questionnaire);
        }

        return answerMapper.deleteById(answerId) > 0;
    }
}

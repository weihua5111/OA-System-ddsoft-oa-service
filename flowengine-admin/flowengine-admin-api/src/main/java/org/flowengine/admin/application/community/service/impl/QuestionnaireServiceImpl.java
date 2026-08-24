package org.flowengine.admin.application.community.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.community.dto.*;
import org.flowengine.admin.application.community.service.IQuestionnaireService;
import org.flowengine.admin.application.community.vo.*;
import org.flowengine.admin.domain.model.community.entity.*;
import org.flowengine.admin.domain.entity.SysUserEntity;
import org.flowengine.admin.infrastructure.community.mapper.*;
import org.flowengine.admin.infrastructure.mapper.SysUserMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 问卷管理服务实现类
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionnaireServiceImpl implements IQuestionnaireService {

    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionnaireQuestionMapper questionMapper;
    private final QuestionnaireAnswerMapper answerMapper;
    private final SysUserMapper sysUserMapper;
    private final ObjectMapper objectMapper;

    @Override
    public IPage<QuestionnaireVO> listPage(QuestionnaireQueryDTO dto) {
        Page<QuestionnaireVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        return questionnaireMapper.selectQuestionnairePage(page, dto);
    }

    @Override
    public QuestionnaireDetailVO getDetail(Long id) {
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(id);
        if (questionnaire == null) {
            throw new ServiceException("问卷不存在");
        }

        QuestionnaireDetailVO vo = new QuestionnaireDetailVO();
        vo.setId(questionnaire.getId());
        vo.setTitle(questionnaire.getTitle());
        vo.setDescription(questionnaire.getDescription());
        vo.setCoverImage(questionnaire.getCoverImage());
        vo.setUserId(questionnaire.getUserId());
        vo.setUserName(questionnaire.getUserName());
        vo.setUserAvatar(questionnaire.getUserAvatar());
        vo.setStatus(questionnaire.getStatus());
        vo.setStartTime(questionnaire.getStartTime() != null ? questionnaire.getStartTime().toString() : null);
        vo.setEndTime(questionnaire.getEndTime() != null ? questionnaire.getEndTime().toString() : null);
        vo.setIsAnonymous(questionnaire.getIsAnonymous());
        vo.setAllowMultiple(questionnaire.getAllowMultiple());
        vo.setViewCount(questionnaire.getViewCount());
        vo.setAnswerCount(questionnaire.getAnswerCount());
        vo.setPublishTime(questionnaire.getPublishTime() != null ? questionnaire.getPublishTime().toString() : null);
        vo.setCloseTime(questionnaire.getCloseTime() != null ? questionnaire.getCloseTime().toString() : null);
        vo.setCreateTime(questionnaire.getCreateTime() != null ? questionnaire.getCreateTime().toString() : null);
        vo.setUpdateTime(questionnaire.getUpdateTime() != null ? questionnaire.getUpdateTime().toString() : null);

        // 获取问题列表
        List<QuestionVO> questions = getQuestions(id);
        vo.setQuestions(questions);

        // 增加浏览次数
        questionnaire.setViewCount(questionnaire.getViewCount() + 1);
        questionnaire.setUpdateTime(LocalDateTime.now());
        questionnaireMapper.updateById(questionnaire);

        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(QuestionnaireCreateDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        SysUserEntity user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }

        QuestionnaireEntity questionnaire = new QuestionnaireEntity();
        questionnaire.setTitle(dto.getTitle());
        questionnaire.setDescription(dto.getDescription());
        questionnaire.setCoverImage(dto.getCoverImage());
        questionnaire.setUserId(userId);
        questionnaire.setUserName(user.getUserName());
        questionnaire.setUserAvatar(user.getAvatar());
        questionnaire.setStatus(QuestionnaireEntity.STATUS_DRAFT);
        questionnaire.setStartTime(dto.getStartTime());
        questionnaire.setEndTime(dto.getEndTime());
        questionnaire.setIsAnonymous(dto.getIsAnonymous() != null ? dto.getIsAnonymous() : QuestionnaireEntity.IS_ANONYMOUS_NO);
        questionnaire.setAllowMultiple(dto.getAllowMultiple() != null ? dto.getAllowMultiple() : QuestionnaireEntity.ALLOW_MULTIPLE_NO);
        questionnaire.setViewCount(0);
        questionnaire.setAnswerCount(0);
        questionnaire.setCreateTime(LocalDateTime.now());
        questionnaire.setUpdateTime(LocalDateTime.now());
        questionnaire.setDelFlag("0");
        questionnaire.setTenantCode("default");

        questionnaireMapper.insert(questionnaire);

        // 创建问题
        if (dto.getQuestions() != null && !dto.getQuestions().isEmpty()) {
            for (int i = 0; i < dto.getQuestions().size(); i++) {
                QuestionDTO qdto = dto.getQuestions().get(i);
                QuestionnaireQuestionEntity question = new QuestionnaireQuestionEntity();
                question.setQuestionnaireId(questionnaire.getId());
                question.setQuestionNo(i + 1);
                question.setQuestionType(qdto.getQuestionType());
                question.setQuestionTitle(qdto.getQuestionTitle());
                if (qdto.getOptions() != null && !qdto.getOptions().isEmpty()) {
                    question.setOptions(String.join("|||", qdto.getOptions()));
                }
                question.setIsRequired(qdto.getIsRequired() != null ? qdto.getIsRequired() : QuestionnaireQuestionEntity.IS_REQUIRED_YES);
                question.setSort(i + 1);
                question.setCreateTime(LocalDateTime.now());
                question.setDelFlag("0");
                question.setTenantCode("default");
                questionMapper.insert(question);
            }
        }

        return questionnaire.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean update(Long id, QuestionnaireUpdateDTO dto) {
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(id);
        if (questionnaire == null) {
            throw new ServiceException("问卷不存在");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        if (!questionnaire.getUserId().equals(userId)) {
            throw new ServiceException("无权限修改他人问卷");
        }

        if (dto.getTitle() != null) {
            questionnaire.setTitle(dto.getTitle());
        }
        if (dto.getDescription() != null) {
            questionnaire.setDescription(dto.getDescription());
        }
        if (dto.getCoverImage() != null) {
            questionnaire.setCoverImage(dto.getCoverImage());
        }
        if (dto.getStartTime() != null) {
            questionnaire.setStartTime(dto.getStartTime());
        }
        if (dto.getEndTime() != null) {
            questionnaire.setEndTime(dto.getEndTime());
        }
        if (dto.getIsAnonymous() != null) {
            questionnaire.setIsAnonymous(dto.getIsAnonymous());
        }
        if (dto.getAllowMultiple() != null) {
            questionnaire.setAllowMultiple(dto.getAllowMultiple());
        }
        questionnaire.setUpdateTime(LocalDateTime.now());

        // 更新问题列表,先删除子分类,再重新添加
        if (dto.getQuestions() != null) {
            LambdaQueryWrapper<QuestionnaireQuestionEntity> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(QuestionnaireQuestionEntity::getQuestionnaireId, id);
            questionMapper.delete(wrapper);

            for (int i = 0; i < dto.getQuestions().size(); i++) {
                QuestionDTO qdto = dto.getQuestions().get(i);
                QuestionnaireQuestionEntity question = new QuestionnaireQuestionEntity();
                question.setQuestionnaireId(id);
                question.setQuestionNo(i + 1);
                question.setQuestionType(qdto.getQuestionType());
                question.setQuestionTitle(qdto.getQuestionTitle());
                if (qdto.getOptions() != null && !qdto.getOptions().isEmpty()) {
                    question.setOptions(String.join("|||", qdto.getOptions()));
                }
                question.setIsRequired(qdto.getIsRequired() != null ? qdto.getIsRequired() : QuestionnaireQuestionEntity.IS_REQUIRED_YES);
                question.setSort(i + 1);
                question.setCreateTime(LocalDateTime.now());
                question.setDelFlag("0");
                question.setTenantCode("default");
                questionMapper.insert(question);
            }
        }

        return questionnaireMapper.updateById(questionnaire) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean delete(Long id) {
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(id);
        if (questionnaire == null) {
            throw new ServiceException("问卷不存在");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        if (!questionnaire.getUserId().equals(userId)) {
            throw new ServiceException("无权限删除他人问卷");
        }

        // 删除关联问题
        LambdaQueryWrapper<QuestionnaireQuestionEntity> questionWrapper = new LambdaQueryWrapper<>();
        questionWrapper.eq(QuestionnaireQuestionEntity::getQuestionnaireId, id);
        questionMapper.delete(questionWrapper);

        // 删除关联答案
        LambdaQueryWrapper<QuestionnaireAnswerEntity> answerWrapper = new LambdaQueryWrapper<>();
        answerWrapper.eq(QuestionnaireAnswerEntity::getQuestionnaireId, id);
        answerMapper.delete(answerWrapper);

        return questionnaireMapper.deleteById(id) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean publish(Long id) {
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(id);
        if (questionnaire == null) {
            throw new ServiceException("问卷不存在");
        }

        if (!QuestionnaireEntity.STATUS_DRAFT.equals(questionnaire.getStatus())) {
            throw new ServiceException("问卷当前状态不支持发布");
        }

        // 检查是否至少有一个问题
        Integer questionCount = questionMapper.selectCountByQuestionnaireId(id);
        if (questionCount == null || questionCount == 0) {
            throw new ServiceException("问卷至少需要一个问题才能发布");
        }

        questionnaire.setStatus(QuestionnaireEntity.STATUS_PUBLISHED);
        questionnaire.setPublishTime(LocalDateTime.now());
        questionnaire.setUpdateTime(LocalDateTime.now());

        return questionnaireMapper.updateById(questionnaire) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean close(Long id) {
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(id);
        if (questionnaire == null) {
            throw new ServiceException("问卷不存在");
        }

        if (!QuestionnaireEntity.STATUS_PUBLISHED.equals(questionnaire.getStatus())) {
            throw new ServiceException("问卷当前状态不支持关闭");
        }

        questionnaire.setStatus(QuestionnaireEntity.STATUS_CLOSED);
        questionnaire.setCloseTime(LocalDateTime.now());
        questionnaire.setUpdateTime(LocalDateTime.now());

        return questionnaireMapper.updateById(questionnaire) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long addQuestion(Long questionnaireId, QuestionDTO dto) {
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(questionnaireId);
        if (questionnaire == null) {
            throw new ServiceException("问卷不存在");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        if (!questionnaire.getUserId().equals(userId)) {
            throw new ServiceException("无权限向他人问卷添加问题");
        }

        // 获取当前最大问题序号
        LambdaQueryWrapper<QuestionnaireQuestionEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionnaireQuestionEntity::getQuestionnaireId, questionnaireId)
               .orderByDesc(QuestionnaireQuestionEntity::getQuestionNo);
        List<QuestionnaireQuestionEntity> existingQuestions = questionMapper.selectList(wrapper);
        int nextNo = existingQuestions.isEmpty() ? 1 : existingQuestions.get(0).getQuestionNo() + 1;

        QuestionnaireQuestionEntity question = new QuestionnaireQuestionEntity();
        question.setQuestionnaireId(questionnaireId);
        question.setQuestionNo(nextNo);
        question.setQuestionType(dto.getQuestionType());
        question.setQuestionTitle(dto.getQuestionTitle());
        if (dto.getOptions() != null && !dto.getOptions().isEmpty()) {
            question.setOptions(String.join("|||", dto.getOptions()));
        }
        question.setIsRequired(dto.getIsRequired() != null ? dto.getIsRequired() : QuestionnaireQuestionEntity.IS_REQUIRED_YES);
        question.setSort(nextNo);
        question.setCreateTime(LocalDateTime.now());
        question.setDelFlag("0");
        question.setTenantCode("default");

        questionMapper.insert(question);
        return question.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean updateQuestion(Long questionnaireId, Long questionId, QuestionDTO dto) {
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(questionnaireId);
        if (questionnaire == null) {
            throw new ServiceException("问卷不存在");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        if (!questionnaire.getUserId().equals(userId)) {
            throw new ServiceException("无权限修改他人问卷的问题");
        }

        QuestionnaireQuestionEntity question = questionMapper.selectById(questionId);
        if (question == null) {
            throw new ServiceException("问题不存在");
        }

        if (!question.getQuestionnaireId().equals(questionnaireId)) {
            throw new ServiceException("问题不属于该问卷");
        }

        if (dto.getQuestionType() != null) {
            question.setQuestionType(dto.getQuestionType());
        }
        if (dto.getQuestionTitle() != null) {
            question.setQuestionTitle(dto.getQuestionTitle());
        }
        if (dto.getOptions() != null) {
            question.setOptions(String.join("|||", dto.getOptions()));
        }
        if (dto.getIsRequired() != null) {
            question.setIsRequired(dto.getIsRequired());
        }

        return questionMapper.updateById(question) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteQuestion(Long questionnaireId, Long questionId) {
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(questionnaireId);
        if (questionnaire == null) {
            throw new ServiceException("问卷不存在");
        }

        Long userId = StpUtil.getLoginIdAsLong();
        if (!questionnaire.getUserId().equals(userId)) {
            throw new ServiceException("无权限删除他人问卷的问题");
        }

        QuestionnaireQuestionEntity question = questionMapper.selectById(questionId);
        if (question == null) {
            throw new ServiceException("问题不存在");
        }

        if (!question.getQuestionnaireId().equals(questionnaireId)) {
            throw new ServiceException("问题不属于该问卷");
        }

        return questionMapper.deleteById(questionId) > 0;
    }

    @Override
    public List<QuestionVO> getQuestions(Long questionnaireId) {
        LambdaQueryWrapper<QuestionnaireQuestionEntity> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(QuestionnaireQuestionEntity::getQuestionnaireId, questionnaireId)
               .orderByAsc(QuestionnaireQuestionEntity::getSort);
        List<QuestionnaireQuestionEntity> questions = questionMapper.selectList(wrapper);

        List<QuestionVO> voList = new ArrayList<>();
        for (QuestionnaireQuestionEntity q : questions) {
            QuestionVO vo = new QuestionVO();
            vo.setId(q.getId());
            vo.setQuestionnaireId(q.getQuestionnaireId());
            vo.setQuestionNo(q.getQuestionNo());
            vo.setQuestionType(q.getQuestionType());
            vo.setQuestionTitle(q.getQuestionTitle());
            if (q.getOptions() != null && !q.getOptions().isEmpty()) {
                vo.setOptions(Arrays.asList(q.getOptions().split("\\|\\|\\|")));
            }
            vo.setIsRequired(q.getIsRequired());
            vo.setSort(q.getSort());
            voList.add(vo);
        }
        return voList;
    }

    @Override
    public QuestionnaireStatisticsVO getStatistics(Long id) {
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(id);
        if (questionnaire == null) {
            throw new ServiceException("问卷不存在");
        }

        QuestionnaireStatisticsVO vo = new QuestionnaireStatisticsVO();
        vo.setQuestionnaireId(id);
        vo.setTitle(questionnaire.getTitle());
        vo.setTotalAnswer(questionnaire.getAnswerCount());
        vo.setViewCount(questionnaire.getViewCount());

        // 获取问题统计
        List<QuestionnaireQuestionEntity> questions = questionMapper.selectList(
            new LambdaQueryWrapper<QuestionnaireQuestionEntity>()
                .eq(QuestionnaireQuestionEntity::getQuestionnaireId, id)
                .orderByAsc(QuestionnaireQuestionEntity::getSort)
        );

        List<QuestionStatisticsVO> questionStats = new ArrayList<>();
        List<QuestionnaireAnswerEntity> answers = answerMapper.selectList(
            new LambdaQueryWrapper<QuestionnaireAnswerEntity>()
                .eq(QuestionnaireAnswerEntity::getQuestionnaireId, id)
        );

        for (QuestionnaireQuestionEntity question : questions) {
            QuestionStatisticsVO qStat = new QuestionStatisticsVO();
            qStat.setQuestionId(question.getId());
            qStat.setQuestionTitle(question.getQuestionTitle());
            qStat.setQuestionType(question.getQuestionType());

            // 统计各选项的选择人数
            Map<String, Long> optionCounts = new LinkedHashMap<>();
            if (question.getOptions() != null) {
                String[] options = question.getOptions().split("\\|\\|\\|");
                for (String option : options) {
                    optionCounts.put(option, 0L);
                }

                // 遍历所有回答统计选择情况
                for (QuestionnaireAnswerEntity answer : answers) {
                    try {
                        Map<String, Object> answerMap = objectMapper.readValue(answer.getAnswers(), new TypeReference<Map<String, Object>>() {});
                        Object userAnswer = answerMap.get(String.valueOf(question.getId()));
                        if (userAnswer != null) {
                            String userAnswerStr = userAnswer.toString();
                            optionCounts.merge(userAnswerStr, 1L, Long::sum);
                        }
                    } catch (JsonProcessingException e) {
                        log.error("反序列化答案失败", e);
                    }
                }
            }

            qStat.setOptionCounts(optionCounts);
            questionStats.add(qStat);
        }
        vo.setQuestionStats(questionStats);

        return vo;
    }

    @Override
    public IPage<QuestionnaireVO> getMyQuestionnaires(QuestionnaireQueryDTO dto) {
        Long userId = StpUtil.getLoginIdAsLong();
        Page<QuestionnaireVO> page = new Page<>(dto.getPageNo(), dto.getPageSize());
        return questionnaireMapper.selectMyQuestionnairePage(page, userId, dto);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void incrementViewCount(Long id) {
        QuestionnaireEntity questionnaire = questionnaireMapper.selectById(id);
        if (questionnaire != null) {
            questionnaire.setViewCount(questionnaire.getViewCount() + 1);
            questionnaire.setUpdateTime(LocalDateTime.now());
            questionnaireMapper.updateById(questionnaire);
        }
    }
}

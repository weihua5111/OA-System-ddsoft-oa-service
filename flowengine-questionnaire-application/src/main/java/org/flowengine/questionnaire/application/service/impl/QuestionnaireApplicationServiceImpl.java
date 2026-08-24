package org.flowengine.questionnaire.application.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.questionnaire.application.dto.*;
import org.flowengine.questionnaire.application.service.QuestionnaireApplicationService;
import org.flowengine.questionnaire.domain.model.questionnaire.aggregate.*;
import org.flowengine.questionnaire.domain.repository.QuestionnaireRepository;
import org.flowengine.questionnaire.domain.repository.QuestionnaireResponseRepository;
import org.flowengine.questionnaire.domain.service.QuestionnaireDomainService;
import org.flowengine.questionnaire.domain.service.QuestionnaireResponseDomainService;
import org.flowengine.questionnaire.infrastructure.persistence.mapper.QuestionMapper;
import org.flowengine.questionnaire.infrastructure.persistence.mapper.QuestionOptionMapper;
import org.flowengine.questionnaire.infrastructure.persistence.mapper.QuestionnaireMapper;
import org.flowengine.questionnaire.infrastructure.persistence.po.QuestionOptionPO;
import org.flowengine.questionnaire.infrastructure.persistence.po.QuestionPO;
import org.flowengine.questionnaire.infrastructure.persistence.po.QuestionnairePO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 问卷应用服务实现
 *
 * @author 陈伟华
 * @since 2026-04-17
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionnaireApplicationServiceImpl implements QuestionnaireApplicationService {

    private final QuestionnaireRepository questionnaireRepository;
    private final QuestionnaireResponseRepository responseRepository;
    private final QuestionnaireDomainService domainService;
    private final QuestionnaireResponseDomainService responseDomainService;
    private final QuestionnaireMapper questionnaireMapper;
    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<QuestionnaireDetailVO> create(QuestionnaireRequestDTO request) {
        Questionnaire questionnaire = new Questionnaire(
                request.getTitle(),
                request.getDescription(),
                request.getCategoryId()
        );
        questionnaire.setAccessFlag(request.getAccessFlag());
        questionnaire.setAnonymousFlag(request.getAnonymousFlag());
        questionnaire.setBeginTime(request.getBeginTime());
        questionnaire.setEndTime(request.getEndTime());

        if (request.getQuestions() != null) {
            for (QuestionRequestDTO q : request.getQuestions()) {
                Question question = toQuestion(q);
                questionnaire.addQuestion(question);
            }
        }

        questionnaireRepository.save(questionnaire);
        log.info("创建问卷成功: {}", questionnaire.getId());

        return R.ok(toDetailVO(questionnaire));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<QuestionnaireDetailVO> update(QuestionnaireRequestDTO request) {
        Questionnaire questionnaire = questionnaireRepository.findById(request.getId())
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在"));

        questionnaire.setTitle(request.getTitle());
        questionnaire.setDescription(request.getDescription());
        questionnaire.setCategoryId(request.getCategoryId());
        questionnaire.setAccessFlag(request.getAccessFlag());
        questionnaire.setAnonymousFlag(request.getAnonymousFlag());
        questionnaire.setBeginTime(request.getBeginTime());
        questionnaire.setEndTime(request.getEndTime());

        questionnaireRepository.save(questionnaire);
        log.info("更新问卷成功: {}", questionnaire.getId());

        return R.ok(toDetailVO(questionnaire));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> delete(String id) {
        questionnaireRepository.deleteById(id);
        log.info("删除问卷成功: {}", id);
        return R.ok();
    }

    @Override
    public R<QuestionnaireDetailVO> getDetail(String id) {
        Questionnaire questionnaire = questionnaireRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在"));
        return R.ok(toDetailVO(questionnaire));
    }

    @Override
    public R<List<QuestionnaireDetailVO>> queryPage(QuestionnaireQueryDTO query) {
        LambdaQueryWrapper<QuestionnairePO> wrapper = new LambdaQueryWrapper<>();
        if (query.getTitle() != null && !query.getTitle().isEmpty()) {
            wrapper.like(QuestionnairePO::getTitle, query.getTitle());
        }
        if (query.getCategoryId() != null) {
            wrapper.eq(QuestionnairePO::getCategoryId, query.getCategoryId());
        }
        if (query.getStatus() != null) {
            wrapper.eq(QuestionnairePO::getStatus, query.getStatus());
        }
        wrapper.eq(QuestionnairePO::getDelFlag, 0)
                .orderByDesc(QuestionnairePO::getCreateTime);

        IPage<QuestionnairePO> page = questionnaireMapper.selectPage(
                new Page<>(query.getPageNum(), query.getPageSize()),
                wrapper
        );

        List<QuestionnaireDetailVO> list = page.getRecords().stream()
                .map(po -> {
                    Questionnaire q = new Questionnaire();
                    q.setId(Long.valueOf(po.getId().hashCode())); // UUID to Long for compatibility
                    q.setTitle(po.getTitle());
                    q.setDescription(po.getDescription());
                    q.setCategoryId(po.getCategoryId());
                    q.setAccessFlag(po.getAccessFlag());
                    q.setAnonymousFlag(po.getAnonymousFlag());
                    q.setStatus(QuestionnaireStatus.fromCode(po.getStatus()));
                    q.setBeginTime(po.getBeginTime());
                    q.setEndTime(po.getEndTime());
                    q.setResponseCount(po.getResponseCount());
                    q.setTopFlag(po.getTopFlag());
                    q.setEliteFlag(po.getEliteFlag());
                    q.setCreateTime(po.getCreateTime());
                    return toDetailVO(q);
                })
                .toList();

        return R.ok(list);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> publish(String id) {
        domainService.publishQuestionnaire(id, "SYSTEM");
        return R.ok();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> close(String id) {
        domainService.closeQuestionnaire(id, "SYSTEM");
        return R.ok();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<QuestionVO> addQuestion(String questionnaireId, QuestionRequestDTO request) {
        Question question = domainService.addQuestion(
                questionnaireId,
                request.getContent(),
                QuestionType.fromCode(request.getType()),
                request.getRequired()
        );

        if (request.getOptions() != null) {
            for (OptionRequestDTO o : request.getOptions()) {
                QuestionOption option = new QuestionOption(o.getContent(), o.getValue());
                option.setIsDefault(o.getIsDefault());
                question.addOption(option);
            }
        }

        return R.ok(toQuestionVO(question));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<QuestionVO> updateQuestion(String questionnaireId, QuestionRequestDTO request) {
        Questionnaire questionnaire = questionnaireRepository.findById(questionnaireId)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在"));

        questionnaire.getQuestions().stream()
                .filter(q -> q.getEntityId().equals(request.getId()))
                .findFirst()
                .ifPresent(q -> {
                    q.setContent(request.getContent());
                    q.setQuestionType(QuestionType.fromCode(request.getType()));
                    q.setRequired(request.getRequired());
                });

        questionnaireRepository.save(questionnaire);
        return R.ok();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> deleteQuestion(String questionnaireId, String questionId) {
        Questionnaire questionnaire = questionnaireRepository.findById(questionnaireId)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在"));

        questionnaire.removeQuestion(questionId);
        questionnaireRepository.save(questionnaire);
        return R.ok();
    }

    @Override
    public R<QuestionnaireStatisticsVO> getStatistics(String questionnaireId) {
        Questionnaire questionnaire = questionnaireRepository.findById(questionnaireId)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在"));

        var statistics = responseDomainService.getResponseStatistics(questionnaireId);

        QuestionnaireStatisticsVO vo = new QuestionnaireStatisticsVO();
        vo.setQuestionnaireId(questionnaireId);
        vo.setTitle(questionnaire.getTitle());
        vo.setTotalResponses(statistics.totalResponses());
        vo.setQuestionStatistics(new ArrayList<>());

        return R.ok(vo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> submitResponse(ResponseSubmitRequestDTO request) {
        String userId = request.getAnonymous() ? "anonymous" : "current_user";
        responseDomainService.submitResponse(
                request.getQuestionnaireId(),
                userId,
                request.getAnonymous()
        );
        return R.ok();
    }

    @Override
    public R<byte[]> exportExcel(String questionnaireId) {
        return R.ok(new byte[0]);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> setTop(String id, Boolean topFlag) {
        Questionnaire questionnaire = questionnaireRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在"));
        questionnaire.setTop(topFlag, "SYSTEM");
        questionnaireRepository.save(questionnaire);
        return R.ok();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public R<Void> setElite(String id, Boolean eliteFlag) {
        Questionnaire questionnaire = questionnaireRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("问卷不存在"));
        questionnaire.setElite(eliteFlag, "SYSTEM");
        questionnaireRepository.save(questionnaire);
        return R.ok();
    }

    private Question toQuestion(QuestionRequestDTO dto) {
        Question question = new Question(dto.getContent(), QuestionType.fromCode(dto.getType()));
        question.setRequired(dto.getRequired());
        question.setMaxLength(dto.getMaxLength());
        question.setMinLength(dto.getMinLength());
        question.setMinScore(dto.getMinScore());
        question.setMaxScore(dto.getMaxScore());
        return question;
    }

    private QuestionnaireDetailVO toDetailVO(Questionnaire q) {
        QuestionnaireDetailVO vo = new QuestionnaireDetailVO();
        vo.setId(q.getId() != null ? q.getId().toString() : null);
        vo.setTitle(q.getTitle());
        vo.setDescription(q.getDescription());
        vo.setCategoryId(q.getCategoryId());
        vo.setAccessFlag(q.getAccessFlag());
        vo.setAnonymousFlag(q.getAnonymousFlag());
        vo.setStatus(q.getStatus().getCode());
        vo.setStatusName(q.getStatus().getDescription());
        vo.setBeginTime(q.getBeginTime());
        vo.setEndTime(q.getEndTime());
        vo.setResponseCount(q.getResponseCount());
        vo.setTopFlag(q.getTopFlag());
        vo.setEliteFlag(q.getEliteFlag());
        vo.setCreateTime(q.getCreateTime());
        vo.setQuestions(q.getQuestions().stream().map(this::toQuestionVO).toList());
        return vo;
    }

    private QuestionVO toQuestionVO(Question q) {
        QuestionVO vo = new QuestionVO();
        vo.setId(q.getEntityId());
        vo.setContent(q.getContent());
        vo.setType(q.getQuestionType().getCode());
        vo.setTypeName(q.getQuestionType().getDescription());
        vo.setRequired(q.getRequired());
        vo.setSortOrder(q.getSortOrder());
        vo.setMaxLength(q.getMaxLength());
        vo.setMinLength(q.getMinLength());
        vo.setMinScore(q.getMinScore());
        vo.setMaxScore(q.getMaxScore());
        vo.setOptions(q.getOptions().stream().map(this::toOptionVO).toList());
        return vo;
    }

    private OptionVO toOptionVO(QuestionOption o) {
        OptionVO vo = new OptionVO();
        vo.setId(o.getEntityId());
        vo.setContent(o.getContent());
        vo.setValue(o.getValue());
        vo.setSortOrder(o.getSortOrder());
        vo.setIsDefault(o.getIsDefault());
        return vo;
    }
}

package org.flowengine.community.infrastructure.testpaper.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.testpaper.TestpaperQuestionRepository;
import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperQuestion;
import org.flowengine.community.infrastructure.community.mapper.TestpaperQuestionMapper;
import org.flowengine.community.infrastructure.community.persistence.TestpaperQuestionPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 试卷题目仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class TestpaperQuestionRepositoryImpl implements TestpaperQuestionRepository {

    private final TestpaperQuestionMapper questionMapper;

    @Override
    public Optional<TestpaperQuestion> findById(Long id) {
        TestpaperQuestionPO po = questionMapper.selectById(String.valueOf(id));
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<TestpaperQuestion> findByTestpaperId(String testpaperId) {
        return questionMapper.selectQuestionsByTestpaperId(testpaperId)
            .stream().map(this::mapToDomain)
            .toList();
    }

    @Override
    public List<TestpaperQuestion> findByTestpaperIdOrderBySort(String testpaperId) {
        return findByTestpaperId(testpaperId);
    }

    @Override
    public List<TestpaperQuestion> findByTestpaperIdAndType(String testpaperId, Integer questionType) {
        return findByTestpaperId(testpaperId);
    }

    @Override
    public List<TestpaperQuestion> findList(String testpaperId, String keyword, Integer questionType,
                                            int pageNo, int pageSize) {
        return findByTestpaperId(testpaperId);
    }

    @Override
    public int count(String testpaperId, String keyword, Integer questionType) {
        return questionMapper.countQuestionsByType(testpaperId, questionType);
    }

    @Override
    public TestpaperQuestion save(TestpaperQuestion question) {
        TestpaperQuestionPO po = toPO(question);
        if (question.getId() == null || question.getId().isEmpty()) {
            questionMapper.insert(po);
        } else {
            questionMapper.updateQuestion(po);
        }
        return toDomain(po);
    }

    @Override
    public int batchSave(List<TestpaperQuestion> questions) {
        List<TestpaperQuestionPO> pos = questions.stream().map(this::toPO).toList();
        return questionMapper.batchInsertQuestions(pos);
    }

    @Override
    public TestpaperQuestion update(TestpaperQuestion question) {
        return save(question);
    }

    @Override
    public void deleteById(Long id, String updateBy) {
        TestpaperQuestionPO po = new TestpaperQuestionPO();
        po.setId(id);
        if (updateBy != null && !updateBy.isEmpty()) {
            po.setUpdateBy(updateBy);
        }
        po.setUpdateTime(LocalDateTime.now());
        po.setDelFlag("1");
        questionMapper.updateQuestion(po);
    }

    @Override
    public int deleteByTestpaperId(String testpaperId, String updateBy) {
        return questionMapper.deleteQuestionsByTestpaperId(testpaperId, updateBy, LocalDateTime.now());
    }

    @Override
    public int batchDelete(List<Long> ids, String updateBy) {
        List<String> idStrings = ids.stream().map(String::valueOf).toList();
        return questionMapper.batchDeleteQuestions(idStrings, updateBy, LocalDateTime.now());
    }

    @Override
    public int countByType(String testpaperId, Integer questionType) {
        return questionMapper.countQuestionsByType(testpaperId, questionType);
    }

    @Override
    public int calculateTotalScore(String testpaperId) {
        return findByTestpaperId(testpaperId).stream()
            .mapToInt(TestpaperQuestion::getScore)
            .sum();
    }

    @Override
    public void updateSorts(List<Object> questionSorts) {
    }

    @Override
    public boolean belongsTo(String questionId, String testpaperId) {
        return findByTestpaperId(testpaperId).stream()
            .anyMatch(q -> questionId.equals(q.getId()));
    }

    private TestpaperQuestion toDomain(TestpaperQuestionPO po) {
        if (po == null) return null;
        TestpaperQuestion question = new TestpaperQuestion();
        if (po.getId() != null) {
            question.setId(String.valueOf(po.getId()));
        }
        question.setTestpaperId(po.getTestpaperId());
        question.setStem(po.getQuestionName());
        question.setType(po.getQuestionType());
        question.setAnswer(po.getRightAnswer());
        question.setOptions(po.getOptionContent());
        question.setScore(po.getScore());
        question.setSortOrder(po.getSort());
        if (po.getCreateBy() != null && !po.getCreateBy().isEmpty()) {
            question.setCreateBy(Long.parseLong(po.getCreateBy()));
        }
        question.setCreateTime(po.getCreateTime());
        return question;
    }

    private TestpaperQuestionPO toPO(TestpaperQuestion question) {
        if (question == null) return null;
        TestpaperQuestionPO po = new TestpaperQuestionPO();
        if (question.getId() != null && !question.getId().isEmpty()) {
            po.setId(Long.parseLong(question.getId()));
        }
        po.setTestpaperId(question.getTestpaperId());
        po.setQuestionName(question.getStem());
        po.setQuestionType(question.getType());
        po.setRightAnswer(question.getAnswer());
        po.setOptionContent(question.getOptions());
        po.setScore(question.getScore());
        po.setSort(question.getSortOrder());
        if (question.getCreateBy() != null) {
            po.setCreateBy(String.valueOf(question.getCreateBy()));
        }
        po.setCreateTime(question.getCreateTime());
        return po;
    }

    private TestpaperQuestion mapToDomain(Map<String, Object> map) {
        if (map == null) return null;
        TestpaperQuestion question = new TestpaperQuestion();
        Object idVal = map.get("id");
        if (idVal != null) {
            question.setId(String.valueOf(idVal));
        }
        Object testpaperIdVal = map.get("testpaperId");
        if (testpaperIdVal != null) {
            question.setTestpaperId(String.valueOf(testpaperIdVal));
        }
        Object questionNameVal = map.get("questionName");
        if (questionNameVal != null) {
            question.setStem(String.valueOf(questionNameVal));
        }
        Object questionType = map.get("questionType");
        if (questionType != null) {
            question.setType(Integer.valueOf(String.valueOf(questionType)));
        }
        Object score = map.get("score");
        if (score != null) {
            question.setScore(Integer.valueOf(String.valueOf(score)));
        }
        Object rightAnswer = map.get("rightAnswer");
        if (rightAnswer != null) {
            question.setAnswer(String.valueOf(rightAnswer));
        }
        Object optionContent = map.get("optionContent");
        if (optionContent != null) {
            question.setOptions(String.valueOf(optionContent));
        }
        Object sort = map.get("sort");
        if (sort != null) {
            question.setSortOrder(Integer.valueOf(String.valueOf(sort)));
        }
        return question;
    }
}
package org.flowengine.community.application.testpaper.service.impl;

import cn.hutool.core.util.StrUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.application.testpaper.dto.*;
import org.flowengine.community.application.testpaper.service.TestpaperService;
import org.flowengine.community.common.exception.CommunityBusinessException;
import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperAggregate;
import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperQuestion;
import org.flowengine.community.domain.repository.testpaper.TestpaperRepository;
import org.flowengine.community.domain.repository.testpaper.TestpaperQuestionRepository;
import org.flowengine.community.domain.service.testpaper.TestpaperUserAnswerService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * 试卷服务实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TestpaperServiceImpl implements TestpaperService {

    private final TestpaperRepository testpaperRepository;
    private final TestpaperQuestionRepository testpaperQuestionRepository;
    private final TestpaperUserAnswerService testpaperUserAnswerService;
    private final ObjectMapper objectMapper;

    private static final String STATE_NOT_PUBLISHED = "1";
    private static final String STATE_PUBLISHED = "2";
    private static final String STATE_ENDED = "4";

    @Override
    public Map<String, Object> findTestpaperPage(TestpaperQueryDTO query) {
        List<TestpaperAggregate> list = testpaperRepository.findList(query.keyword(), query.state(), query.pageNo(), query.pageSize());
        int count = testpaperRepository.count(query.keyword(), query.state());

        Map<String, Object> result = new HashMap<>();
        result.put("list", list.stream().map(this::toTestpaperMap).collect(Collectors.toList()));
        result.put("total", count);
        result.put("pageNo", query.pageNo());
        result.put("pageSize", query.pageSize());
        return result;
    }

    private Map<String, Object> toTestpaperMap(TestpaperAggregate testpaper) {
        Map<String, Object> map = new HashMap<>();
        map.put("id", testpaper.getId());
        map.put("title", testpaper.getTitle());
        map.put("description", testpaper.getDescription());
        map.put("state", testpaper.getState());
        map.put("totalScore", testpaper.getTotalScore());
        map.put("submitCount", testpaper.getSubmitCount());
        return map;
    }

    @Override
    public TestpaperDetailVO getTestpaperDetail(Long id) {
        TestpaperAggregate testpaper = testpaperRepository.findById(id)
            .orElseThrow(() -> new CommunityBusinessException("试卷不存在"));

        List<TestpaperQuestion> questions = testpaperQuestionRepository.findByTestpaperIdOrderBySort(id.toString());
        List<TestpaperDetailVO.QuestionVO> questionVOList = questions.stream()
                .map(q -> new TestpaperDetailVO.QuestionVO(
                        Long.parseLong(q.getId()),
                        q.getQuestionName(),
                        q.getQuestionType(),
                        q.getScore(),
                        q.getRightAnswer(),
                        parseOptions(q.getOptionContent()),
                        q.getSort() != null ? q.getSort() : 0
                ))
                .toList();

        return new TestpaperDetailVO(
                testpaper.getId(),
                testpaper.getTitle(),
                testpaper.getDescription(),
                testpaper.getTotalScore() != null ? testpaper.getTotalScore() : 100,
                testpaper.getPassScore() != null ? testpaper.getPassScore() : 60,
                testpaper.getTimeLimit() != null ? testpaper.getTimeLimit() : 0,
                testpaper.getIsShuffle() != null ? testpaper.getIsShuffle() : 0,
                testpaper.getShowAnswer() != null ? testpaper.getShowAnswer() : 1,
                testpaper.getState() != null ? testpaper.getState() : 1,
                testpaper.getAnswerShowMode() != null ? testpaper.getAnswerShowMode() : 0,
                testpaper.getSeeAllScore() != null ? testpaper.getSeeAllScore() : 1,
                testpaper.getBackgroundPhoto(),
                testpaper.getSubmitCount() != null ? testpaper.getSubmitCount() : 0,
                testpaper.getCreateBy(),
                null,
                testpaper.getCreateTime(),
                questionVOList,
                false,
                null
        );
    }

    @Override
    public TestpaperDetailVO previewTestpaper(Long id, String userId) {
        TestpaperDetailVO detail = getTestpaperDetail(id);
        // 检查权限
        if (!hasAccess(id, userId)) {
            throw new CommunityBusinessException("您没有权限访问此试卷");
        }
        // 不显示答案
        return detail.filterAnswer(false);
    }

    @Override
    public TestpaperDetailVO editTestpaper(Long id, String userId) {
        TestpaperDetailVO detail = getTestpaperDetail(id);
        // 检查是否是创建者或管理员
        if (!"1".equals(userId) && !userId.equals(detail.createBy())) {
            throw new CommunityBusinessException("您没有权限编辑此试卷");
        }
        // 显示答案
        return detail.filterAnswer(true);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveTestpaper(TestpaperSaveDTO dto, String userId, String userName) {
        LocalDateTime now = LocalDateTime.now();
        TestpaperAggregate testpaper = new TestpaperAggregate();
        testpaper.setTitle(dto.title());
        testpaper.setDescription(dto.description());
        testpaper.setTotalScore(dto.totalScore() != null ? dto.totalScore() : 100);
        testpaper.setPassScore(dto.passScore() != null ? dto.passScore() : 60);
        testpaper.setTimeLimit(dto.timeLimit() != null ? dto.timeLimit() : 0);
        testpaper.setIsShuffle(dto.isShuffle() != null ? dto.isShuffle() : 0);
        testpaper.setShowAnswer(dto.showAnswer() != null ? dto.showAnswer() : 1);
        testpaper.setAnswerShowMode(dto.answerShowMode() != null ? dto.answerShowMode() : 0);
        testpaper.setSeeAllScore(dto.seeAllScore() != null ? dto.seeAllScore() : 1);
        testpaper.setBackgroundPhoto(dto.backgroundPhoto());
        testpaper.setRemindMode(dto.remindMode());
        testpaper.setRemindTime(dto.remindTime() != null ? dto.remindTime() : 30);
        testpaper.setScoreGrade(dto.scoreGrade());
        testpaper.setAuthAllUser(dto.authAllUser() != null ? dto.authAllUser() : 1);

        // 处理权限用户列表
        if (dto.authUsers() != null && !dto.authUsers().isEmpty()) {
            try {
                testpaper.setAuthUserIds(objectMapper.writeValueAsString(dto.authUsers()));
            } catch (JsonProcessingException e) {
                log.error("序列化权限用户失败", e);
            }
        }

        if (dto.id() != null) {
            // 更新已有试卷
            TestpaperAggregate existing = testpaperRepository.findById(dto.id())
                .orElseThrow(() -> new CommunityBusinessException("试卷不存在"));
            // 检查是否可以修改
            if (existing.getState() > 1) {
                throw new CommunityBusinessException("已发布的试卷不能修改");
            }
            testpaper.setId(dto.id());
            testpaper.setCreateBy(existing.getCreateBy());
            testpaper.setCreateTime(existing.getCreateTime());
            testpaper.setUpdateBy(userId);
            testpaper.setUpdateTime(now);
            testpaper.setState(existing.getState());
            testpaper.setSubmitCount(existing.getSubmitCount());
            testpaperRepository.save(testpaper);

            // 删除题目
            if (dto.deletedQuestionIds() != null && !dto.deletedQuestionIds().isEmpty()) {
                testpaperQuestionRepository.batchDelete(dto.deletedQuestionIds(), userId);
            }
        } else {
            // 新建试卷
            testpaper.setState(1); // 未发布
            testpaper.setSubmitCount(0);
            testpaper.setCreateBy(userId);
            testpaper.setCreateTime(now);
            testpaper.setUpdateBy(userId);
            testpaper.setUpdateTime(now);
            testpaperRepository.save(testpaper);
        }

        // 保存题目
        if (dto.questions() != null && !dto.questions().isEmpty()) {
            List<TestpaperQuestion> questions = new ArrayList<>();
            for (int i = 0; i < dto.questions().size(); i++) {
                TestpaperSaveDTO.QuestionDTO qdto = dto.questions().get(i);
                TestpaperQuestion question = new TestpaperQuestion();
                question.setTestpaperId(testpaper.getId().toString());
                question.setQuestionName(qdto.questionName());
                question.setQuestionType(qdto.questionType());
                question.setScore(qdto.score() != null ? qdto.score() : 10);
                question.setRightAnswer(qdto.rightAnswer());
                question.setOptionContent(serializeOptions(qdto.optionContent()));
                question.setSort(qdto.sort() != null ? qdto.sort() : i + 1);
                question.setCreateBy(Long.parseLong(userId));
                question.setCreateTime(now);
                questions.add(question);
            }
            testpaperQuestionRepository.batchSave(questions);
        }

        return testpaper.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteTestpaper(Long id, String userId) {
        if (!hasAccess(id, userId)) {
            throw new CommunityBusinessException("您没有权限删除此试卷");
        }
        TestpaperAggregate testpaper = testpaperRepository.findById(id)
            .orElseThrow(() -> new CommunityBusinessException("试卷不存在"));
        if (testpaper.getState() == 4) {
            throw new CommunityBusinessException("已结束的试卷不能删除");
        }

        testpaperRepository.deleteById(id);
        testpaperQuestionRepository.deleteByTestpaperId(id.toString(), userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void publishTestpaper(Long id, String userId) {
        TestpaperAggregate testpaper = testpaperRepository.findById(id)
            .orElseThrow(() -> new CommunityBusinessException("试卷不存在"));
        if (testpaper.getState() != 1) {
            throw new CommunityBusinessException("只有未发布的试卷才能发布");
        }
        // 检查是否有题目
        List<TestpaperQuestion> questions = testpaperQuestionRepository.findByTestpaperId(id.toString());
        if (questions.isEmpty()) {
            throw new CommunityBusinessException("试卷必须包含题目才能发布");
        }
        testpaperRepository.updateState(id, 2);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void closeTestpaper(Long id, String userId) {
        TestpaperAggregate testpaper = testpaperRepository.findById(id)
            .orElseThrow(() -> new CommunityBusinessException("试卷不存在"));
        if (testpaper.getState() == 4) {
            throw new CommunityBusinessException("试卷已结束");
        }
        testpaperRepository.updateState(id, 4);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void submitAnswer(AnswerSubmitDTO dto, String userId, String userName) {
        // 检查权限
        if (!hasAccess(dto.testpaperId(), userId)) {
            throw new CommunityBusinessException("您没有权限参与此试卷");
        }

        // 检查试卷状态
        TestpaperAggregate testpaper = testpaperRepository.findById(dto.testpaperId())
            .orElseThrow(() -> new CommunityBusinessException("试卷不存在"));
        if (testpaper.getState() != 2 && testpaper.getState() != 3) {
            throw new CommunityBusinessException("试卷未发布或已结束");
        }

        // 检查是否已提交
        boolean alreadySubmitted = testpaperRepository.hasUserSubmitted(dto.testpaperId().toString(), userId);
        if (alreadySubmitted) {
            throw new CommunityBusinessException("您已提交过答案，不能重复提交");
        }

        // 获取题目信息用于评分
        List<TestpaperQuestion> questions = testpaperQuestionRepository.findByTestpaperIdOrderBySort(dto.testpaperId().toString());
        Map<Long, TestpaperQuestion> questionMap = new HashMap<>();
        for (TestpaperQuestion q : questions) {
            questionMap.put(Long.parseLong(q.getId()), q);
        }

        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> answers = new ArrayList<>();
        int totalScore = 0;

        for (AnswerSubmitDTO.AnswerItemDTO item : dto.answers()) {
            TestpaperQuestion question = questionMap.get(item.questionId());
            if (question == null) continue;

            Map<String, Object> answer = new HashMap<>();
            answer.put("testpaperId", dto.testpaperId().toString());
            answer.put("questionId", item.questionId().toString());
            answer.put("userId", userId);
            answer.put("userName", userName);
            answer.put("userAnswer", item.answer());
            answer.put("answerDate", now);

            String rightAnswer = question.getRightAnswer();
            boolean isCorrect = checkAnswer(rightAnswer, item.answer(), question.getQuestionType());
            answer.put("isCorrect", isCorrect ? "1" : "0");

            int score = isCorrect ? question.getScore() : 0;
            answer.put("score", score);
            totalScore += score;

            answers.add(answer);
        }

        // 批量保存答案
        testpaperUserAnswerService.batchSaveAnswers(answers);

        // 更新用户总分
        testpaperUserAnswerService.updateUserTotalScore(
                dto.testpaperId().toString(), userId, totalScore, now);

        // 增加提交人数
        testpaperRepository.incrementSubmitCount(dto.testpaperId().toString());
    }

    @Override
    public List<UserAnswerVO> getUserAnswer(Long testpaperId, String userId, boolean showAnswer) {
        if (!hasAccess(testpaperId, userId)) {
            throw new CommunityBusinessException("您没有权限查看此试卷");
        }

        TestpaperDetailVO detail = getTestpaperDetail(testpaperId);

        // 判断是否显示答案
        boolean canShowAnswer = showAnswer;
        if (!canShowAnswer && detail.answerShowMode() == 1) {
            // 结束后显示答案模式，检查试卷是否结束
            if (detail.state() != 4) {
                canShowAnswer = false;
            } else {
                canShowAnswer = true;
            }
        }

        // 获取用户答案
        List<Map<String, Object>> userAnswers = testpaperUserAnswerService.findUserAnswers(
                testpaperId.toString(), userId);
        Map<String, Map<String, Object>> userAnswerMap = new HashMap<>();
        for (Map<String, Object> ua : userAnswers) {
            userAnswerMap.put(ua.get("questionId").toString(), ua);
        }

        // 构建结果
        List<UserAnswerVO> result = new ArrayList<>();
        for (TestpaperDetailVO.QuestionVO q : detail.questions()) {
            Map<String, Object> ua = userAnswerMap.get(q.id().toString());
            result.add(new UserAnswerVO(
                    q.id(),
                    q.id().toString(),
                    q.questionName(),
                    q.questionType(),
                    q.optionContent(),
                    canShowAnswer ? q.rightAnswer() : null,
                    ua != null ? (String) ua.get("userAnswer") : null,
                    q.score(),
                    ua != null ? ((Number) ua.get("score")).intValue() : null,
                    ua != null ? "1".equals(ua.get("isCorrect")) : null
            ));
        }
        return result;
    }

    @Override
    public UserRankingVO getUserRanking(Long testpaperId, String userId, int pageNo, int pageSize) {
        TestpaperAggregate testpaper = testpaperRepository.findById(testpaperId)
            .orElseThrow(() -> new CommunityBusinessException("试卷不存在"));

        // 非管理员且设置不可见排名
        if (!"1".equals(userId) && testpaper.getSeeAllScore() == 0) {
            throw new CommunityBusinessException("此试卷不允许查看排名");
        }

        int offset = (pageNo - 1) * pageSize;
        List<Map<String, Object>> rankings = testpaperUserAnswerService.findUserRanking(
                testpaperId.toString(), offset, pageSize);

        // 获取用户自己的排名
        int userRanking = 0;
        int userScore = 0;
        List<Map<String, Object>> allRankings = testpaperUserAnswerService.findUserRanking(
                testpaperId.toString(), 0, Integer.MAX_VALUE);
        for (int i = 0; i < allRankings.size(); i++) {
            Map<String, Object> r = allRankings.get(i);
            if (userId.equals(r.get("userId"))) {
                userRanking = i + 1;
                userScore = ((Number) r.get("totalScore")).intValue();
                break;
            }
        }

        // 解析分数等级
        List<Map<String, Object>> scoreGrades = parseScoreGrades(testpaper.getScoreGrade());

        List<UserRankingVO.RankingItemVO> rankingList = rankings.stream()
                .map(r -> {
                    String grade = getScoreGrade(scoreGrades, ((Number) r.get("totalScore")).intValue());
                    return new UserRankingVO.RankingItemVO(
                            (String) r.get("userId"),
                            (String) r.get("userName"),
                            ((Number) r.get("totalScore")).intValue(),
                            ((Number) r.get("ranking")).intValue(),
                            grade,
                            (LocalDateTime) r.get("submitTime")
                    );
                })
                .toList();

        int totalParticipants = testpaperUserAnswerService.countParticipants(testpaperId.toString());

        return new UserRankingVO(userRanking, userScore, totalParticipants, rankingList);
    }

    @Override
    public TestpaperStatisticsVO getTestpaperStatistics(Long testpaperId) {
        TestpaperDetailVO detail = getTestpaperDetail(testpaperId);

        // 获取所有答案
        List<Map<String, Object>> allAnswers = testpaperUserAnswerService.findAllUserAnswers(testpaperId.toString());

        // 统计每题的选项分布
        List<TestpaperStatisticsVO.QuestionStatisticsVO> questionStats = new ArrayList<>();
        for (TestpaperDetailVO.QuestionVO q : detail.questions()) {
            Map<String, Integer> optionCounts = new LinkedHashMap<>();
            if (q.optionContent() != null) {
                for (String opt : q.optionContent()) {
                    optionCounts.put(opt, 0);
                }
            }

            int totalAnswersForQuestion = 0;
            for (Map<String, Object> answer : allAnswers) {
                if (q.id().toString().equals(answer.get("questionId").toString())) {
                    totalAnswersForQuestion++;
                    String userAnswer = (String) answer.get("userAnswer");
                    if (userAnswer != null && q.optionContent() != null) {
                        String[] answers = userAnswer.split(",");
                        for (String a : answers) {
                            int idx = Integer.parseInt(a.trim());
                            if (idx >= 0 && idx < q.optionContent().size()) {
                                String option = q.optionContent().get(idx);
                                optionCounts.merge(option, 1, Integer::sum);
                            }
                        }
                    }
                }
            }

            Integer[] counts = optionCounts.values().toArray(new Integer[0]);
            questionStats.add(new TestpaperStatisticsVO.QuestionStatisticsVO(
                    q.id(), q.questionName(), q.questionType(), q.optionContent(), counts, totalAnswersForQuestion));
        }

        // 获取最新提交时间
        String lastSubmitTime = null;
        if (!allAnswers.isEmpty()) {
            LocalDateTime lastTime = allAnswers.stream()
                    .map(a -> (LocalDateTime) a.get("submitTime"))
                    .filter(Objects::nonNull)
                    .max(LocalDateTime::compareTo)
                    .orElse(null);
            if (lastTime != null) {
                lastSubmitTime = lastTime.toString();
            }
        }

        int participantCount = testpaperUserAnswerService.countParticipants(testpaperId.toString());

        return new TestpaperStatisticsVO(
                detail.title(),
                detail.totalScore(),
                participantCount,
                detail.submitCount(),
                lastSubmitTime,
                questionStats
        );
    }

    @Override
    public Map<String, Object> getMyInvolvedPage(TestpaperQueryDTO query, String userId) {
        int state = 2; // 已发布状态
        List<TestpaperAggregate> list = testpaperRepository.findMyInvolvedList(userId, state, query.pageNo(), query.pageSize());
        int count = testpaperRepository.countMyInvolved(userId, state);

        Map<String, Object> result = new HashMap<>();
        result.put("list", list.stream().map(this::toTestpaperMap).collect(Collectors.toList()));
        result.put("total", count);
        result.put("pageNo", query.pageNo());
        result.put("pageSize", query.pageSize());
        return result;
    }

    @Override
    public Map<String, Object> getMyAlreadyInvolvedPage(TestpaperQueryDTO query, String userId) {
        // 获取已提交的试卷
        List<TestpaperAggregate> allList = testpaperRepository.findMyInitiatedList(userId, 0, Integer.MAX_VALUE);
        List<Map<String, Object>> submitted = new ArrayList<>();
        for (TestpaperAggregate item : allList) {
            boolean submitted_ = testpaperRepository.hasUserSubmitted(item.getId().toString(), userId);
            if (submitted_) {
                submitted.add(toTestpaperMap(item));
            }
        }

        int total = submitted.size();
        int offset = query.offset();
        int end = Math.min(offset + query.pageSize(), total);
        List<Map<String, Object>> pageList = offset < total ? submitted.subList(offset, end) : List.of();

        Map<String, Object> result = new HashMap<>();
        result.put("list", pageList);
        result.put("total", total);
        result.put("pageNo", query.pageNo());
        result.put("pageSize", query.pageSize());
        return result;
    }

    @Override
    public Map<String, Object> getMyInitiatedPage(TestpaperQueryDTO query, String userId) {
        List<TestpaperAggregate> list = testpaperRepository.findMyInitiatedList(userId, query.pageNo(), query.pageSize());
        int count = testpaperRepository.countMyInitiated(userId);

        Map<String, Object> result = new HashMap<>();
        result.put("list", list.stream().map(this::toTestpaperMap).collect(Collectors.toList()));
        result.put("total", count);
        result.put("pageNo", query.pageNo());
        result.put("pageSize", query.pageSize());
        return result;
    }

    @Override
    public HomeStatisticsVO getHomeStatistics(String userId) {
        int myCreated = testpaperRepository.countMyInitiated(userId);
        int notSubmitted = testpaperRepository.countMyInvolved(userId, 2);
        int submitted = 0;

        // 获取已发布的试卷，检查哪些已提交
        List<TestpaperAggregate> myList = testpaperRepository.findMyInvolvedList(userId, 2, 0, Integer.MAX_VALUE);
        for (TestpaperAggregate item : myList) {
            boolean submitted_ = testpaperRepository.hasUserSubmitted(item.getId().toString(), userId);
            if (submitted_) {
                submitted++;
            }
        }

        return new HomeStatisticsVO(myCreated, notSubmitted, submitted);
    }

    @Override
    public boolean hasAccess(Long testpaperId, String userId) {
        if ("1".equals(userId)) {
            return true; // 管理员
        }
        return testpaperRepository.hasUserAccess(testpaperId.toString(), userId);
    }

    // ==================== 私有方法 ====================

    private List<String> parseOptions(String optionContent) {
        if (StrUtil.isBlank(optionContent)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(optionContent, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            log.error("解析选项失败: {}", optionContent, e);
            return List.of();
        }
    }

    private String serializeOptions(List<String> options) {
        if (options == null || options.isEmpty()) {
            return "[]";
        }
        try {
            return objectMapper.writeValueAsString(options);
        } catch (JsonProcessingException e) {
            log.error("序列化选项失败", e);
            return "[]";
        }
    }

    private boolean checkAnswer(String rightAnswer, String userAnswer, int questionType) {
        if (StrUtil.isBlank(rightAnswer) || StrUtil.isBlank(userAnswer)) {
            return false;
        }
        // 标准化答案：去空格、转小写、排序
        String[] right = normalizeAnswer(rightAnswer);
        String[] user = normalizeAnswer(userAnswer);

        if (right.length != user.length) {
            return false;
        }
        Arrays.sort(right);
        Arrays.sort(user);
        return Arrays.equals(right, user);
    }

    private String[] normalizeAnswer(String answer) {
        return Arrays.stream(answer.split(","))
                .map(String::trim)
                .filter(s -> StrUtil.isNotBlank(s))
                .toArray(String[]::new);
    }

    private List<Map<String, Object>> parseScoreGrades(String scoreGradeStr) {
        if (StrUtil.isBlank(scoreGradeStr)) {
            return List.of();
        }
        try {
            return objectMapper.readValue(scoreGradeStr, new TypeReference<List<Map<String, Object>>>() {});
        } catch (JsonProcessingException e) {
            log.error("解析分数等级失败: {}", scoreGradeStr, e);
            return List.of();
        }
    }

    private String getScoreGrade(List<Map<String, Object>> scoreGrades, int score) {
        if (scoreGrades == null || scoreGrades.isEmpty()) {
            return null;
        }
        for (Map<String, Object> grade : scoreGrades) {
            int num1 = ((Number) grade.get("num1")).intValue();
            int num2 = ((Number) grade.get("num2")).intValue();
            if (num1 <= score && num2 >= score) {
                return (String) grade.get("name");
            }
        }
        return null;
    }
}

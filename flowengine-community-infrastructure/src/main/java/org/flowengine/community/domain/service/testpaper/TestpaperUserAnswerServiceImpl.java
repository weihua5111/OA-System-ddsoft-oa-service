package org.flowengine.community.domain.service.testpaper;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.community.infrastructure.community.mapper.TestpaperUserAnswerMapper;
import org.flowengine.community.infrastructure.community.persistence.TestpaperUserAnswerPO;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 试卷用户答案服务实现（Infrastructure Domain Service）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TestpaperUserAnswerServiceImpl implements TestpaperUserAnswerService {

    private final TestpaperUserAnswerMapper testpaperUserAnswerMapper;

    @Override
    public int batchSaveAnswers(List<Map<String, Object>> answers) {
        if (answers == null || answers.isEmpty()) return 0;
        List<TestpaperUserAnswerPO> poList = new ArrayList<>();
        for (Map<String, Object> a : answers) {
            TestpaperUserAnswerPO po = new TestpaperUserAnswerPO();
            po.setTestpaperId((String) a.get("testpaperId"));
            po.setQuestionId((String) a.get("questionId"));
            po.setUserId((String) a.get("userId"));
            po.setUserName((String) a.get("userName"));
            po.setUserAnswer((String) a.get("userAnswer"));
            po.setIsCorrect((String) a.get("isCorrect"));
            po.setScore((Integer) a.get("score"));
            po.setAnswerDate((LocalDateTime) a.get("answerDate"));
            poList.add(po);
        }
        return testpaperUserAnswerMapper.batchInsertAnswers(poList);
    }

    @Override
    public List<Map<String, Object>> findUserAnswers(String testpaperId, String userId) {
        return testpaperUserAnswerMapper.selectUserAnswers(testpaperId, userId);
    }

    @Override
    public List<Map<String, Object>> findAllUserAnswers(String testpaperId) {
        return testpaperUserAnswerMapper.selectAllUserAnswers(testpaperId);
    }

    @Override
    public int deleteByUserId(String userId) {
        return testpaperUserAnswerMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TestpaperUserAnswerPO>()
            .eq(TestpaperUserAnswerPO::getUserId, userId));
    }

    @Override
    public int deleteByTestpaperId(String testpaperId) {
        return testpaperUserAnswerMapper.delete(new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<TestpaperUserAnswerPO>()
            .eq(TestpaperUserAnswerPO::getTestpaperId, testpaperId));
    }

    @Override
    public List<Map<String, Object>> findUserRanking(String testpaperId, int offset, int limit) {
        return testpaperUserAnswerMapper.selectUserRanking(testpaperId, offset, limit);
    }

    @Override
    public int countParticipants(String testpaperId) {
        return testpaperUserAnswerMapper.countParticipants(testpaperId);
    }

    @Override
    public void updateUserTotalScore(String testpaperId, String userId, Integer totalScore, LocalDateTime updateTime) {
        testpaperUserAnswerMapper.updateUserTotalScore(testpaperId, userId, totalScore, updateTime);
    }
}

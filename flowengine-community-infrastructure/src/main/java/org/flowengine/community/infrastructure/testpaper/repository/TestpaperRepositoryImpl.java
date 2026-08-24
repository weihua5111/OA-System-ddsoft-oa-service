package org.flowengine.community.infrastructure.testpaper.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.testpaper.TestpaperRepository;
import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperAggregate;
import org.flowengine.community.infrastructure.community.mapper.TestpaperMapper;
import org.flowengine.community.infrastructure.community.persistence.TestpaperPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 试卷仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class TestpaperRepositoryImpl implements TestpaperRepository {

    private final TestpaperMapper testpaperMapper;

    @Override
    public Optional<TestpaperAggregate> findById(Long id) {
        TestpaperPO po = testpaperMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<TestpaperAggregate> findList(String keyword, Integer state, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return testpaperMapper.selectTestpaperList(keyword, state, offset, pageSize)
            .stream().map(this::mapToDomain)
            .collect(Collectors.toList());
    }

    @Override
    public int count(String keyword, Integer state) {
        return testpaperMapper.selectTestpaperCount(keyword, state);
    }

    @Override
    public TestpaperAggregate save(TestpaperAggregate testpaper) {
        TestpaperPO po = toPO(testpaper);
        if (testpaper.getId() == null) {
            testpaperMapper.insert(po);
        } else {
            testpaperMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public void deleteById(Long id) {
        testpaperMapper.deleteTestpaper(id, null, LocalDateTime.now());
    }

    @Override
    public void updateState(Long id, Integer state) {
        testpaperMapper.updateTestpaperState(id, state, null, LocalDateTime.now());
    }

    @Override
    public List<TestpaperAggregate> findMyInvolvedList(String userId, Integer state, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return testpaperMapper.selectMyInvolvedList(userId, state, offset, pageSize)
            .stream().map(this::mapToDomain)
            .collect(Collectors.toList());
    }

    @Override
    public int countMyInvolved(String userId, Integer state) {
        return testpaperMapper.selectMyInvolvedCount(userId, state);
    }

    @Override
    public List<TestpaperAggregate> findMyInitiatedList(String userId, int pageNo, int pageSize) {
        int offset = (pageNo - 1) * pageSize;
        return testpaperMapper.selectMyInitiatedList(userId, offset, pageSize)
            .stream().map(this::mapToDomain)
            .collect(Collectors.toList());
    }

    @Override
    public int countMyInitiated(String userId) {
        return testpaperMapper.selectMyInitiatedCount(userId);
    }

    @Override
    public boolean hasUserAccess(String testpaperId, String userId) {
        return testpaperMapper.checkUserAccess(testpaperId, userId) > 0;
    }

    @Override
    public boolean hasUserSubmitted(String testpaperId, String userId) {
        return testpaperMapper.checkUserSubmitted(testpaperId, userId) > 0;
    }

    @Override
    public void incrementSubmitCount(String testpaperId) {
        testpaperMapper.incrementSubmitCount(testpaperId, LocalDateTime.now());
    }

    private TestpaperAggregate toDomain(TestpaperPO po) {
        TestpaperAggregate testpaper = new TestpaperAggregate();
        testpaper.setId(po.getId());
        testpaper.setTitle(po.getTitle());
        testpaper.setDescription(po.getDescription());
        testpaper.setTotalScore(po.getTotalScore());
        testpaper.setPassScore(po.getPassScore());
        testpaper.setTimeLimit(po.getTimeLimit());
        testpaper.setIsShuffle(po.getIsShuffle());
        testpaper.setShowAnswer(po.getShowAnswer());
        testpaper.setState(po.getState());
        testpaper.setAuthAllUser(po.getAuthAllUser());
        testpaper.setAuthUserIds(po.getAuthUserIds());
        testpaper.setAnswerShowMode(po.getAnswerShowMode());
        testpaper.setSeeAllScore(po.getSeeAllScore());
        testpaper.setBackgroundPhoto(po.getBackgroundPhoto());
        testpaper.setRemindMode(po.getRemindMode());
        testpaper.setRemindTime(po.getRemindTime());
        testpaper.setScoreGrade(po.getScoreGrade());
        testpaper.setSubmitCount(po.getSubmitCount());
        testpaper.setCreateBy(po.getCreateBy());
        testpaper.setCreateTime(po.getCreateTime());
        testpaper.setUpdateBy(po.getUpdateBy());
        testpaper.setUpdateTime(po.getUpdateTime());
        testpaper.setDelFlag(po.getDelFlag());
        return testpaper;
    }

    private TestpaperPO toPO(TestpaperAggregate testpaper) {
        TestpaperPO po = new TestpaperPO();
        po.setId(testpaper.getId());
        po.setTitle(testpaper.getTitle());
        po.setDescription(testpaper.getDescription());
        po.setTotalScore(testpaper.getTotalScore());
        po.setPassScore(testpaper.getPassScore());
        po.setTimeLimit(testpaper.getTimeLimit());
        po.setIsShuffle(testpaper.getIsShuffle());
        po.setShowAnswer(testpaper.getShowAnswer());
        po.setState(testpaper.getState());
        po.setAuthAllUser(testpaper.getAuthAllUser());
        po.setAuthUserIds(testpaper.getAuthUserIds());
        po.setAnswerShowMode(testpaper.getAnswerShowMode());
        po.setSeeAllScore(testpaper.getSeeAllScore());
        po.setBackgroundPhoto(testpaper.getBackgroundPhoto());
        po.setRemindMode(testpaper.getRemindMode());
        po.setRemindTime(testpaper.getRemindTime());
        po.setScoreGrade(testpaper.getScoreGrade());
        po.setSubmitCount(testpaper.getSubmitCount());
        po.setCreateBy(testpaper.getCreateBy());
        po.setCreateTime(testpaper.getCreateTime());
        po.setUpdateBy(testpaper.getUpdateBy());
        po.setUpdateTime(testpaper.getUpdateTime());
        po.setDelFlag(testpaper.getDelFlag());
        return po;
    }

    private TestpaperAggregate mapToDomain(java.util.Map<String, Object> map) {
        TestpaperAggregate testpaper = new TestpaperAggregate();
        testpaper.setId(Long.valueOf(String.valueOf(map.get("id"))));
        testpaper.setTitle(String.valueOf(map.get("title")));
        testpaper.setDescription(String.valueOf(map.get("description")));
        testpaper.setState(Integer.valueOf(String.valueOf(map.get("state"))));
        return testpaper;
    }
}

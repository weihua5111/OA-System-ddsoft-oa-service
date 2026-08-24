package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.QsExampaperRepository;
import org.flowengine.community.domain.model.community.aggregate.QsExampaper;
import org.flowengine.community.infrastructure.community.mapper.TestpaperMapper;
import org.flowengine.community.infrastructure.community.persistence.TestpaperPO;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 试卷仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class QsExampaperRepositoryImpl implements QsExampaperRepository {

    private final TestpaperMapper testpaperMapper;

    @Override
    public Optional<QsExampaper> findById(Long id) {
        TestpaperPO po = testpaperMapper.selectById(id);
        return Optional.ofNullable(po).map(this::toDomain);
    }

    @Override
    public List<Map<String, Object>> findList(String keyword, Integer state, int offset, int limit) {
        return testpaperMapper.selectTestpaperList(keyword, state, offset, limit);
    }

    @Override
    public int count(String keyword, Integer state) {
        return testpaperMapper.selectTestpaperCount(keyword, state);
    }

    @Override
    public Map<String, Object> findDetail(Long id) {
        return testpaperMapper.selectTestpaperDetail(id);
    }

    @Override
    public QsExampaper save(QsExampaper testpaper) {
        TestpaperPO po = toPO(testpaper);
        if (testpaper.getId() == null) {
            testpaperMapper.insert(po);
        } else {
            testpaperMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public int updateState(Long id, Integer state, String updateBy, LocalDateTime updateTime) {
        return testpaperMapper.updateTestpaperState(id, state, updateBy, updateTime);
    }

    @Override
    public int deleteById(Long id, String updateBy, LocalDateTime updateTime) {
        return testpaperMapper.deleteTestpaper(id, updateBy, updateTime);
    }

    @Override
    public List<Map<String, Object>> findMyInvolvedList(String userId, Integer state, int offset, int limit) {
        return testpaperMapper.selectMyInvolvedList(userId, state, offset, limit);
    }

    @Override
    public int countMyInvolved(String userId, Integer state) {
        return testpaperMapper.selectMyInvolvedCount(userId, state);
    }

    @Override
    public List<Map<String, Object>> findMyInitiatedList(String userId, int offset, int limit) {
        return testpaperMapper.selectMyInitiatedList(userId, offset, limit);
    }

    @Override
    public int countMyInitiated(String userId) {
        return testpaperMapper.selectMyInitiatedCount(userId);
    }

    @Override
    public boolean checkUserAccess(String testpaperId, String userId) {
        return testpaperMapper.checkUserAccess(testpaperId, userId) > 0;
    }

    @Override
    public boolean checkUserSubmitted(String testpaperId, String userId) {
        return testpaperMapper.checkUserSubmitted(testpaperId, userId) > 0;
    }

    @Override
    public int incrementSubmitCount(String testpaperId, LocalDateTime updateTime) {
        return testpaperMapper.incrementSubmitCount(testpaperId, updateTime);
    }

    private QsExampaper toDomain(TestpaperPO po) {
        if (po == null) return null;
        QsExampaper exampaper = new QsExampaper();
        exampaper.setId(po.getId());
        exampaper.setTitle(po.getTitle());
        exampaper.setDescription(po.getDescription());
        exampaper.setTotalScore(po.getTotalScore());
        exampaper.setPassScore(po.getPassScore());
        exampaper.setTimeLimit(po.getTimeLimit());
        exampaper.setIsShuffle(po.getIsShuffle());
        exampaper.setShowAnswer(po.getShowAnswer());
        exampaper.setState(po.getState());
        exampaper.setAuthAllUser(po.getAuthAllUser());
        exampaper.setAuthUserIds(po.getAuthUserIds());
        exampaper.setAnswerShowMode(po.getAnswerShowMode());
        exampaper.setSeeAllScore(po.getSeeAllScore());
        exampaper.setBackgroundPhoto(po.getBackgroundPhoto());
        exampaper.setRemindMode(po.getRemindMode());
        exampaper.setRemindTime(po.getRemindTime());
        exampaper.setScoreGrade(po.getScoreGrade());
        exampaper.setSubmitCount(po.getSubmitCount());
        exampaper.setCreateBy(po.getCreateBy());
        exampaper.setCreateTime(po.getCreateTime());
        exampaper.setUpdateBy(po.getUpdateBy());
        exampaper.setUpdateTime(po.getUpdateTime());
        exampaper.setDelFlag(po.getDelFlag());
        exampaper.setTenantCode(po.getTenantCode());
        return exampaper;
    }

    private TestpaperPO toPO(QsExampaper exampaper) {
        if (exampaper == null) return null;
        TestpaperPO po = new TestpaperPO();
        po.setId(exampaper.getId());
        po.setTitle(exampaper.getTitle());
        po.setDescription(exampaper.getDescription());
        po.setTotalScore(exampaper.getTotalScore());
        po.setPassScore(exampaper.getPassScore());
        po.setTimeLimit(exampaper.getTimeLimit());
        po.setIsShuffle(exampaper.getIsShuffle());
        po.setShowAnswer(exampaper.getShowAnswer());
        po.setState(exampaper.getState());
        po.setAuthAllUser(exampaper.getAuthAllUser());
        po.setAuthUserIds(exampaper.getAuthUserIds());
        po.setAnswerShowMode(exampaper.getAnswerShowMode());
        po.setSeeAllScore(exampaper.getSeeAllScore());
        po.setBackgroundPhoto(exampaper.getBackgroundPhoto());
        po.setRemindMode(exampaper.getRemindMode());
        po.setRemindTime(exampaper.getRemindTime());
        po.setScoreGrade(exampaper.getScoreGrade());
        po.setSubmitCount(exampaper.getSubmitCount());
        po.setCreateBy(exampaper.getCreateBy());
        po.setCreateTime(exampaper.getCreateTime());
        po.setUpdateBy(exampaper.getUpdateBy());
        po.setUpdateTime(exampaper.getUpdateTime());
        po.setDelFlag(exampaper.getDelFlag());
        po.setTenantCode(exampaper.getTenantCode());
        return po;
    }
}
package org.flowengine.community.domain.repository.testpaper;

import org.flowengine.community.domain.model.testpaper.aggregate.TestpaperAggregate;

import java.util.List;
import java.util.Optional;

/**
 * 试卷仓储接口
 */
public interface TestpaperRepository {

    Optional<TestpaperAggregate> findById(Long id);

    List<TestpaperAggregate> findList(String keyword, Integer state, int pageNo, int pageSize);

    int count(String keyword, Integer state);

    TestpaperAggregate save(TestpaperAggregate testpaper);

    void deleteById(Long id);

    void updateState(Long id, Integer state);

    List<TestpaperAggregate> findMyInvolvedList(String userId, Integer state, int pageNo, int pageSize);

    int countMyInvolved(String userId, Integer state);

    List<TestpaperAggregate> findMyInitiatedList(String userId, int pageNo, int pageSize);

    int countMyInitiated(String userId);

    boolean hasUserAccess(String testpaperId, String userId);

    boolean hasUserSubmitted(String testpaperId, String userId);

    void incrementSubmitCount(String testpaperId);
}

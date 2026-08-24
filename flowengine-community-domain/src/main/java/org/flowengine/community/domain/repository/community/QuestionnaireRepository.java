package org.flowengine.community.domain.repository.community;

import org.flowengine.community.domain.model.community.aggregate.Questionnaire;

import java.util.List;
import java.util.Optional;

/**
 * 问卷仓储接口
 */
public interface QuestionnaireRepository {

    Optional<Questionnaire> findById(Long id);

    List<Questionnaire> findList(String keyword, Integer state, String userId, int pageNo, int pageSize);

    int count(String keyword, Integer state, String userId);

    Questionnaire save(Questionnaire questionnaire);

    void deleteById(Long id);

    void updateState(Long id, String state);

    void incrementSubmittedCount(Long id);
}

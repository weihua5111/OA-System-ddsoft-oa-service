package org.flowengine.community.infrastructure.community.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.community.QsTypeRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 题型仓储实现
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Repository
@RequiredArgsConstructor
public class QsTypeRepositoryImpl implements QsTypeRepository {

    @Override
    public Optional<Map<String, Object>> findById(Long id) {
        return Optional.empty();
    }

    @Override
    public List<Map<String, Object>> findAll() {
        return List.of();
    }

    @Override
    public List<Map<String, Object>> findByStatus(String status) {
        return List.of();
    }

    @Override
    public List<Map<String, Object>> findList(int offset, int limit) {
        return List.of();
    }

    @Override
    public int count() {
        return 0;
    }
}

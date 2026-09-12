package org.flowengine.im.infrastructure.repository;

import org.flowengine.im.domain.model.entity.ImSensitiveWord;
import org.flowengine.im.domain.repository.ImSensitiveWordRepository;
import org.flowengine.im.infrastructure.mapper.ImSensitiveWordMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * IM敏感词仓储实现
 *
 * @author FlowEngine
 * @date 2026-09-12
 */
@Repository
public class ImSensitiveWordRepositoryImpl implements ImSensitiveWordRepository {

    private final ImSensitiveWordMapper sensitiveWordMapper;

    public ImSensitiveWordRepositoryImpl(ImSensitiveWordMapper sensitiveWordMapper) {
        this.sensitiveWordMapper = sensitiveWordMapper;
    }

    @Override
    public List<ImSensitiveWord> findAllEnabled() {
        return sensitiveWordMapper.selectList(null);
    }
}

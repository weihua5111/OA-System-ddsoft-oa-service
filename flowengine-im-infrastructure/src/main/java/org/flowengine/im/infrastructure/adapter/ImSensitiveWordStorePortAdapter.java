package org.flowengine.im.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImSensitiveWord;
import org.flowengine.im.domain.repository.ImSensitiveWordStorePort;
import org.flowengine.im.infrastructure.mapper.ImSensitiveWordMapper;
import org.springframework.stereotype.Repository;

import java.util.List;

/** 敏感词端口适配器。 */
@Repository
@RequiredArgsConstructor
public class ImSensitiveWordStorePortAdapter implements ImSensitiveWordStorePort {
    private final ImSensitiveWordMapper mapper;

    @Override public List<ImSensitiveWord> findAll() { return mapper.selectList(null); }
    @Override public ImSensitiveWord findById(Long id) { return mapper.selectById(id); }
    @Override public int insert(ImSensitiveWord word) { return mapper.insert(word); }
    @Override public int updateById(ImSensitiveWord word) { return mapper.updateById(word); }
    @Override public int deleteById(Long id) { return mapper.deleteById(id); }
}

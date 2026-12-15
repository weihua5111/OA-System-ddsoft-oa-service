package org.flowengine.im.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImSensitiveWord;
import org.flowengine.im.domain.repository.ImSensitiveWordStorePort;
import org.flowengine.im.infrastructure.mapper.ImSensitiveWordMapper;
import org.flowengine.im.infrastructure.persistence.converter.ImSensitiveWordConverter;
import org.flowengine.im.infrastructure.persistence.po.ImSensitiveWordPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.stream.Collectors;

/** 敏感词存储端口适配器（M4 im I1 批：BaseMapper 挂 PO，出入经转换器并回写 AUTO 主键）。 */
@Repository
@RequiredArgsConstructor
public class ImSensitiveWordStorePortAdapter implements ImSensitiveWordStorePort {
    private final ImSensitiveWordMapper mapper;

    @Override public List<ImSensitiveWord> findAll() {
        return mapper.selectList(null).stream()
                .map(ImSensitiveWordConverter::toDomain)
                .collect(Collectors.toList());
    }
    @Override public ImSensitiveWord findById(Long id) { return ImSensitiveWordConverter.toDomain(mapper.selectById(id)); }
    @Override public int insert(ImSensitiveWord word) {
        ImSensitiveWordPO po = ImSensitiveWordConverter.toPO(word);
        int rows = mapper.insert(po);
        word.setId(po.getId());
        return rows;
    }
    @Override public int updateById(ImSensitiveWord word) { return mapper.updateById(ImSensitiveWordConverter.toPO(word)); }
    @Override public int deleteById(Long id) { return mapper.deleteById(id); }
}

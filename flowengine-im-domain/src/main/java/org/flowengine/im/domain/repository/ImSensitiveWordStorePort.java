package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.entity.ImSensitiveWord;

import java.util.List;

/** 敏感词存储端口。 */
public interface ImSensitiveWordStorePort {
    List<ImSensitiveWord> findAll();
    ImSensitiveWord findById(Long id);
    int insert(ImSensitiveWord word);
    int updateById(ImSensitiveWord word);
    int deleteById(Long id);
}

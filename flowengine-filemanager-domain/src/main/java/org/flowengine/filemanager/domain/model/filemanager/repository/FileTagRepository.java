package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileTag;

import java.util.List;
import java.util.Optional;

/**
 * 20261115-chenweihua：P2-08 文件标签字典仓储接口。
 */
public interface FileTagRepository {

    List<FileTag> listAll();

    Optional<FileTag> findByName(String tagName);

    FileTag save(FileTag tag);

    int deleteById(Long id);
}
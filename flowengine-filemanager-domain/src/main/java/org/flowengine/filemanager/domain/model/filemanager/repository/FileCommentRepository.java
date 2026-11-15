package org.flowengine.filemanager.domain.model.filemanager.repository;

import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileComment;

import java.util.List;

/**
 * 20261115-chenweihua：P2-07 文件评论仓储接口。
 */
public interface FileCommentRepository {

    List<FileComment> listByFileId(Long fileId);

    FileComment save(FileComment comment);

    java.util.Optional<FileComment> findById(Long id);

    int deleteById(Long id);
}
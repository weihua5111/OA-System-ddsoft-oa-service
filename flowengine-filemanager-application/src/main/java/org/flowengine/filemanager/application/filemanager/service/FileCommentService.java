package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileComment;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileCommentRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 20261115-chenweihua：P2-07 文件评论服务（楼中楼 + @提及）。
 * 查看需文件可读权限；发表/删除需归属或编辑权限（删除仅限本人评论或文件所有者）。
 */
@Slf4j
@Service
public class FileCommentService {

    private final FileCommentRepository commentRepository;
    private final FeFileAuthShareService authShareService;

    public FileCommentService(FileCommentRepository commentRepository, FeFileAuthShareService authShareService) {
        this.commentRepository = commentRepository;
        this.authShareService = authShareService;
    }

    public List<FileComment> list(Long fileId, String userId) {
        if (!authShareService.canDownload(fileId, userId)) {
            throw new ServiceException("无权查看该文件评论");
        }
        return commentRepository.listByFileId(fileId);
    }

    @Transactional(rollbackFor = Exception.class)
    public FileComment add(Long fileId, Long parentId, String content, String atUsers, String userId) {
        if (content == null || content.isBlank()) {
            throw new ServiceException("评论内容不能为空");
        }
        if (!authShareService.canDownload(fileId, userId)) {
            throw new ServiceException("无权评论该文件");
        }
        FileComment comment = FileComment.builder()
                .fileId(fileId)
                .parentId(parentId)
                .content(content.trim())
                .atUsers(atUsers)
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateTime(LocalDateTime.now())
                .delFlag("0")
                .build();
        return commentRepository.save(comment);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(Long commentId, String userId, boolean isAdmin) {
        FileComment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new ServiceException("评论不存在"));
        // 仅本人评论或文件所有者/管理员可删
        boolean isAuthor = userId.equals(comment.getCreateBy());
        boolean isFileOwner = authShareService.canEdit(comment.getFileId(), userId, isAdmin);
        if (!isAuthor && !isFileOwner) {
            throw new ServiceException("无权删除该评论");
        }
        commentRepository.deleteById(commentId);
    }
}
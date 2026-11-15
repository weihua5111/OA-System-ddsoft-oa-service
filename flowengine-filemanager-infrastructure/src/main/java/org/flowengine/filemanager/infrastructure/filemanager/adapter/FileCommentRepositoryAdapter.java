package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileComment;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileCommentRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileCommentMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileCommentPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 20261115-chenweihua：P2-07 文件评论仓储适配器。
 */
@Component
@RequiredArgsConstructor
public class FileCommentRepositoryAdapter implements FileCommentRepository {

    private final FeFileCommentMapper commentMapper;

    @Override
    public List<FileComment> listByFileId(Long fileId) {
        return commentMapper.selectList(new LambdaQueryWrapper<FeFileCommentPO>()
                        .eq(FeFileCommentPO::getFileId, fileId)
                        .orderByAsc(FeFileCommentPO::getCreateTime))
                .stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public FileComment save(FileComment comment) {
        FeFileCommentPO po = toPO(comment);
        if (po.getId() == null) {
            commentMapper.insert(po);
        } else {
            commentMapper.updateById(po);
        }
        return toDomain(po);
    }

    @Override
    public Optional<FileComment> findById(Long id) {
        return Optional.ofNullable(commentMapper.selectById(id)).map(this::toDomain);
    }

    @Override
    public int deleteById(Long id) {
        return commentMapper.deleteById(id);
    }

    private FileComment toDomain(FeFileCommentPO po) {
        return FileComment.builder()
                .id(po.getId()).fileId(po.getFileId()).parentId(po.getParentId())
                .content(po.getContent()).atUsers(po.getAtUsers())
                .createBy(po.getCreateBy()).createTime(po.getCreateTime()).updateTime(po.getUpdateTime())
                .delFlag(po.getDelFlag()).tenantId(po.getTenantId())
                .build();
    }

    private FeFileCommentPO toPO(FileComment c) {
        FeFileCommentPO po = new FeFileCommentPO();
        po.setId(c.getId());
        po.setFileId(c.getFileId());
        po.setParentId(c.getParentId());
        po.setContent(c.getContent());
        po.setAtUsers(c.getAtUsers());
        po.setCreateBy(c.getCreateBy());
        po.setCreateTime(c.getCreateTime());
        po.setUpdateTime(c.getUpdateTime());
        po.setDelFlag(c.getDelFlag());
        po.setTenantId(c.getTenantId());
        return po;
    }
}
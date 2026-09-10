package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUploadSlice;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUploadSliceRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileUploadSliceMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileUploadSlicePO;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 文件分片上传记录仓储适配器实现
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class FileUploadSliceRepositoryAdapter implements FileUploadSliceRepository {

    private final FeFileUploadSliceMapper sliceMapper;

    @Override
    public FileUploadSlice save(FileUploadSlice slice) {
        FeFileUploadSlicePO po = convertToPO(slice);
        sliceMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public Optional<FileUploadSlice> findById(Long id) {
        FeFileUploadSlicePO po = sliceMapper.selectById(id);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public Optional<FileUploadSlice> findFirstByUploadId(String uploadId) {
        FeFileUploadSlicePO po = sliceMapper.selectFirstByUploadId(uploadId);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<FileUploadSlice> findByUploadId(String uploadId) {
        List<FeFileUploadSlicePO> pos = sliceMapper.selectByUploadId(uploadId);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public boolean deleteById(Long id) {
        return sliceMapper.deleteById(id) > 0;
    }

    @Override
    public int deleteByUploadId(String uploadId) {
        return sliceMapper.deleteByUploadId(uploadId);
    }

    @Override
    public boolean updateStatus(Long id, String status) {
        FeFileUploadSlicePO po = new FeFileUploadSlicePO();
        po.setId(id);
        po.setStatus(status);
        return sliceMapper.updateById(po) > 0;
    }

    @Override
    public boolean updateChunkUploaded(Long id, Integer chunkUploaded) {
        FeFileUploadSlicePO po = new FeFileUploadSlicePO();
        po.setId(id);
        po.setChunkUploaded(chunkUploaded);
        return sliceMapper.updateById(po) > 0;
    }

    @Override
    public int updateStatusByUploadId(String uploadId, String status) {
        return sliceMapper.updateStatusByUploadId(uploadId, status);
    }

    @Override
    public boolean update(FileUploadSlice slice) {
        FeFileUploadSlicePO po = convertToPO(slice);
        return sliceMapper.updateById(po) > 0;
    }

    @Override
    public int deleteExpiredByExpireTime(LocalDateTime expireTime) {
        // 使用 MyBatis-Plus 的 Lambda 查询删除过期记录
        return sliceMapper.delete(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FeFileUploadSlicePO>()
                .lt(FeFileUploadSlicePO::getExpireTime, expireTime)
        );
    }

    /**
     * PO 转 领域模型
     */
    private FileUploadSlice convertToDomain(FeFileUploadSlicePO po) {
        if (po == null) {
            return null;
        }
        return FileUploadSlice.builder()
                .id(po.getId())
                .uploadId(po.getUploadId())
                .fileName(po.getFileName())
                .fileSize(po.getFileSize())
                .fileSuffix(po.getFileSuffix())
                .fileType(po.getFileType())
                .sliceIndex(po.getSliceIndex())
                .sliceSize(po.getSliceSize())
                .slicePath(po.getSlicePath())
                .sliceHash(po.getSliceHash())
                .chunkTotal(po.getChunkTotal())
                .chunkUploaded(po.getChunkUploaded())
                .status(po.getStatus())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .expireTime(po.getExpireTime())
                .build();
    }

    /**
     * 领域模型 转 PO
     */
    private FeFileUploadSlicePO convertToPO(FileUploadSlice slice) {
        if (slice == null) {
            return null;
        }
        FeFileUploadSlicePO po = new FeFileUploadSlicePO();
        po.setId(slice.getId());
        po.setUploadId(slice.getUploadId());
        po.setFileName(slice.getFileName());
        po.setFileSize(slice.getFileSize());
        po.setFileSuffix(slice.getFileSuffix());
        po.setFileType(slice.getFileType());
        po.setSliceIndex(slice.getSliceIndex());
        po.setSliceSize(slice.getSliceSize());
        po.setSlicePath(slice.getSlicePath());
        po.setSliceHash(slice.getSliceHash());
        po.setChunkTotal(slice.getChunkTotal());
        po.setChunkUploaded(slice.getChunkUploaded());
        po.setStatus(slice.getStatus());
        po.setCreateBy(slice.getCreateBy());
        po.setCreateTime(slice.getCreateTime());
        po.setExpireTime(slice.getExpireTime());
        return po;
    }
}
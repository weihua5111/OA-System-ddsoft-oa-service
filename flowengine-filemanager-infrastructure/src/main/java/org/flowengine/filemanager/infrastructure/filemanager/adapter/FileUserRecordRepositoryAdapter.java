package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUserRecord;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUserRecordRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileUserRecordMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileUserRecordPO;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 用户文件记录仓储适配器实现
 *
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class FileUserRecordRepositoryAdapter implements FileUserRecordRepository {

    private final FeFileUserRecordMapper userRecordMapper;

    @Override
    public FileUserRecord save(FileUserRecord record) {
        FeFileUserRecordPO po = convertToPO(record);
        userRecordMapper.insert(po);
        return convertToDomain(po);
    }

    @Override
    public int saveBatch(List<FileUserRecord> records) {
        if (records == null || records.isEmpty()) {
            return 0;
        }
        List<FeFileUserRecordPO> pos = records.stream()
            .map(this::convertToPO)
            .toList();
        return userRecordMapper.insertBatch(pos);
    }

    @Override
    public Optional<FileUserRecord> findById(Long id) {
        FeFileUserRecordPO po = userRecordMapper.selectById(id);
        return Optional.ofNullable(po).map(this::convertToDomain);
    }

    @Override
    public List<FileUserRecord> findByUserIdAndType(String userId, int type) {
        List<FeFileUserRecordPO> pos = userRecordMapper.selectByUserAndType(userId, type, 0, 100);
        return pos.stream().map(this::convertToDomain).collect(Collectors.toList());
    }

    @Override
    public boolean existsByUserAndFileAndType(String userId, Long fileId, int type) {
        return userRecordMapper.countByUserAndFileAndType(userId, fileId, type) > 0;
    }

    @Override
    public boolean deleteById(Long id) {
        return userRecordMapper.deleteById(id) > 0;
    }

    @Override
    public int deleteByUserAndFileAndType(String userId, Long fileId, int type) {
        return userRecordMapper.deleteByUserAndFileAndType(userId, fileId, type);
    }

    @Override
    public int deleteByUserAndFileIdsAndType(String userId, List<Long> fileIds, int type) {
        if (fileIds == null || fileIds.isEmpty()) {
            return 0;
        }
        return userRecordMapper.deleteByUserAndFileIdsAndType(userId, fileIds, type);
    }

    @Override
    public FileUserRecord update(FileUserRecord record) {
        FeFileUserRecordPO po = convertToPO(record);
        userRecordMapper.updateById(po);
        return convertToDomain(po);
    }

    @Override
    public List<Long> findFavoriteFileIdsByUserId(String userId) {
        return userRecordMapper.selectFavoriteFileIdsByUserId(userId);
    }

    @Override
    public List<Long> findRecentFileIdsByUserId(String userId, int limit) {
        return userRecordMapper.selectRecentFileIdsByUserId(userId, limit);
    }

    @Override
    public int countByUserIdAndType(String userId, int type) {
        return userRecordMapper.countByUserAndType(userId, type);
    }

    @Override
    public List<Long> findCommonUseFileIdsByUserId(String userId) {
        return userRecordMapper.selectCommonUseFileIdsByUserId(userId);
    }

    @Override
    public int incrementAccessCount(String userId, Long fileId, int type) {
        return userRecordMapper.incrementAccessCount(userId, fileId, type);
    }

    @Override
    public int countRecentWithMinAccess(String userId, int minAccessCount) {
        // COUNT 理论上不会返回 null，但 XML 用 LEFT JOIN，
        // 保险起见对 null 兜 0，避免侧栏出现 null 计数
        Integer count = userRecordMapper.countRecentByMinAccess(userId, minAccessCount);
        return count == null ? 0 : count;
    }

    @Override
    public List<Map<String, Object>> findRecentListWithMinAccess(String userId, int offset, int limit, int minAccessCount) {
        return userRecordMapper.selectRecentListWithMinAccess(userId, offset, limit, minAccessCount);
    }

    @Override
    public List<Map<String, Object>> findAllRecentByUserId(String userId, int minAccessCount) {
        return userRecordMapper.selectAllRecentByUserId(userId, minAccessCount);
    }

    @Override
    public List<Map<String, Object>> findRecentListWithFile(String userId, int offset, int limit) {
        return userRecordMapper.selectRecentListWithFile(userId, offset, limit);
    }

    @Override
    public List<Map<String, Object>> findCommonUseListWithFile(String userId, int offset, int limit) {
        return userRecordMapper.selectCommonUseListWithFile(userId, offset, limit);
    }

    @Override
    public List<Map<String, Object>> findAllCommonUseByUserId(String userId) {
        return userRecordMapper.selectAllCommonUseByUserId(userId);
    }

    @Override
    public List<Map<String, Object>> findFavoriteListWithFile(String userId, int offset, int limit) {
        return userRecordMapper.selectFavoriteListWithFile(userId, offset, limit);
    }

    @Override
    public List<Map<String, Object>> findAllFavoriteByUserId(String userId) {
        return userRecordMapper.selectAllFavoriteByUserId(userId);
    }

    /**
     * PO 转 领域模型
     *
     * 开发时间：2026-09-07
     * 作者：chenweihua
     */
    private FileUserRecord convertToDomain(FeFileUserRecordPO po) {
        if (po == null) {
            return null;
        }
        return FileUserRecord.builder()
                .id(po.getId())
                .userId(po.getUserId())
                .fileId(po.getFileId())
                .fileName(po.getFileName())
                .fileType(po.getFileType())
                .type(po.getType())
                .accessCount(po.getAccessCount())
                .createTime(po.getCreateTime())
                .updateTime(po.getUpdateTime())
                .build();
    }

    /**
     * 领域模型 转 PO
     *
     * 开发时间：2026-09-07
     * 作者：chenweihua
     */
    private FeFileUserRecordPO convertToPO(FileUserRecord record) {
        if (record == null) {
            return null;
        }
        FeFileUserRecordPO po = new FeFileUserRecordPO();
        po.setId(record.getId());
        po.setUserId(record.getUserId());
        po.setFileId(record.getFileId());
        po.setFileName(record.getFileName());
        po.setFileType(record.getFileType());
        po.setType(record.getType());
        // 计数必须随模型一起落库，否则 update 会把已有计数写丢
        po.setAccessCount(record.getAccessCount());
        po.setCreateTime(record.getCreateTime());
        po.setUpdateTime(record.getUpdateTime());
        return po;
    }
}
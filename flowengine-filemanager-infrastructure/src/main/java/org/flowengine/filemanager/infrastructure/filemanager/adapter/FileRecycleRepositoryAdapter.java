package org.flowengine.filemanager.infrastructure.filemanager.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileRecycleRepository;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerRecycleMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerRecyclePO;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 文件回收站仓储适配器实现
 * 
 * 开发时间：2026-09-07
 * 作者：chenweihua
 * 职责：将领域模型转换为持久化模型，通过 Mapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class FileRecycleRepositoryAdapter implements FileRecycleRepository {

    private final FeFileManagerRecycleMapper recycleMapper;

    @Override
    public int deleteByFileId(Long fileId) {
        return recycleMapper.deleteByFileId(fileId);
    }

    @Override
    public Map<String, Object> selectByFileId(Long fileId) {
        FeFileManagerRecyclePO po = recycleMapper.selectByFileId(fileId);
        if (po == null) {
            return null;
        }
        Map<String, Object> result = new HashMap<>();
        result.put("id", po.getId());
        result.put("fileId", po.getFileId());
        result.put("fileName", po.getFileName());
        result.put("fileSize", po.getFileSize());
        result.put("fileType", po.getFileType());
        result.put("fileHref", po.getFileHref());
        result.put("fileFloor", po.getFileFloor());
        result.put("filePath", po.getFilePath());
        result.put("recycleTime", po.getRecycleTime());
        result.put("expireTime", po.getExpireTime());
        result.put("deleteBy", po.getDeleteBy());
        return result;
    }

    @Override
    public List<Map<String, Object>> selectRecycleList(String deleteBy, int offset, int pageSize) {
        return recycleMapper.selectRecycleList(deleteBy, offset, pageSize);
    }

    @Override
    public int selectRecycleCount(String deleteBy) {
        return recycleMapper.selectRecycleCount(deleteBy);
    }

    @Override
    public List<Map<String, Object>> selectAllRecycleRecords() {
        List<FeFileManagerRecyclePO> pos = recycleMapper.selectAllRecycleRecords();
        return pos.stream().map(this::convertToMap).collect(java.util.stream.Collectors.toList());
    }

    @Override
    public List<Map<String, Object>> selectRecycleListByUser(String deleteBy, int offset, int pageSize) {
        List<FeFileManagerRecyclePO> pos = recycleMapper.selectRecycleListByUser(deleteBy, offset, pageSize);
        return pos.stream().map(this::convertToMap).collect(java.util.stream.Collectors.toList());
    }

    private Map<String, Object> convertToMap(FeFileManagerRecyclePO po) {
        Map<String, Object> result = new HashMap<>();
        result.put("id", po.getId());
        result.put("fileId", po.getFileId());
        result.put("fileName", po.getFileName());
        result.put("fileSize", po.getFileSize());
        result.put("fileType", po.getFileType());
        result.put("fileHref", po.getFileHref());
        result.put("fileFloor", po.getFileFloor());
        result.put("filePath", po.getFilePath());
        result.put("recycleTime", po.getRecycleTime());
        result.put("expireTime", po.getExpireTime());
        result.put("deleteBy", po.getDeleteBy());
        return result;
    }

    @Override
    public int deleteAllRecycleRecords() {
        return recycleMapper.deleteAllRecycleRecords();
    }

    @Override
    public int deleteAllByUserId(String deleteBy) {
        return recycleMapper.deleteAllByUserId(deleteBy);
    }

    @Override
    public int insert(Map<String, Object> record) {
        FeFileManagerRecyclePO po = new FeFileManagerRecyclePO();
        po.setFileId((Long) record.get("fileId"));
        po.setFileName((String) record.get("fileName"));
        po.setFileSize((Long) record.get("fileSize"));
        po.setFileType((String) record.get("fileType"));
        po.setFileHref((String) record.get("fileHref"));
        po.setFileFloor((Integer) record.get("fileFloor"));
        po.setFilePath((String) record.get("filePath"));
        po.setRecycleTime((java.time.LocalDateTime) record.get("recycleTime"));
        po.setExpireTime((java.time.LocalDateTime) record.get("expireTime"));
        po.setDeleteBy((String) record.get("deleteBy"));
        return recycleMapper.insert(po);
    }

    @Override
    public int insertBatch(List<Map<String, Object>> records) {
        List<FeFileManagerRecyclePO> pos = records.stream().map(record -> {
            FeFileManagerRecyclePO po = new FeFileManagerRecyclePO();
            po.setFileId((Long) record.get("fileId"));
            po.setFileName((String) record.get("fileName"));
            po.setFileSize((Long) record.get("fileSize"));
            po.setFileType((String) record.get("fileType"));
            po.setFileHref((String) record.get("fileHref"));
            po.setFileFloor((Integer) record.get("fileFloor"));
            po.setFilePath((String) record.get("filePath"));
            po.setRecycleTime((java.time.LocalDateTime) record.get("recycleTime"));
            po.setExpireTime((java.time.LocalDateTime) record.get("expireTime"));
            po.setDeleteBy((String) record.get("deleteBy"));
            return po;
        }).collect(java.util.stream.Collectors.toList());
        return recycleMapper.insertBatch(pos);
    }

    @Override
    public int deleteExpired() {
        return recycleMapper.deleteExpired();
    }

    @Override
    public List<Map<String, Object>> selectExpired(int limit) {
        return recycleMapper.selectExpired(limit).stream()
            .map(this::convertToMap)
            .collect(java.util.stream.Collectors.toList());
    }

    @Override
    public int deleteById(Long id) {
        return recycleMapper.deleteById(id);
    }
}

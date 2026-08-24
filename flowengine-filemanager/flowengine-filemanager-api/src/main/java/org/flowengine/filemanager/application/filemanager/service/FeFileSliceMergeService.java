package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileManagerMapper;
import org.flowengine.filemanager.infrastructure.filemanager.mapper.FeFileUploadSliceMapper;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileManagerPO;
import org.flowengine.filemanager.infrastructure.filemanager.persistence.FeFileUploadSlicePO;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 20260330-分片上传合并服务
 */
@Slf4j
@Service
public class FeFileSliceMergeService {
    
    private final FeFileUploadSliceMapper sliceMapper;
    private final FeFileManagerMapper fileMapper;
    private final FeFileManagerEnhancedService enhancedService;

    public FeFileSliceMergeService(FeFileUploadSliceMapper sliceMapper,
                                 FeFileManagerMapper fileMapper,
                                 FeFileManagerEnhancedService enhancedService) {
        this.sliceMapper = sliceMapper;
        this.fileMapper = fileMapper;
        this.enhancedService = enhancedService;
    }

    private static final String SLICE_TEMP_DIR = "/tmp/flowengine/slices";

    /**
     * 20260330-合并分片并保存文件记录
     */
    public Long mergeAndSave(String uploadId, Long parentId, String userId, String userName) {
        FeFileUploadSlicePO first = sliceMapper.selectFirstByUploadId(uploadId);
        if (first == null) {
            return null;
        }

        List<FeFileUploadSlicePO> slices = sliceMapper.selectByUploadId(uploadId);
        slices.sort(Comparator.comparingInt(FeFileUploadSlicePO::getSliceIndex));

        try {
            Files.createDirectories(Paths.get(SLICE_TEMP_DIR));
        } catch (IOException e) {
            log.error("创建分片目录失败: {}", SLICE_TEMP_DIR, e);
            enhancedService.markMergeFailed(uploadId);
            return null;
        }
        String finalFileName = first.getFileName();
        File mergedFile = new File(SLICE_TEMP_DIR, finalFileName);

        try (OutputStream os = new FileOutputStream(mergedFile)) {
            for (FeFileUploadSlicePO slice : slices) {
                if (slice.getSlicePath() == null) {
                    continue;
                }
                File sliceFile = new File(slice.getSlicePath());
                if (sliceFile.exists()) {
                    Files.copy(sliceFile.toPath(), os);
                    sliceFile.delete();
                }
            }
        } catch (IOException e) {
            log.error("分片合并失败: uploadId={}", uploadId, e);
            enhancedService.markMergeFailed(uploadId);
            return null;
        }

        String dateDir = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String saveDir = "/tmp/flowengine/file/" + dateDir + "/";
        try {
            Files.createDirectories(Paths.get(saveDir));
            Path targetPath = Paths.get(saveDir, mergedFile.getName());
            Files.move(mergedFile.toPath(), targetPath, StandardCopyOption.REPLACE_EXISTING);

            String fileHref = "/fe/file/download/" + dateDir + "/" + mergedFile.getName();
            Long fileId = saveFileRecord(first, targetPath.toString(), fileHref, parentId, userId, userName);

            enhancedService.markMergeComplete(uploadId);
            sliceMapper.deleteByUploadId(uploadId);
            return fileId;
        } catch (IOException e) {
            log.error("文件保存失败: uploadId={}", uploadId, e);
            enhancedService.markMergeFailed(uploadId);
            return null;
        }
    }

    private Long saveFileRecord(FeFileUploadSlicePO first, String filePath, String fileHref, Long parentId, String userId, String userName) {
        FeFileManagerPO po = new FeFileManagerPO();
        po.setFileName(first.getFileName());
        po.setFileSize(first.getFileSize());
        po.setFileSuffix(first.getFileSuffix());
        po.setFileType(first.getFileType());
        po.setFilePath(filePath);
        po.setFileHref(fileHref);
        po.setFileParentId(parentId);
        po.setFileFloor(parentId == null ? 0 : 1);
        po.setVersionNum(1);
        po.setRecycleFlag("0");
        po.setDelFlag("0");
        po.setCreateBy(userId);
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateBy(userId);
        po.setUpdateTime(LocalDateTime.now());
        fileMapper.insert(po);
        return po.getId();
    }
}

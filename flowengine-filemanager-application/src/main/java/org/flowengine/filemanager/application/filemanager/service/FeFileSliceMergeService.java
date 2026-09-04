package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUploadSlice;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUploadSliceRepository;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 20260330-分片上传合并服务
 * 
 * 20260904-DDD整改：使用 Repository 接口替代直接依赖 Mapper
 */
@Slf4j
@Service
public class FeFileSliceMergeService {
    
    private final FileUploadSliceRepository sliceRepository;
    private final FileManagerRepository fileManagerRepository;
    private final FeFileManagerEnhancedService enhancedService;

    public FeFileSliceMergeService(FileUploadSliceRepository sliceRepository,
                                 FileManagerRepository fileManagerRepository,
                                 FeFileManagerEnhancedService enhancedService) {
        this.sliceRepository = sliceRepository;
        this.fileManagerRepository = fileManagerRepository;
        this.enhancedService = enhancedService;
    }

    private static final String SLICE_TEMP_DIR = "/tmp/flowengine/slices";

    /**
     * 20260330-合并分片并保存文件记录
     */
    public Long mergeAndSave(String uploadId, Long parentId, String userId, String userName) {
        Optional<FileUploadSlice> firstOpt = sliceRepository.findFirstByUploadId(uploadId);
        if (!firstOpt.isPresent()) {
            return null;
        }
        FileUploadSlice first = firstOpt.get();

        List<FileUploadSlice> slices = sliceRepository.findByUploadId(uploadId);
        slices.sort(Comparator.comparingInt(FileUploadSlice::getSliceIndex));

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
            for (FileUploadSlice slice : slices) {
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
            sliceRepository.deleteByUploadId(uploadId);
            return fileId;
        } catch (IOException e) {
            log.error("文件保存失败: uploadId={}", uploadId, e);
            enhancedService.markMergeFailed(uploadId);
            return null;
        }
    }

    private Long saveFileRecord(FileUploadSlice first, String filePath, String fileHref, Long parentId, String userId, String userName) {
        FileLibrary file = FileLibrary.builder()
                .fileName(first.getFileName())
                .fileSize(first.getFileSize())
                .fileSuffix(first.getFileSuffix())
                .fileType(first.getFileType())
                .filePath(filePath)
                .fileHref(fileHref)
                .fileParentId(parentId)
                .fileFloor(parentId == null ? 0 : 1)
                .versionNum(1)
                .recycleFlag("0")
                .delFlag("0")
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .build();
        
        FileLibrary savedFile = fileManagerRepository.save(file);
        return savedFile.getId();
    }
}

package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.helper.FileOperationHelper;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileUploadSlice;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileUploadSliceRepository;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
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
    // 20261005-chenweihua：文件存储端口，分片合并/落盘统一走存储抽象
    private final FileStorage fileStorage;
    // 20261005-陈伟华：层级/父路径推导，避免在本类重复硬编码层级规则
    private final FileOperationHelper fileOperationHelper;

    public FeFileSliceMergeService(FileUploadSliceRepository sliceRepository,
                                 FileManagerRepository fileManagerRepository,
                                 FeFileManagerEnhancedService enhancedService,
                                 FileStorage fileStorage,
                                 FileOperationHelper fileOperationHelper) {
        this.sliceRepository = sliceRepository;
        this.fileManagerRepository = fileManagerRepository;
        this.enhancedService = enhancedService;
        this.fileStorage = fileStorage;
        this.fileOperationHelper = fileOperationHelper;
    }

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

        String dateDir = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"));
        String saveDir = "/tmp/flowengine/file/" + dateDir + "/";
        fileStorage.ensureDir(saveDir);
        String finalFileName = first.getFileName();
        String targetPath = saveDir + finalFileName;

        // 20261005-chenweihua：顺序读取分片写入最终文件（等价原"先合并到临时目录再 move"），
        // 每片写完后删除，避免整体驻留内存。
        try (OutputStream os = fileStorage.openOutputStream(targetPath)) {
            for (FileUploadSlice slice : slices) {
                if (slice.getSlicePath() == null) {
                    continue;
                }
                if (fileStorage.exists(slice.getSlicePath())) {
                    try (InputStream is = fileStorage.open(slice.getSlicePath())) {
                        byte[] buffer = new byte[8192];
                        int bytesRead;
                        while ((bytesRead = is.read(buffer)) != -1) {
                            os.write(buffer, 0, bytesRead);
                        }
                    }
                    fileStorage.delete(slice.getSlicePath());
                }
            }
        } catch (IOException e) {
            log.error("分片合并失败: uploadId={}", uploadId, e);
            return null;
        }

        try {
            String fileHref = "/fe/file/download/" + dateDir + "/" + finalFileName;
            Long fileId = saveFileRecord(first, targetPath, fileHref, parentId, userId, userName);

            sliceRepository.deleteByUploadId(uploadId);
            return fileId;
        } catch (Exception e) {
            log.error("文件保存失败: uploadId={}", uploadId, e);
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
                // 20261005-陈伟华：层级与父路径按父节点推导，深层子目录不再被记成第 1 层
                .fileFloor(fileOperationHelper.resolveFloor(parentId))
                .fileParentPath(fileOperationHelper.resolveParentPath(parentId))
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

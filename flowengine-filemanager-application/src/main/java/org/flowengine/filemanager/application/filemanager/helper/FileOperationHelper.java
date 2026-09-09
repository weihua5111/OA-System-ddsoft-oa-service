package org.flowengine.filemanager.application.filemanager.helper;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.application.filemanager.dto.FeFileAuthGrantDTO;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileAuth;
import org.flowengine.filemanager.domain.model.filemanager.aggregate.FileLibrary;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileAuthRepository;
import org.flowengine.filemanager.domain.model.filemanager.repository.FileManagerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文件操作辅助类
 * 
 * 开发时间：2026-09-09
 * 作者：chenweihua
 * 
 * 职责：提供文件操作的通用方法，避免代码重复
 */
@Slf4j
@Service
public class FileOperationHelper {

    private final FileManagerRepository fileManagerRepository;
    private final FileAuthRepository fileAuthRepository;

    public FileOperationHelper(FileManagerRepository fileManagerRepository,
                               FileAuthRepository fileAuthRepository) {
        this.fileManagerRepository = fileManagerRepository;
        this.fileAuthRepository = fileAuthRepository;
    }

    /**
     * 创建文件夹
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 
     * @param folderName 文件夹名称
     * @param parentId 父目录ID
     * @param userId 用户ID
     * @param userName 用户名
     * @return 新创建的文件夹ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createFolder(String folderName, Long parentId, String userId, String userName) {
        FileLibrary folder = FileLibrary.builder()
                .fileName(folderName)
                .fileType("folder")
                .fileParentId(parentId)
                .fileFloor(parentId == null ? 0 : 1)
                .isPublic("0")
                .recycleFlag("0")
                .delFlag("0")
                .createBy(userId)
                .createTime(LocalDateTime.now())
                .updateBy(userId)
                .updateTime(LocalDateTime.now())
                .build();
        
        FileLibrary savedFolder = fileManagerRepository.save(folder);
        
        // 创建者自动拥有所有权限
        FileAuth auth = createOwnerAuth(savedFolder.getId(), userId, userName);
        fileAuthRepository.save(auth);
        
        return savedFolder.getId();
    }

    /**
     * 创建所有者权限
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 
     * @param fileId 文件ID
     * @param userId 用户ID
     * @param userName 用户名
     * @return 权限对象
     */
    public FileAuth createOwnerAuth(Long fileId, String userId, String userName) {
        return FileAuth.builder()
                .fileId(fileId)
                .authType("1")
                .authObjId(userId)
                .authObjName(userName)
                .authObjType("user")
                .readAuth("1")
                .downAuth("1")
                .editAuth("1")
                .delAuth("1")
                .createAuth("1")
                .ownerAuth("1")
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 批量创建权限
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 
     * @param fileId 文件ID
     * @param authGrants 权限授权列表
     */
    @Transactional(rollbackFor = Exception.class)
    public void batchCreateAuth(Long fileId, List<FeFileAuthGrantDTO> authGrants) {
        if (authGrants == null || authGrants.isEmpty()) {
            return;
        }
        
        List<FileAuth> authList = authGrants.stream()
            .map(g -> FileAuth.builder()
                .fileId(fileId)
                .authType("1")
                .authObjId(g.getAuthObjId())
                .authObjName(g.getAuthObjName())
                .authObjType(g.getAuthObjType())
                .readAuth(g.getReadAuth())
                .downAuth(g.getDownAuth())
                .editAuth(g.getEditAuth())
                .delAuth(g.getDelAuth())
                .createAuth(g.getCreateAuth())
                .ownerAuth("0")
                .createTime(LocalDateTime.now())
                .build())
            .toList();
        
        fileAuthRepository.insertBatch(authList);
    }

    /**
     * 从授权DTO创建权限对象
     * 
     * 开发时间：2026-09-09
     * 作者：chenweihua
     * 
     * @param fileId 文件ID
     * @param grant 授权DTO
     * @return 权限对象
     */
    public FileAuth createAuthFromGrant(Long fileId, FeFileAuthGrantDTO grant) {
        return FileAuth.builder()
                .fileId(fileId)
                .authType("1")
                .authObjId(grant.getAuthObjId())
                .authObjName(grant.getAuthObjName())
                .authObjType(grant.getAuthObjType())
                .readAuth(grant.getReadAuth())
                .downAuth(grant.getDownAuth())
                .editAuth(grant.getEditAuth())
                .delAuth(grant.getDelAuth())
                .createAuth(grant.getCreateAuth())
                .ownerAuth("0")
                .createTime(LocalDateTime.now())
                .build();
    }
}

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
     * 20261005-陈伟华-节点落位信息
     * 用不可变返回值承载推导出的层级与父路径，避免 Object[] 的强制类型转换与装箱拆箱
     *
     * @param floor 层级，根目录为 0，子节点为父层级 + 1
     * @param parentPath 父节点完整路径（不含自身文件名），根目录为 "/"
     */
    public record Placement(int floor, String parentPath) {
    }

    /**
     * 20261005-陈伟华-推导子节点的层级与父路径
     *
     * 背景：file_floor / file_parent_path 是可由 file_parent_id 链推导出的派生字段，
     * 但历史代码在 6 处写入点各自硬编码（parentId == null ? 0 : 1），
     * 导致任意深度子节点的 file_floor 都被记成 1，父目录权限递归在第 2 层即失效。
     *
     * @param parentId 父目录ID，为 null 表示挂在根目录下
     * @return 落位信息，可直接拆给 FileLibrary.builder()
     */
    public Placement resolvePlacement(Long parentId) {
        if (parentId == null) {
            return new Placement(0, "/");
        }
        var parentOpt = fileManagerRepository.findById(parentId);
        if (parentOpt.isEmpty()) {
            // 父节点不存在时按根目录处理：file_parent_id 由外键语义约束，
            // 这里不抛异常是为了不让「父节点被并发删掉」升级为写操作整体失败
            log.warn("父节点不存在，层级按根目录计算: parentId={}", parentId);
            return new Placement(0, "/");
        }
        var parent = parentOpt.get();
        int parentFloor = parent.getFileFloor() == null ? 0 : parent.getFileFloor();
        return new Placement(parentFloor + 1, buildFullPath(parent));
    }

    /**
     * 20261005-陈伟华-推导层级
     * 见 {@link #resolvePlacement(Long)}，仅取层级部分，避免调用方声明无用变量
     */
    public int resolveFloor(Long parentId) {
        return resolvePlacement(parentId).floor();
    }

    /**
     * 20261005-陈伟华-推导父路径
     * 见 {@link #resolvePlacement(Long)}，仅取父路径部分
     */
    public String resolveParentPath(Long parentId) {
        return resolvePlacement(parentId).parentPath();
    }

    /**
     * 20261005-陈伟华-拼接节点完整路径
     * 与 FileLibrary.getFullPath 的 '/' 分隔口径保持一致；
     * 父路径为空时按根目录处理，输出 "/名称" 而非 "名称"，避免与相对路径混淆
     */
    private String buildFullPath(FileLibrary node) {
        String parentPath = node.getFileParentPath();
        String prefix = (parentPath == null || parentPath.isEmpty()) ? "" : parentPath;
        return prefix + "/" + node.getFileName();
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
                // 20261005-陈伟华：层级与父路径由父节点推导，不再硬编码「非根即 1」
                .fileFloor(resolveFloor(parentId))
                .fileParentPath(resolveParentPath(parentId))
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

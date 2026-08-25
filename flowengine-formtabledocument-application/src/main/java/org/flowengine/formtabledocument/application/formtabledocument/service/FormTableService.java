package org.flowengine.formtabledocument.application.formtabledocument.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.mapper.FeFormTableDocMapper;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.mapper.FeFormTableUserMapper;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.mapper.FeFormTableContentMapper;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableDocPO;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableUserPO;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableContentPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 20260329-陈伟华-表格文档服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormTableService {

    private final FeFormTableDocMapper docMapper;
    private final FeFormTableUserMapper userMapper;
    private final FeFormTableContentMapper contentMapper;

    // ==================== 文档管理 ====================

    /**
     * 20260329-陈伟华-查询所有文档列表
     */
    public List<Map<String, Object>> findAllDocuments() {
        return docMapper.selectAllDocList();
    }

    /**
     * 20260329-陈伟华-获取文档详情(含权限和内容)
     */
    public Map<String, Object> getDocumentDetail(Long docId) {
        FeFormTableDocPO doc = docMapper.selectByDocId(docId);
        if (doc == null) {
            return null;
        }

        // 查询用户权限
        List<Map<String, Object>> permissions = userMapper.selectByDocId(docId);
        List<String> editUsers = new ArrayList<>();
        List<String> readUsers = new ArrayList<>();
        for (Map<String, Object> perm : permissions) {
            if ("1".equals(perm.get("editPermission"))) {
                editUsers.add((String) perm.get("userId"));
            }
            if ("1".equals(perm.get("readPermission"))) {
                readUsers.add((String) perm.get("userId"));
            }
        }
        doc.setEditUserIds(editUsers);
        doc.setReadUserIds(readUsers);

        // 查询文档内容
        FeFormTableContentPO content = contentMapper.selectByDocId(docId);

        return Map.of(
                "doc", doc,
                "permissions", permissions,
                "content", content != null ? content.getContent() : null
        );
    }

    /**
     * 20260329-陈伟华-保存文档(含创建和更新)
     */
    @Transactional(rollbackFor = Exception.class)
    public Long saveDocument(FeFormTableDocPO doc, List<FeFormTableUserPO> permissions, String userId) {
        LocalDateTime now = LocalDateTime.now();

        if (doc.getId() == null) {
            // 新增文档
            doc.setDelFlag("0");
            doc.setCreateBy(userId);
            doc.setCreateTime(now);
            doc.setUpdateBy(userId);
            doc.setUpdateTime(now);
            doc.setTenantCode("");
            docMapper.insertDoc(doc);

            // 保存用户权限
            if (permissions != null && !permissions.isEmpty()) {
                for (FeFormTableUserPO perm : permissions) {
                    perm.setDocId(doc.getId());
                    perm.setDelFlag("0");
                    perm.setCreateBy(userId);
                    perm.setCreateTime(now);
                    perm.setUpdateBy(userId);
                    perm.setUpdateTime(now);
                    perm.setTenantCode("");
                }
                userMapper.batchInsertUserPermissions(permissions);
            }

            log.info("[FormTable] 创建文档成功 id={}, name={}, userId={}", doc.getId(), doc.getDocName(), userId);
        } else {
            // 更新文档
            doc.setUpdateBy(userId);
            doc.setUpdateTime(now);
            docMapper.updateDoc(doc);

            // 删除旧权限，添加新权限
            userMapper.deleteDocUsers(doc.getId());
            if (permissions != null && !permissions.isEmpty()) {
                for (FeFormTableUserPO perm : permissions) {
                    perm.setDocId(doc.getId());
                    perm.setDelFlag("0");
                    perm.setCreateBy(userId);
                    perm.setCreateTime(now);
                    perm.setUpdateBy(userId);
                    perm.setUpdateTime(now);
                    perm.setTenantCode("");
                }
                userMapper.batchInsertUserPermissions(permissions);
            }

            log.info("[FormTable] 更新文档成功 id={}, name={}, userId={}", doc.getId(), doc.getDocName(), userId);
        }

        return doc.getId();
    }

    /**
     * 20260329-陈伟华-删除文档
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDocument(Long docId) {
        // 删除用户权限
        userMapper.deleteDocUsers(docId);
        // 删除文档内容
        contentMapper.deleteContent(docId);
        // 删除文档
        return docMapper.deleteDoc(docId) > 0;
    }

    /**
     * 20260329-陈伟华-更新文档名称
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateDocumentName(Long docId, String docName, String userId) {
        FeFormTableDocPO doc = docMapper.selectByDocId(docId);
        if (doc == null) {
            return false;
        }
        doc.setDocName(docName);
        doc.setUpdateBy(userId);
        doc.setUpdateTime(LocalDateTime.now());
        return docMapper.updateDoc(doc) > 0;
    }

    // ==================== 文档内容管理 ====================

    /**
     * 20260329-陈伟华-获取文档内容
     */
    public FeFormTableContentPO getDocumentContent(Long docId, String userId) {
        // 校验用户权限
        Map<String, Object> permission = userMapper.selectUserDocPermission(docId, userId);
        if (permission == null) {
            throw new RuntimeException("没有权限访问此文档");
        }

        FeFormTableContentPO content = contentMapper.selectByDocId(docId);
        if (content == null) {
            // 自动创建空白内容
            content = new FeFormTableContentPO();
            content.setDocId(docId);
            content.setContent("{}");
            content.setDelFlag("0");
            content.setCreateBy(userId);
            content.setCreateTime(LocalDateTime.now());
            content.setUpdateBy(userId);
            content.setUpdateTime(LocalDateTime.now());
            content.setTenantCode("");
            contentMapper.insertContent(content);
        }

        return content;
    }

    /**
     * 20260329-陈伟华-保存文档内容
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveDocumentContent(Long docId, String content, String userId) {
        // 校验用户编辑权限
        Map<String, Object> permission = userMapper.selectUserDocPermission(docId, userId);
        if (permission == null || !"1".equals(permission.get("editPermission"))) {
            throw new RuntimeException("没有编辑权限");
        }

        FeFormTableContentPO existing = contentMapper.selectByDocId(docId);
        if (existing == null) {
            // 新增内容
            FeFormTableContentPO newContent = new FeFormTableContentPO();
            newContent.setDocId(docId);
            newContent.setContent(content);
            newContent.setDelFlag("0");
            newContent.setCreateBy(userId);
            newContent.setCreateTime(LocalDateTime.now());
            newContent.setUpdateBy(userId);
            newContent.setUpdateTime(LocalDateTime.now());
            newContent.setTenantCode("");
            return contentMapper.insertContent(newContent) > 0;
        } else {
            // 更新内容
            existing.setContent(content);
            existing.setUpdateBy(userId);
            existing.setUpdateTime(LocalDateTime.now());
            return contentMapper.updateContent(existing) > 0;
        }
    }

    // ==================== 权限管理 ====================

    /**
     * 20260329-陈伟华-查询用户文档权限列表
     */
    public List<Map<String, Object>> findUserDocumentPermissions(String userId) {
        return userMapper.selectByUserId(userId);
    }

    /**
     * 20260329-陈伟华-校验用户是否有编辑权限
     */
    public boolean hasEditPermission(Long docId, String userId) {
        Map<String, Object> permission = userMapper.selectUserDocPermission(docId, userId);
        return permission != null && "1".equals(permission.get("editPermission"));
    }

    /**
     * 20260329-陈伟华-校验用户是否有只读权限
     */
    public boolean hasReadPermission(Long docId, String userId) {
        Map<String, Object> permission = userMapper.selectUserDocPermission(docId, userId);
        return permission != null && "1".equals(permission.get("readPermission"));
    }
}

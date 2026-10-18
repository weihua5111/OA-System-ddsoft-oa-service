package org.flowengine.formtabledocument.application.formtabledocument.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.exception.BusinessException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.formtabledocument.application.formtabledocument.dto.FormTableDocDetailVO;
import org.flowengine.formtabledocument.application.formtabledocument.dto.FormTableDocSaveDTO;
import org.flowengine.formtabledocument.application.formtabledocument.service.FormTableDocAppService;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.mapper.FeFormTableContentMapper;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.mapper.FeFormTableDocMapper;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.mapper.FeFormTableUserMapper;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableContentPO;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableDocPO;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableUserPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 表格文档应用服务实现
 * <p>
 * 遵循 DDD 架构：
 * - 实现 Application Service 接口
 * - 持有 Infrastructure 层的 Mapper（数据访问）
 * - 不直接暴露 Domain 层实体给 API 层
 * </p>
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormTableDocAppServiceImpl implements FormTableDocAppService {

    private final FeFormTableDocMapper docMapper;
    private final FeFormTableUserMapper userMapper;
    private final FeFormTableContentMapper contentMapper;

    @Override
    public List<Map<String, Object>> findAllDocuments() {
        return docMapper.selectAllDocList();
    }

    @Override
    public FormTableDocDetailVO getDocumentDetail(Long docId) {
        FeFormTableDocPO doc = docMapper.selectByDocId(docId);
        if (doc == null) {
            return null;
        }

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

        FeFormTableContentPO content = contentMapper.selectByDocId(docId);

        FormTableDocDetailVO vo = new FormTableDocDetailVO();
        vo.setDoc(doc);
        vo.setPermissions(permissions);
        vo.setContent(content != null ? content.getContent() : null);
        vo.setEditUserIds(editUsers);
        vo.setReadUserIds(readUsers);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long saveDocument(FormTableDocSaveDTO dto, String userId) {
        LocalDateTime now = LocalDateTime.now();

        if (dto.getDocId() == null) {
            FeFormTableDocPO doc = new FeFormTableDocPO();
            doc.setDocName(dto.getDocName());
            doc.setDocType(dto.getDocType());
            doc.setDelFlag("0");
            doc.setCreateBy(userId);
            doc.setCreateTime(now);
            doc.setUpdateBy(userId);
            doc.setUpdateTime(now);
            doc.setTenantCode("");
            docMapper.insertDoc(doc);

            if (dto.getPermissions() != null && !dto.getPermissions().isEmpty()) {
                List<FeFormTableUserPO> perms = dto.getPermissions().stream()
                        .map(p -> {
                            FeFormTableUserPO perm = new FeFormTableUserPO();
                            perm.setDocId(doc.getId());
                            perm.setUserId(p.getUserId());
                            perm.setEditPermission(p.getEditPermission());
                            perm.setReadPermission(p.getReadPermission());
                            perm.setDelFlag("0");
                            perm.setCreateBy(userId);
                            perm.setCreateTime(now);
                            perm.setUpdateBy(userId);
                            perm.setUpdateTime(now);
                            perm.setTenantCode("");
                            return perm;
                        }).toList();
                userMapper.batchInsertUserPermissions(perms);
            }

            log.info("[FormTableApp] 创建文档成功 id={}, name={}, userId={}", doc.getId(), doc.getDocName(), userId);
            return doc.getId();
        } else {
            FeFormTableDocPO doc = docMapper.selectByDocId(dto.getDocId());
            if (doc == null) {
                throw new BusinessException("文档不存在");
            }
            doc.setDocName(dto.getDocName());
            if (dto.getDocType() != null) {
                doc.setDocType(dto.getDocType());
            }
            doc.setUpdateBy(userId);
            doc.setUpdateTime(now);
            docMapper.updateDoc(doc);

            userMapper.deleteDocUsers(dto.getDocId());
            if (dto.getPermissions() != null && !dto.getPermissions().isEmpty()) {
                List<FeFormTableUserPO> perms = dto.getPermissions().stream()
                        .map(p -> {
                            FeFormTableUserPO perm = new FeFormTableUserPO();
                            perm.setDocId(dto.getDocId());
                            perm.setUserId(p.getUserId());
                            perm.setEditPermission(p.getEditPermission());
                            perm.setReadPermission(p.getReadPermission());
                            perm.setDelFlag("0");
                            perm.setCreateBy(userId);
                            perm.setCreateTime(now);
                            perm.setUpdateBy(userId);
                            perm.setUpdateTime(now);
                            perm.setTenantCode("");
                            return perm;
                        }).toList();
                userMapper.batchInsertUserPermissions(perms);
            }

            log.info("[FormTableApp] 更新文档成功 id={}, name={}, userId={}", doc.getId(), doc.getDocName(), userId);
            return doc.getId();
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteDocument(Long docId, String userId) {
        // R2-F-19：删除需编辑权限（owner/被授权编辑/管理员）
        FeFormTableDocPO doc = docMapper.selectByDocId(docId);
        if (doc == null) {
            throw new BusinessException("文档不存在");
        }
        assertManageable(doc, userId, true);
        userMapper.deleteDocUsers(docId);
        contentMapper.deleteContent(docId);
        return docMapper.deleteDoc(docId) > 0;
    }

    @Override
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

    @Override
    public FeFormTableContentPO getDocumentContent(Long docId, String userId) {
        Map<String, Object> permission = userMapper.selectUserDocPermission(docId, userId);
        if (permission == null) {
            throw new BusinessException("没有权限访问此文档");
        }

        FeFormTableContentPO content = contentMapper.selectByDocId(docId);
        if (content == null) {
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

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveDocumentContent(Long docId, String content, String userId) {
        Map<String, Object> permission = userMapper.selectUserDocPermission(docId, userId);
        if (permission == null || !"1".equals(permission.get("editPermission"))) {
            throw new BusinessException("没有编辑权限");
        }

        FeFormTableContentPO existing = contentMapper.selectByDocId(docId);
        if (existing == null) {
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
            existing.setContent(content);
            existing.setUpdateBy(userId);
            existing.setUpdateTime(LocalDateTime.now());
            return contentMapper.updateContent(existing) > 0;
        }
    }

    @Override
    public List<Map<String, Object>> findUserDocumentPermissions(String userId) {
        return userMapper.selectByUserId(userId);
    }

    @Override
    public boolean hasEditPermission(Long docId, String userId) {
        Map<String, Object> permission = userMapper.selectUserDocPermission(docId, userId);
        return permission != null && "1".equals(permission.get("editPermission"));
    }

    @Override
    public boolean hasReadPermission(Long docId, String userId) {
        Map<String, Object> permission = userMapper.selectUserDocPermission(docId, userId);
        return permission != null && "1".equals(permission.get("readPermission"));
    }

    @Override
    public byte[] exportDocument(Long docId, String userId) {
        FeFormTableDocPO doc = docMapper.selectByDocId(docId);
        if (doc == null) {
            throw new org.flowengine.common.exception.BusinessException("文档不存在");
        }
        // R2-F-19：导出需只读权限（owner/被授权只读/管理员）
        assertManageable(doc, userId, false);
        FeFormTableContentPO content = contentMapper.selectByDocId(docId);
        String json = "{}";
        if (content != null && content.getContent() != null) {
            json = content.getContent();
        }
        return json.getBytes();
    }

    @Override
    public Map<String, Object> shareDocument(Long docId, String userId) {
        FeFormTableDocPO doc = docMapper.selectByDocId(docId);
        if (doc == null) {
            throw new org.flowengine.common.exception.BusinessException("文档不存在");
        }
        // R2-F-19：分享需编辑权限（owner/被授权编辑/管理员）
        assertManageable(doc, userId, true);
        String token = java.util.UUID.randomUUID().toString();
        return Map.of(
                "shareToken", token,
                "shareUrl", "http://example.com/share/" + token,
                "expireTime", java.time.LocalDateTime.now().plusDays(7).toString()
        );
    }

    /**
     * R2-F-19：文档操作权限判定——owner(createBy)、被授权编辑/只读、管理员放行；needEdit=true 要求编辑权限，否则只读即可
     */
    private void assertManageable(FeFormTableDocPO doc, String userId, boolean needEdit) {
        if (LoginHelper.isAdmin()) {
            return;
        }
        if (doc.getCreateBy() != null && doc.getCreateBy().equals(userId)) {
            return;
        }
        if (needEdit ? hasEditPermission(doc.getId(), userId) : hasReadPermission(doc.getId(), userId)) {
            return;
        }
        throw new BusinessException("无权操作该文档");
    }
}

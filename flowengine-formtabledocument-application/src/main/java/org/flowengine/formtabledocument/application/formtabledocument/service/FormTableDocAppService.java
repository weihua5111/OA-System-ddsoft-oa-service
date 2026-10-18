package org.flowengine.formtabledocument.application.formtabledocument.service;

import org.flowengine.formtabledocument.application.formtabledocument.dto.FormTableDocDetailVO;
import org.flowengine.formtabledocument.application.formtabledocument.dto.FormTableDocSaveDTO;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableContentPO;

import java.util.List;
import java.util.Map;

/**
 * 表格文档应用服务接口
 * <p>
 * 遵循 DDD 架构：
 * - API 层（Controller）只依赖此接口，不直接感知 Domain 层
 * - 此接口由同模块的 impl 实现，负责业务流程编排
 * - Domain 层实体仅在实现内部使用
 * </p>
 *
 * @author 陈伟华
 */
public interface FormTableDocAppService {

    /**
     * 查询所有文档列表
     */
    List<Map<String, Object>> findAllDocuments();

    /**
     * 获取文档详情（含权限和内容）
     */
    FormTableDocDetailVO getDocumentDetail(Long docId);

    /**
     * 保存文档（创建或更新）
     */
    Long saveDocument(FormTableDocSaveDTO dto, String userId);

    /**
     * 删除文档（R2-F-19：需编辑权限/owner/管理员）
     */
    boolean deleteDocument(Long docId, String userId);

    /**
     * 更新文档名称
     */
    boolean updateDocumentName(Long docId, String docName, String userId);

    /**
     * 获取文档内容
     */
    FeFormTableContentPO getDocumentContent(Long docId, String userId);

    /**
     * 保存文档内容
     */
    boolean saveDocumentContent(Long docId, String content, String userId);

    /**
     * 查询用户文档权限列表
     */
    List<Map<String, Object>> findUserDocumentPermissions(String userId);

    /**
     * 校验用户是否有编辑权限
     */
    boolean hasEditPermission(Long docId, String userId);

    /**
     * 校验用户是否有只读权限
     */
    boolean hasReadPermission(Long docId, String userId);

    /**
     * 导出文档（R2-F-19：需只读权限/owner/管理员）
     */
    byte[] exportDocument(Long docId, String userId);

    /**
     * 分享文档（R2-F-19：需编辑权限/owner/管理员）
     */
    Map<String, Object> shareDocument(Long docId, String userId);
}

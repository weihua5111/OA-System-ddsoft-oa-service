package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.attachment.Attachment;
import java.util.List;
import java.util.Optional;

/**
 * 附件仓储接口
 * 
 * 定义附件的持久化操作聚合，遵循 DDD 仓储模式
 * 领域层定义接口，基础设施层负责实现
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public interface AttachmentRepository {

    /**
     * 保存附件
     * 
     * @param attachment 附件聚合根
     * @return 保存后的附件
     */
    Attachment save(Attachment attachment);

    /**
     * 更新附件
     * 
     * @param attachment 附件聚合根
     * @return 更新后的附件
     */
    Attachment update(Attachment attachment);

    /**
     * 根据ID查找附件
     * 
     * @param id 附件ID
     * @return 附件（如果存在）
     */
    Optional<Attachment> findById(Long id);

    /**
     * 根据文件ID查找附件
     * 
     * @param fileId 文件ID（UUID）
     * @return 附件（如果存在）
     */
    Optional<Attachment> findByFileId(String fileId);

    /**
     * 根据实例ID查找附件列表
     * 
     * @param instId 流程实例ID
     * @return 附件列表
     */
    List<Attachment> findByInstId(String instId);

    /**
     * 根据步骤ID查找附件列表
     * 
     * @param stepId 步骤ID
     * @return 附件列表
     */
    List<Attachment> findByStepId(String stepId);

    /**
     * 根据「实例ID + 步骤ID」查找附件列表（跨实例隔离后的正确口径）。
     *
     * <p>20261016-chenweihua：{@code fe_wf_attachment.step_id} 存的是 BPMN 节点 ID，
     * 所有流程实例共用同一个值。只按 stepId 查会把别的实例在该步骤下的附件一并返回，
     * 因此详情页这类同时持有 instId 与 stepId 的调用方必须走本方法。</p>
     *
     * @param instId 实例ID
     * @param stepId 步骤ID
     * @return 该实例该步骤下的附件列表，按上传时间倒序
     */
    List<Attachment> findByInstIdAndStepId(String instId, String stepId);

    /**
     * 根据上传者ID查找附件列表
     * 
     * @param uploaderId 上传者ID
     * @return 附件列表
     */
    List<Attachment> findByUploaderId(String uploaderId);

    /**
     * 逻辑删除附件
     * 
     * @param fileId 文件ID
     * @return 是否删除成功
     */
    boolean delete(String fileId);

    /**
     * 物理删除附件
     * 
     * @param fileId 文件ID
     * @return 是否删除成功
     */
    boolean physicalDelete(String fileId);

    /**
     * 根据文件URL查找附件
     * 
     * @param fileUrl 文件URL
     * @return 附件（如果存在）
     */
    Optional<Attachment> findByFileUrl(String fileUrl);

    /**
     * 批量保存附件
     * 
     * @param attachments 附件列表
     * @return 保存后的附件列表
     */
    List<Attachment> batchSave(List<Attachment> attachments);

    /**
     * 统计实例的附件数量
     * 
     * @param instId 流程实例ID
     * @return 附件数量
     */
    long countByInstId(String instId);
}

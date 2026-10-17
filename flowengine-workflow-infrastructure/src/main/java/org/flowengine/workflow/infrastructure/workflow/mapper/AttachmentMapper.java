package org.flowengine.workflow.infrastructure.workflow.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.AttachmentPO;
import java.util.List;

/**
 * 附件Mapper
 */
@Mapper
public interface AttachmentMapper extends BaseMapper<AttachmentPO> {

    /**
     * 修复 20260716：原本 selectByInstId 等方法只有接口声明、未配 XML 也没有 @Select 注解，
     * 运行时 MyBatis 找不到对应 SQL，抛 InvalidBoundStatement。
     * 与文件内 selectByFileId/selectByFileUrl 风格对齐，统一用 @Select 注解方式补齐。
     */
    @Select("SELECT id, file_id, inst_id, step_id, item_id, login_name, user_name, file_name, file_url, file_size, upload_time, del_flag " +
            "FROM fe_wf_attachment WHERE inst_id = #{instId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY upload_time DESC")
    List<AttachmentPO> selectByInstId(@Param("instId") String instId);

    @Select("SELECT id, file_id, inst_id, step_id, item_id, login_name, user_name, file_name, file_url, file_size, upload_time, del_flag " +
            "FROM fe_wf_attachment WHERE step_id = #{stepId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY upload_time DESC")
    List<AttachmentPO> selectByStepId(@Param("stepId") String stepId);

    @Select("SELECT id, file_id, inst_id, step_id, item_id, login_name, user_name, file_name, file_url, file_size, upload_time, del_flag " +
            "FROM fe_wf_attachment WHERE item_id = #{itemId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY upload_time DESC")
    List<AttachmentPO> selectByItemId(@Param("itemId") String itemId);

    /**
     * 20261016-chenweihua：按「实例 + 步骤」查询。
     *
     * <p>step_id 与意见表的 step_id 同理，存的是 BPMN 节点 ID，所有实例共用；
     * 只按 stepId 查会把别的流程实例在该步骤下的附件一并返回。详情页同时拿到了
     * instId 和 stepId，必须两个条件都带上。</p>
     */
    @Select("SELECT id, file_id, inst_id, step_id, item_id, login_name, user_name, file_name, file_url, file_size, upload_time, del_flag " +
            "FROM fe_wf_attachment WHERE inst_id = #{instId} AND step_id = #{stepId} " +
            "AND (del_flag = 0 OR del_flag IS NULL) ORDER BY upload_time DESC")
    List<AttachmentPO> selectByInstIdAndStepId(@Param("instId") String instId, @Param("stepId") String stepId);

    @Select("SELECT * FROM fe_wf_attachment WHERE file_id = #{fileId} AND (del_flag = 0 OR del_flag IS NULL)")
    AttachmentPO selectByFileId(@Param("fileId") String fileId);

    @Select("SELECT * FROM fe_wf_attachment WHERE file_url = #{fileUrl} AND (del_flag = 0 OR del_flag IS NULL) LIMIT 1")
    AttachmentPO selectByFileUrl(@Param("fileUrl") String fileUrl);

    /**
     * 根据文件路径删除附件（软删除）
     */
    @Update("UPDATE fe_wf_attachment SET del_flag = 1 WHERE file_url = #{path} AND (del_flag = 0 OR del_flag IS NULL)")
    int deleteByPath(@Param("path") String path);

    /**
     * 根据文件ID查询附件（返回实体ID）
     */
    @Select("SELECT id FROM fe_wf_attachment WHERE file_id = #{fileId} AND (del_flag = 0 OR del_flag IS NULL)")
    Long selectIdByFileId(@Param("fileId") String fileId);

    /**
     * 根据附件ID查询附件
     */
    @Select("SELECT id, file_id, inst_id, step_id, item_id, login_name, user_name, file_name, file_url, file_size, upload_time, del_flag " +
            "FROM fe_wf_attachment WHERE id = #{id} AND (del_flag = 0 OR del_flag IS NULL)")
    AttachmentPO selectById(@Param("id") Long id);

    /**
     * 根据上传者ID查询附件
     */
    @Select("SELECT id, file_id, inst_id, step_id, item_id, login_name, user_name, file_name, file_url, file_size, upload_time, del_flag " +
            "FROM fe_wf_attachment WHERE login_name = #{uploaderId} AND (del_flag = 0 OR del_flag IS NULL) ORDER BY upload_time DESC")
    List<AttachmentPO> selectByUploaderId(@Param("uploaderId") String uploaderId);

    /**
     * 根据文件ID更新附件（更新 del_flag=0 软删除标记、置空 item_id 等）。
     * 旧实现意图不清晰，按 MyBatis 命名保留为占位（外层 service 调用已用 updateById 替代）。
     */
    @Deprecated
    int updateByFileId(@Param("fileId") String fileId);

    /**
     * 物理删除：根据 instId 删除该实例所有附件（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_attachment WHERE inst_id = #{instId}")
    int deleteByInstId(@Param("instId") String instId);

    /**
     * 物理删除：根据 proc_key 删除该流程所有附件（用于彻底删除级联清理）
     */
    @Delete("DELETE FROM fe_wf_attachment WHERE inst_id IN (SELECT inst_id FROM fe_wf_inst_info WHERE proc_key = #{procKey})")
    int deleteByProcKey(@Param("procKey") String procKey);
}

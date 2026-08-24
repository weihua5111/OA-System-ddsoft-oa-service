package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskFileVersionCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskFileVersionVO;

import java.util.List;

/**
 * 文件版本服务（B-P3-05：历史/回溯/预览）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskFileVersionService {

    /**
     * 新增版本（同任务同附件自动生成本部署的下一个递增版本号）。
     */
    Long add(OaTaskFileVersionCreateDTO dto, Long userId);

    /**
     * 查询某任务（可按附件过滤）的全部历史版本，倒序。
     */
    List<OaTaskFileVersionVO> list(Long taskId, Long attachmentId);

    /**
     * 查询最新版本（即时预览/回溯首页）。
     */
    OaTaskFileVersionVO latest(Long taskId, Long attachmentId);

    /**
     * 删除某版本记录。
     */
    void delete(Long id);
}
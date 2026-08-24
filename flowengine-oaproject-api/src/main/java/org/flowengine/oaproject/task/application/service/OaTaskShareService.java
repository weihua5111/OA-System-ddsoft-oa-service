package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskShareCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskShareLogVO;
import org.flowengine.oaproject.task.application.dto.OaTaskShareVO;

import java.util.List;

/**
 * 分享链接服务（B-P3-01）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskShareService {

    /**
     * 创建分享链接。
     *
     * @return 分享令牌
     */
    String create(OaTaskShareCreateDTO dto, Long userId);

    /**
     * 列表查询某任务的分享。
     */
    List<OaTaskShareVO> listByTask(Long taskId);

    /**
     * 撤销分享（软删）。
     */
    void revoke(Long shareId, Long userId);

    /**
     * 根据令牌访问校验，返回有效分享（含是否需密码）。
     *
     * @return 有效分享；令牌为空/已撤销/过期返回 null
     */
    OaTaskShareVO verify(String token, String password);

    /**
     * 记录一次外部访问日志，并自增访问计数。
     */
    void logAccess(Long shareId, String visitorName, String visitorIp, String visitorUa, String action);

    /**
     * 查询某分享的访问日志。
     */
    List<OaTaskShareLogVO> listLog(Long shareId);
}
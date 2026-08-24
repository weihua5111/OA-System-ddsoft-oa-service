package org.flowengine.admin.application.business.service;

import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.ImHelperReplyLog;

/**
 * IM 提示词日志服务（只读，写入由 IM 触发）
 *
 * @author 陈伟华
 */
public interface ImHelperReplyLogService {

    PageVO<ImHelperReplyLog> page(int pageNum, int pageSize, Long settingId);

    boolean save(ImHelperReplyLog entity);
}
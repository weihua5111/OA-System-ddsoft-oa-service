package org.flowengine.admin.application.business.service;

import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.ImHelperReply;

/**
 * IM 聊天回复服务
 *
 * @author 陈伟华
 */
public interface ImHelperReplyService {

    PageVO<ImHelperReply> page(int pageNum, int pageSize);

    ImHelperReply getById(Long id);

    ImHelperReply getDefaultReply();

    boolean save(ImHelperReply entity);

    boolean saveDefaultReply(ImHelperReply entity);

    boolean deleteById(Long id);
}
package org.flowengine.admin.application.business.service;

import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.ImHelperTip;

import java.util.List;

/**
 * IM 提示词服务
 *
 * @author 陈伟华
 */
public interface ImHelperTipService {

    PageVO<ImHelperTip> page(int pageNum, int pageSize);

    ImHelperTip getById(Long id);

    boolean save(ImHelperTip entity);

    boolean deleteById(Long id);

    /** 提供给前端下拉的助手列表 */
    List<?> assistantOptions();
}
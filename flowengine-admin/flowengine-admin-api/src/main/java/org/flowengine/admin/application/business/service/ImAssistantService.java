package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.ImAssistant;

import java.util.List;

/**
 * IM 小助手服务
 *
 * @author 陈伟华
 */
public interface ImAssistantService {

    List<ImAssistant> listAll();

    ImAssistant getById(Long id);

    boolean save(ImAssistant entity);

    boolean deleteById(Long id);
}
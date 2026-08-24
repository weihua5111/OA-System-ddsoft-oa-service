package org.flowengine.admin.application.business.service;

import org.flowengine.admin.domain.model.business.entity.ImHelperWelcome;

import java.util.List;

/**
 * IM 开场白服务
 *
 * @author 陈伟华
 */
public interface ImHelperWelcomeService {

    List<ImHelperWelcome> list();

    ImHelperWelcome getById(Long id);

    boolean save(ImHelperWelcome entity);

    boolean deleteById(Long id);
}
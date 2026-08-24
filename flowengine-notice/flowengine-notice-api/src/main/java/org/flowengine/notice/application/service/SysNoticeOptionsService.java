package org.flowengine.notice.application.service;

import org.flowengine.notice.domain.model.entity.SysNoticeOptions;

import java.util.List;

public interface SysNoticeOptionsService {

    List<SysNoticeOptions> listByUserId(String userId, String optionType);

    List<SysNoticeOptions> listAll();

    SysNoticeOptions getById(String id);

    boolean save(SysNoticeOptions options);

    /**
     * 批量保存通知选项（新增或更新）
     * @param optionsList 选项列表
     * @return 成功保存的条数
     */
    int batchSave(List<SysNoticeOptions> optionsList);

    boolean delete(String id);

    boolean initUserOptions(String userId, String optionType, String createBy);
}

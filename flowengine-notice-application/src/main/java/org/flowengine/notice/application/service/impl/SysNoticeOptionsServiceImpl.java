package org.flowengine.notice.application.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.notice.application.service.SysNoticeOptionsService;
import org.flowengine.notice.domain.model.entity.SysNoticeOptions;
import org.flowengine.notice.domain.repository.sys.SysOptionsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 用户消息选项应用服务实现
 * <p>
 * 通过 domain 层的 {@link SysOptionsRepository} 端口访问持久化，避免直接依赖 infrastructure 层的 Mapper。
 *
 * @author 陈伟华
 * @date 2026-04-13
 * @modified 2026-09-04 陈伟华 移除对 SysNoticeOptionsMapper 的直接依赖，改用 SysOptionsRepository 端口，承接 R4 整改
 */
@Service
@RequiredArgsConstructor
public class SysNoticeOptionsServiceImpl implements SysNoticeOptionsService {

    private final SysOptionsRepository optionsRepository;

    @Override
    public List<SysNoticeOptions> listByUserId(String userId, String optionType) {
        return optionsRepository.findList(userId, optionType);
    }

    @Override
    public List<SysNoticeOptions> listAll() {
        return optionsRepository.selectList();
    }

    @Override
    public SysNoticeOptions getById(String id) {
        return optionsRepository.selectById(id);
    }

    @Override
    @Transactional
    public boolean save(SysNoticeOptions options) {
        if (options.getId() == null || options.getId().isEmpty()) {
            return optionsRepository.insert(options);
        }
        return optionsRepository.updateById(options);
    }

    /**
     * 批量保存：遍历列表逐条 insert/update，在同一事务内执行
     */
    @Override
    @Transactional
    public int batchSave(List<SysNoticeOptions> optionsList) {
        int count = 0;
        for (SysNoticeOptions options : optionsList) {
            if (save(options)) {
                count++;
            }
        }
        return count;
    }

    @Override
    @Transactional
    public boolean delete(String id) {
        return optionsRepository.deleteById(id);
    }

    @Override
    @Transactional
    public boolean initUserOptions(String userId, String optionType, String createBy) {
        optionsRepository.deleteByUserId(userId, optionType);
        optionsRepository.initFromModule(userId, optionType, createBy);
        return true;
    }
}
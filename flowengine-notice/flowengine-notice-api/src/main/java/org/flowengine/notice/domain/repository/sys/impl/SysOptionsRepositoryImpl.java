package org.flowengine.notice.domain.repository.sys.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.infrastructure.notice.mapper.SysNoticeOptionsMapper;
import org.flowengine.notice.domain.model.entity.SysNoticeOptions;
import org.flowengine.notice.domain.repository.sys.SysOptionsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 用户消息选项仓储实现（DDD Infrastructure 层）
 * <p>
 * 实现 SysOptionsRepository 接口，委托 SysNoticeOptionsMapper 操作数据库。
 *
 * @author 陈伟华
 * @date 2026-04-13
 */
@Repository
@RequiredArgsConstructor
public class SysOptionsRepositoryImpl implements SysOptionsRepository {

    private static final Logger log = LoggerFactory.getLogger(SysOptionsRepositoryImpl.class);

    private final SysNoticeOptionsMapper optionsMapper;

    @Override
    public List<SysNoticeOptions> findList(String userId, String optionType) {
        return optionsMapper.findList(userId, optionType);
    }

    @Override
    public void deleteByUserId(String userId, String optionType) {
        optionsMapper.deleteByUserId(userId, optionType);
        log.debug("用户消息选项已删除: userId={}, optionType={}", userId, optionType);
    }

    @Override
    public void initFromModule(String userId, String optionType, String user) {
        optionsMapper.initFromModule(userId, optionType, user);
        log.debug("用户消息选项已从模块初始化: userId={}, optionType={}", userId, optionType);
    }

    @Override
    public void insert(SysNoticeOptions options) {
        optionsMapper.insert(options);
        log.debug("用户消息选项已保存: id={}, userId={}", options.getId(), options.getUserId());
    }

    @Override
    public void updateById(SysNoticeOptions options) {
        optionsMapper.updateById(options);
        log.debug("用户消息选项已更新: id={}", options.getId());
    }

    @Override
    public void deleteById(String id) {
        optionsMapper.deleteById(id);
        log.debug("用户消息选项已删除: id={}", id);
    }
}

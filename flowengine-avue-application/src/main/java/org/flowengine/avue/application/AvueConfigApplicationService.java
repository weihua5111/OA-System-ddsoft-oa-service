package org.flowengine.avue.application;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.avue.domain.model.entity.AvueConfig;
import org.flowengine.avue.domain.repository.AvueConfigRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Avue 配置应用服务（DDD Application 层）
 * <p>
 * 编排领域对象与仓储，提供 CRUD 业务能力。
 * 职责单一：仅负责配置管理的数据流转，不含跨域逻辑。
 *
 * @author FlowEngine Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AvueConfigApplicationService {

    private final AvueConfigRepository avueConfigRepository;

    /**
     * 分页查询配置列表
     *
     * @param pageNum    当前页码
     * @param pageSize   每页条数
     * @param configName 配置名称（模糊查询，可为空）
     * @param status     状态（可为空）
     * @return 分页结果
     */
    public IPage<AvueConfig> selectPage(Integer pageNum, Integer pageSize, String configName, String status) {
        Page<AvueConfig> page = new Page<>(pageNum, pageSize);
        return avueConfigRepository.selectPage(page, configName, status);
    }

    /**
     * 根据ID查询配置详情
     */
    public AvueConfig selectById(Long id) {
        AvueConfig config = avueConfigRepository.selectById(id);
        if (config == null) {
            throw new ServiceException("配置不存在或已被删除");
        }
        return config;
    }

    /**
     * 新增配置
     */
    @Transactional(rollbackFor = Exception.class)
    public Long insert(AvueConfig entity) {
        validateConfig(entity);
        // 使用 getUserIdStr() 避免 String.valueOf(null) 产生 "null" 字符串
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        avueConfigRepository.insert(entity);
        return entity.getId();
    }

    /**
     * 修改配置（增量更新：仅覆盖传入的非 null 字段，保留数据库原有值）
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(AvueConfig entity) {
        if (entity.getId() == null) {
            throw new ServiceException("配置ID不能为空");
        }
        // 从数据库加载完整记录，避免前端仅传部分字段导致其他字段被覆盖为 null
        AvueConfig existing = avueConfigRepository.selectById(entity.getId());
        if (existing == null) {
            throw new ServiceException("配置不存在或已被删除");
        }
        // 仅覆盖前端传入了值的字段，保留原有字段
        if (StringUtils.isNotBlank(entity.getConfigName())) {
            existing.setConfigName(entity.getConfigName());
        }
        if (StringUtils.isNotBlank(entity.getConfigDesc())) {
            existing.setConfigDesc(entity.getConfigDesc());
        }
        if (StringUtils.isNotBlank(entity.getOptionJson())) {
            existing.setOptionJson(entity.getOptionJson());
        }
        if (StringUtils.isNotBlank(entity.getStatus())) {
            existing.setStatus(entity.getStatus());
        }
        validateConfig(existing);
        // 使用 getUserIdStr() 避免 String.valueOf(null) 产生 "null" 字符串
        existing.setUpdateBy(LoginHelper.getUserIdStr());
        existing.setUpdateTime(LocalDateTime.now());
        avueConfigRepository.updateById(existing);
    }

    /**
     * 批量删除配置（逻辑删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的配置");
        }
        avueConfigRepository.deleteByIds(ids);
    }

    /**
     * 校验配置参数
     */
    private void validateConfig(AvueConfig entity) {
        if (StringUtils.isBlank(entity.getConfigName())) {
            throw new ServiceException("配置名称不能为空");
        }
        if (StringUtils.isBlank(entity.getOptionJson())) {
            throw new ServiceException("配置内容不能为空");
        }
    }
}

package org.flowengine.admin.application.business.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.service.ImAssistantService;
import org.flowengine.admin.application.business.service.ImHelperTipService;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.ImAssistant;
import org.flowengine.admin.domain.model.business.entity.ImHelperTip;
import org.flowengine.admin.infrastructure.business.mapper.ImHelperTipMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * IM 提示词服务实现
 *
 * @author 陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ImHelperTipServiceImpl implements ImHelperTipService {

    private final ImHelperTipMapper mapper;
    private final ImAssistantService assistantService;

    @Override
    public PageVO<ImHelperTip> page(int pageNum, int pageSize) {
        Page<ImHelperTip> page = new Page<>(pageNum, pageSize);
        LambdaQueryWrapper<ImHelperTip> wrapper = new LambdaQueryWrapper<>();
        wrapper.orderByDesc(ImHelperTip::getCreateTime);
        Page<ImHelperTip> result = mapper.selectPage(page, wrapper);
        return PageVO.of(result.getRecords(), result.getTotal(), (long) pageNum, (long) pageSize);
    }

    @Override
    public ImHelperTip getById(Long id) {
        return mapper.selectById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean save(ImHelperTip entity) {
        if (entity.getId() == null) {
            return mapper.insert(entity) > 0;
        }
        return mapper.updateById(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteById(Long id) {
        return mapper.deleteById(id) > 0;
    }

    @Override
    public List<?> assistantOptions() {
        // 返回 [{imAssistantSettingId, name}] 给前端下拉；外部接口可在此扩展
        return assistantService.listAll().stream()
                .map(a -> Map.of("imAssistantSettingId", a.getId(), "name", a.getName()))
                .toList();
    }
}
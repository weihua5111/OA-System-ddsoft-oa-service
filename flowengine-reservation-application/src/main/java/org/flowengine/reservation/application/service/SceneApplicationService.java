package org.flowengine.reservation.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.reservation.api.vo.PageResultVO;
import org.flowengine.reservation.domain.entity.FeRsvScene;
import org.flowengine.reservation.domain.repository.FeRsvSceneRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 场景分类应用服务。
 * 20261007-chenweihua：D-1 补齐 /reservation/scene/{page,save,remove}，对齐 §1.4 冻结契约。
 * 此前 FeRsvScene 仅有实体与仓储、无应用服务，后台「场景管理」页 404。
 * 本服务只做场景自身的 CRUD，feature_flags 的差异开关由聚合层另取，不在此展开。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SceneApplicationService {

    private final FeRsvSceneRepository sceneRepository;

    /** 分页查场景 */
    public PageResultVO<FeRsvScene> page(Integer pageNum, Integer pageSize, String keyword) {
        int num = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, 200);
        IPage<FeRsvScene> result = sceneRepository.selectPage(new Page<>(num, size), keyword);
        return PageResultVO.of(result.getRecords(), result.getTotal(), num, size);
    }

    /** 场景详情 */
    public FeRsvScene detail(Long id) {
        return sceneRepository.selectById(id);
    }

    /** 保存场景（新增或更新） */
    @Transactional(rollbackFor = Exception.class)
    public Long save(FeRsvScene scene) {
        if (scene == null) {
            throw new ServiceException("场景不能为空");
        }
        if (StringUtils.isBlank(scene.getName())) {
            throw new ServiceException("场景名称不能为空");
        }
        if (StringUtils.isBlank(scene.getCode())) {
            throw new ServiceException("场景编码不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        if (scene.getId() == null) {
            scene.setDelFlag("0");
            scene.setCreateTime(now);
            scene.setUpdateTime(now);
            return sceneRepository.insert(scene);
        }
        scene.setUpdateTime(now);
        sceneRepository.update(scene);
        return scene.getId();
    }

    /** 逻辑删除场景 */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (id == null) {
            throw new ServiceException("场景主键不能为空");
        }
        sceneRepository.deleteById(id);
    }
}

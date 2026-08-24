package org.flowengine.community.application.info.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.community.application.info.dto.InfoSpecialVO;
import org.flowengine.community.application.info.service.InfoSpecialService;
import org.flowengine.community.infrastructure.info.mapper.InfoSpecialMapper;
import org.flowengine.community.infrastructure.info.persistence.InfoSpecialPO;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 信息专题服务实现
 * <p>
 * 专题将分散文章组织成主题页（含封面/样式配置，字段对齐旧系统 article_setting）。
 * 专题与文章通过 info_article.special 字段关联，删除/停用专题不影响已有文章。
 *
 * @author flowengine
 * @since JDK 25
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InfoSpecialServiceImpl implements InfoSpecialService {

    private final InfoSpecialMapper specialMapper;

    /** 单页最大条数 */
    private static final int MAX_PAGE_SIZE = 100;

    /** 启用标志 */
    private static final String STATUS_ENABLED = "1";

    @Override
    @Transactional(readOnly = true)
    public Map<String, Object> page(int pageNo, int pageSize) {
        pageNo = Math.max(pageNo, 1);
        pageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);

        List<InfoSpecialPO> pos = specialMapper.selectList(
            new LambdaQueryWrapper<InfoSpecialPO>()
                .orderByAsc(InfoSpecialPO::getSort)
                .last("LIMIT " + pageSize + " OFFSET " + (pageNo - 1) * pageSize));
        long total = specialMapper.selectCount(null);

        Map<String, Object> result = new HashMap<>(4);
        result.put("list", pos.stream().map(this::toVO).toList());
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public List<InfoSpecialVO> listVisible() {
        return specialMapper.selectList(
                new LambdaQueryWrapper<InfoSpecialPO>()
                    .eq(InfoSpecialPO::getStatus, STATUS_ENABLED)
                    .eq(InfoSpecialPO::getIsDisplay, STATUS_ENABLED)
                    .orderByAsc(InfoSpecialPO::getSort))
            .stream().map(this::toVO).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public InfoSpecialVO detail(Long id) {
        InfoSpecialPO po = specialMapper.selectById(id);
        if (po == null) {
            throw new ServiceException("专题不存在或已删除");
        }
        return toVO(po);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long save(InfoSpecialPO po) {
        if (po.getSpecialName() == null || po.getSpecialName().isBlank()) {
            throw new ServiceException("专题名称不能为空");
        }
        LocalDateTime now = LocalDateTime.now();
        if (po.getId() == null) {
            po.setId(IdUtil.getSnowflakeNextId());
            if (po.getSort() == null) {
                po.setSort(0);
            }
            if (po.getStatus() == null) {
                po.setStatus(STATUS_ENABLED);
            }
            if (po.getIsDisplay() == null) {
                po.setIsDisplay("1");
            }
            if (po.getStyle() == null) {
                po.setStyle("1");
            }
            po.setCreateTime(now);
            po.setDelFlag("0");
        }
        po.setUpdateTime(now);
        specialMapper.insertOrUpdate(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        InfoSpecialPO po = specialMapper.selectById(id);
        if (po == null) {
            return;
        }
        specialMapper.deleteById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setStatus(Long id, String status) {
        InfoSpecialPO update = new InfoSpecialPO();
        update.setId(id);
        update.setStatus(status);
        update.setUpdateTime(LocalDateTime.now());
        specialMapper.updateById(update);
    }

    // ==================== 私有辅助方法 ====================

    /** PO -> 展示VO（字段同名直接拷贝） */
    private InfoSpecialVO toVO(InfoSpecialPO po) {
        InfoSpecialVO vo = new InfoSpecialVO();
        BeanUtil.copyProperties(po, vo);
        return vo;
    }
}
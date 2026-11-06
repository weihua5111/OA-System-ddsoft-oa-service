package org.flowengine.community.application.info.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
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
    public Map<String, Object> page(int pageNo, int pageSize, String status, String keyword) {
        pageNo = Math.max(pageNo, 1);
        pageSize = Math.min(Math.max(pageSize, 1), MAX_PAGE_SIZE);

        // 20261106-chenweihua-status 原先在接口层被丢弃（前端 special.ts 一直在传），
        // 两个包装器必须带同一条件，否则 total 仍是全量、筛选后翻第二页会落空
        List<InfoSpecialPO> pos = specialMapper.selectList(
            buildPageFilter(status, keyword)
                .orderByAsc(InfoSpecialPO::getSort)
                .last("LIMIT " + pageSize + " OFFSET " + (long) (pageNo - 1) * pageSize));
        long total = specialMapper.selectCount(buildPageFilter(status, keyword));

        Map<String, Object> result = new HashMap<>(4);
        result.put("list", pos.stream().map(this::toVO).toList());
        result.put("total", total);
        result.put("pageNo", pageNo);
        result.put("pageSize", pageSize);
        return result;
    }

    /** 列表与计数各建一个包装器：last() 拼上的 LIMIT 会污染 count 语句，故不复用同一实例 */
    private LambdaQueryWrapper<InfoSpecialPO> buildPageFilter(String status, String keyword) {
        return new LambdaQueryWrapper<InfoSpecialPO>()
            .eq(status != null && !status.isBlank(), InfoSpecialPO::getStatus, status)
            .like(keyword != null && !keyword.isBlank(), InfoSpecialPO::getSpecialName, keyword);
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
            // create_name 是列表页「创建人」的唯一数据源，基类只自动填 create_by（ID），
            // 不在新建时写姓名该列就永久为空，故这里按登录态补一次。
            if (po.getCreateName() == null || po.getCreateName().isBlank()) {
                po.setCreateName(LoginHelper.getNickName());
            }
            po.setCreateTime(now);
            po.setDelFlag("0");
        } else if (po.getStatus() != null) {
            // status 与 is_display 是同一运营口径的冗余双列（DDL 注释已注明），门户 listVisible 要求两者同时为 1。
            // 更新时若只带 status 而不带 is_display，就会出现「管理端显示启用、门户仍不显示」，故以 status 为准同步。
            po.setIsDisplay(po.getStatus());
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
        // is_display 与 status 是同一运营口径的两个冗余列（见 DDL 注释），门户口径 listVisible 要求两者同时为 1。
        // 只改 status 会让管理端显示「已启用」而门户依旧不出现，故必须一起写。
        update.setIsDisplay(status);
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
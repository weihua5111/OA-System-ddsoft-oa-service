package org.flowengine.form.application.formmarket.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.security.SecurityContext;
import org.flowengine.form.application.formmarket.dto.FormCategoryVO;
import org.flowengine.form.application.formmarket.dto.FormMarketPublishDTO;
import org.flowengine.form.domain.model.aggregate.FormMarketCategoryCount;
import org.flowengine.form.application.formmarket.dto.FormMarketQueryDTO;
import org.flowengine.form.application.formmarket.dto.FormMarketVO;
import org.flowengine.form.application.formmarket.service.IFormMarketAppService;
import org.flowengine.form.domain.model.aggregate.FormCategory;
import org.flowengine.form.domain.model.aggregate.FormMarket;
import org.flowengine.form.domain.model.aggregate.FormMarketFavorite;
import org.flowengine.form.domain.model.aggregate.FormTemplate;
import org.flowengine.form.infrastructure.mapper.FormCategoryMapper;
import org.flowengine.form.infrastructure.mapper.FormMarketFavoriteMapper;
import org.flowengine.form.infrastructure.mapper.FormMarketMapper;
import org.flowengine.form.infrastructure.mapper.FormTemplateMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 20260730-陈伟华-表单市场应用服务实现（完整版）。
 *
 * 核心业务：
 *   1) 列表查询：getMarketPage（支持 keyword / categoryId / marketGroup / priceType / 各类属性筛选 + 排序）
 *   2) 详情：getMarketDetail（带 isFavorited 注入 + view_count +1）
 *   3) 发布：publishForm（upsert，按 form_id 唯一；同步维护分类数量）
 *   4) 下架：unpublishForm
 *   5) 收藏：favoriteForm / unfavoriteForm（同步维护 favorite_count）
 *   6) 收藏列表：getFavoriteList（join market）
 *   7) 使用：useForm（克隆模板 + use_count +1）
 *   8) 分类：getCategoryList
 *   9) 推荐/热门：getRecommendForms / getHotForms
 *
 * 数据约定：
 *   - 已上架：shelves_market='1' AND market_status='published' AND review_status='approved'
 *   - 价格：price=0 或 NULL 表示免费
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class FormMarketAppServiceImpl implements IFormMarketAppService {

    private final FormMarketMapper formMarketMapper;
    private final FormMarketFavoriteMapper favoriteMapper;
    private final FormCategoryMapper categoryMapper;
    private final FormTemplateMapper templateMapper;

    // ================================================================
    // 列表查询（核心入口）
    // ================================================================

    @Override
    public Page<FormMarketVO> getMarketPage(FormMarketQueryDTO query) {
        if (query == null) {
            query = new FormMarketQueryDTO();
        }
        LambdaQueryWrapper<FormMarket> wrapper = buildWrapper(query);
        return executePage(wrapper, query);
    }

    @Override
    public Page<FormMarketVO> searchForms(FormMarketQueryDTO query) {
        if (query == null || !StringUtils.hasText(query.getKeyword())) {
            return getMarketPage(query);
        }
        LambdaQueryWrapper<FormMarket> wrapper = buildWrapper(query);
        // 关键词 OR 模糊匹配：name / description / formId
        wrapper.and(w -> w.like(FormMarket::getFormName, query.getKeyword())
                .or().like(FormMarket::getDescription, query.getKeyword())
                .or().like(FormMarket::getFormId, query.getKeyword()));
        return executePage(wrapper, query);
    }

    /**
     * 构造统一的 wrapper：默认只显示已上架 + 已审核
     */
    private LambdaQueryWrapper<FormMarket> buildWrapper(FormMarketQueryDTO query) {
        LambdaQueryWrapper<FormMarket> wrapper = new LambdaQueryWrapper<>();

        // 默认过滤：已上架 + 已审核 + 未删除
        wrapper.eq(FormMarket::getMarketStatus, "published")
                .eq(FormMarket::getReviewStatus, "approved");

        // 分类
        if (StringUtils.hasText(query.getCategoryId())) {
            wrapper.eq(FormMarket::getCategoryId, query.getCategoryId());
        }
        if (StringUtils.hasText(query.getMarketGroup())) {
            wrapper.eq(FormMarket::getMarketGroup, query.getMarketGroup());
        }

        // 市场属性
        if ("1".equals(query.getRecommend())) wrapper.eq(FormMarket::getRecommend, "1");
        if ("1".equals(query.getBoutique()))  wrapper.eq(FormMarket::getBoutique, "1");
        if ("1".equals(query.getSelected()))  wrapper.eq(FormMarket::getSelected, "1");
        if ("1".equals(query.getUseMost()))   wrapper.eq(FormMarket::getUseMost, "1");
        if ("1".equals(query.getJustIn()))    wrapper.eq(FormMarket::getJustIn, "1");

        // 价格
        if ("free".equalsIgnoreCase(query.getPriceType())) {
            wrapper.and(w -> w.isNull(FormMarket::getPrice).or().eq(FormMarket::getPrice, BigDecimal.ZERO));
        } else if ("paid".equalsIgnoreCase(query.getPriceType())) {
            wrapper.gt(FormMarket::getPrice, BigDecimal.ZERO);
        }
        if (query.getPriceMin() != null) wrapper.ge(FormMarket::getPrice, query.getPriceMin());
        if (query.getPriceMax() != null) wrapper.le(FormMarket::getPrice, query.getPriceMax());

        // 行业 / 类型
        if (StringUtils.hasText(query.getIndustry())) wrapper.eq(FormMarket::getIndustry, query.getIndustry());
        if (StringUtils.hasText(query.getType()))     wrapper.eq(FormMarket::getType, query.getType());

        // 租户隔离
        if (StringUtils.hasText(query.getTenantId())) {
            wrapper.eq(FormMarket::getTenantId, query.getTenantId());
        }

        // 排序（默认 create_time desc）
        boolean asc = "asc".equalsIgnoreCase(query.getSortDirection());
        String sortBy = query.getSortBy() == null ? "latest" : query.getSortBy().toLowerCase();
        switch (sortBy) {
            case "hot":
                if (asc) {
                    wrapper.orderByAsc(FormMarket::getUseCount).orderByAsc(FormMarket::getViewCount);
                } else {
                    wrapper.orderByDesc(FormMarket::getUseCount).orderByDesc(FormMarket::getViewCount);
                }
                break;
            case "score":
                if (asc) wrapper.orderByAsc(FormMarket::getScore);
                else     wrapper.orderByDesc(FormMarket::getScore);
                break;
            case "useMost":
                wrapper.orderByDesc(FormMarket::getUseCount);
                break;
            case "justIn":
                wrapper.orderByDesc(FormMarket::getCreateTime);
                break;
            case "latest":
            default:
                wrapper.orderByDesc(FormMarket::getCreateTime);
                break;
        }
        return wrapper;
    }

    private Page<FormMarketVO> executePage(LambdaQueryWrapper<FormMarket> wrapper, FormMarketQueryDTO query) {
        long pageNum  = query.getPageNum()  == null || query.getPageNum()  < 1 ? 1L : query.getPageNum();
        long pageSize = query.getPageSize() == null || query.getPageSize() < 1 ? 12L : query.getPageSize();
        Page<FormMarket> page = new Page<>(pageNum, pageSize);
        Page<FormMarket> result = formMarketMapper.selectPage(page, wrapper);

        Page<FormMarketVO> voPage = new Page<>(pageNum, pageSize, result.getTotal());
        voPage.setRecords(result.getRecords().stream()
                .map(this::convertToVO)
                .collect(Collectors.toList()));
        return voPage;
    }

    // ================================================================
    // 详情
    // ================================================================

    @Override
    public FormMarketVO getMarketDetail(Long id) {
        if (id == null) {
            throw new ServiceException("市场ID不能为空");
        }
        FormMarket market = findById(id);
        FormMarketVO vo = convertToVO(market);

        // 注入当前用户是否已收藏
        Long userId = SecurityContext.getCurrentUserId();
        if (userId != null) {
            vo.setIsFavorited(favoriteMapper.existsByMarketIdAndUserId(id, userId));
        } else {
            vo.setIsFavorited(false);
        }
        // 异步 +1 浏览数（不做主事务）
        try {
            formMarketMapper.incrementViewCount(id, 1);
        } catch (Exception e) {
            log.warn("[formMarket/detail] 增加浏览数失败: id={}, err={}", id, e.getMessage());
        }
        return vo;
    }

    // ================================================================
    // 发布 / 下架
    // ================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long publishForm(FormMarketPublishDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getFormId())) {
            throw new ServiceException("表单ID不能为空");
        }

        // upsert：按 form_id 唯一
        FormMarket existing = formMarketMapper.selectByFormId(dto.getFormId());
        LocalDateTime now = LocalDateTime.now();
        String currentUser = SecurityContext.getCurrentUsername();

        if (existing == null) {
            FormMarket market = new FormMarket();
            BeanUtils.copyProperties(dto, market);
            market.setId(System.currentTimeMillis());
            market.setMarketStatus(StringUtils.hasText(dto.getMarketStatus()) ? dto.getMarketStatus() : "published");
            market.setReviewStatus("approved"); // 内部场景直接通过
            market.setShelvesMarket("1");
            market.setCreateBy(StringUtils.hasText(dto.getCreateBy()) ? dto.getCreateBy() : currentUser);
            market.setCreateTime(now);
            market.setUpdateBy(currentUser);
            market.setUpdateTime(now);
            if (market.getScore() == null) market.setScore(new BigDecimal("5.00"));
            if (market.getUseCount() == null) market.setUseCount(0);
            if (market.getViewCount() == null) market.setViewCount(0);
            if (market.getFavoriteCount() == null) market.setFavoriteCount(0);
            formMarketMapper.insert(market);

            // 同步分类数量
            syncCategoryFormCount(market.getMarketGroup(), 1);
            return market.getId();
        } else {
            // 更新
            BeanUtils.copyProperties(dto, existing, "id", "createBy", "createTime");
            existing.setMarketStatus("published");
            existing.setReviewStatus("approved");
            existing.setShelvesMarket("1");
            existing.setUpdateBy(currentUser);
            existing.setUpdateTime(now);
            formMarketMapper.updateById(existing);
            return existing.getId();
        }
    }

    /**
     * 内部钩子：表单设计器保存时调用，触发市场记录的同步。
     * 如果 dto.shelvesMarket=0，则下架。
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long syncFromFormDesign(FormMarketPublishDTO dto) {
        if (dto == null || !StringUtils.hasText(dto.getFormId())) {
            throw new ServiceException("表单ID不能为空");
        }
        boolean wantOn = "1".equals(dto.getShelvesMarket()) || "1".equals(dto.getRecommend())
                || "1".equals(dto.getBoutique()) || "1".equals(dto.getSelected())
                || "1".equals(dto.getUseMost()) || "1".equals(dto.getJustIn());

        FormMarket existing = formMarketMapper.selectByFormId(dto.getFormId());

        if (!wantOn) {
            // 下架（如果存在）
            if (existing != null && "published".equals(existing.getMarketStatus())) {
                existing.setMarketStatus("unpublished");
                existing.setShelvesMarket("0");
                existing.setUpdateBy(dto.getCreateBy());
                existing.setUpdateTime(LocalDateTime.now());
                formMarketMapper.updateById(existing);
                syncCategoryFormCount(existing.getMarketGroup(), -1);
            }
            return existing == null ? null : existing.getId();
        }
        return publishForm(dto);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unpublishForm(Long id) {
        FormMarket market = findById(id);
        if (!"unpublished".equals(market.getMarketStatus())) {
            market.setMarketStatus("unpublished");
            market.setShelvesMarket("0");
            market.setUpdateBy(SecurityContext.getCurrentUsername());
            market.setUpdateTime(LocalDateTime.now());
            formMarketMapper.updateById(market);
            syncCategoryFormCount(market.getMarketGroup(), -1);
        }
    }

    // ================================================================
    // 收藏
    // ================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void favoriteForm(Long marketId) {
        Long userId = SecurityContext.getCurrentUserId();
        if (userId == null) throw new ServiceException("请先登录");
        if (marketId == null) throw new ServiceException("市场ID不能为空");

        FormMarket market = findById(marketId);
        if (favoriteMapper.existsByMarketIdAndUserId(marketId, userId)) {
            return; // 幂等
        }
        FormMarketFavorite fav = new FormMarketFavorite();
        fav.setId(System.currentTimeMillis());
        fav.setMarketId(marketId);
        fav.setUserId(userId);
        fav.setCreateBy(SecurityContext.getCurrentUsername());
        fav.setCreateTime(LocalDateTime.now());
        favoriteMapper.insert(fav);

        formMarketMapper.incrementFavoriteCount(marketId, 1);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unfavoriteForm(Long marketId) {
        Long userId = SecurityContext.getCurrentUserId();
        if (userId == null) throw new ServiceException("请先登录");
        if (marketId == null) throw new ServiceException("市场ID不能为空");

        FormMarketFavorite fav = favoriteMapper.selectByMarketIdAndUserId(marketId, userId);
        if (fav != null) {
            favoriteMapper.deleteById(fav.getId());
            formMarketMapper.incrementFavoriteCount(marketId, -1);
        }
    }

    @Override
    public List<FormMarketVO> getFavoriteList() {
        Long userId = SecurityContext.getCurrentUserId();
        if (userId == null) return Collections.emptyList();
        List<FormMarketFavorite> favorites = favoriteMapper.selectByUserId(userId);
        if (favorites == null || favorites.isEmpty()) return Collections.emptyList();
        List<FormMarketVO> vos = new ArrayList<>(favorites.size());
        for (FormMarketFavorite fav : favorites) {
            try {
                FormMarket market = formMarketMapper.selectById(fav.getMarketId());
                if (market == null) continue;
                FormMarketVO vo = convertToVO(market);
                vo.setIsFavorited(true);
                vos.add(vo);
            } catch (Exception e) {
                log.warn("[favorites] 跳过失效收藏: marketId={}, err={}", fav.getMarketId(), e.getMessage());
            }
        }
        return vos;
    }

    // ================================================================
    // 使用（克隆为模板）
    // ================================================================

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String useForm(Long marketId) {
        Long userId = SecurityContext.getCurrentUserId();
        if (userId == null) throw new ServiceException("请先登录");

        FormMarket market = findById(marketId);

        String newFormId = generateId();
        FormTemplate newTemplate = new FormTemplate();
        newTemplate.setId(newFormId);
        newTemplate.setName(market.getFormName() + " (副本)");
        newTemplate.setDescription(market.getDescription());
        newTemplate.setCoverImage(market.getCoverImage());
        newTemplate.setCategoryId(market.getCategoryId());
        newTemplate.setDesignContent(market.getFormId());
        newTemplate.setPublishStatus("private");
        newTemplate.setStatus("active");
        newTemplate.setUseCount(0);
        newTemplate.setFavoriteCount(0);
        newTemplate.setCreateBy(SecurityContext.getCurrentUsername());
        newTemplate.setCreateTime(LocalDateTime.now());
        templateMapper.insert(newTemplate);

        // +1 使用数
        try {
            formMarketMapper.incrementUseCount(marketId, 1);
        } catch (Exception e) {
            log.warn("[useForm] 增加使用数失败: {}", e.getMessage());
        }
        return newFormId;
    }

    // ================================================================
    // 分类
    // 20260730-陈伟华-表单市场分类改由 Controller 直接调 /sys/appClassify/list
    //   获取 businessType='form' 一级分类，避免依赖 admin-api。
    //   此处保留空实现（不再查 fe_form_category），保留 IFormMarketAppService 接口
    //   以便将来需要在 application 层扩展分类统计时不破坏接口签名。
    // ================================================================

    @Override
    public List<FormCategoryVO> getCategoryList() {
        // 20260730-由 FormMarketController.loadFormMarketCategories() 接管
        return Collections.emptyList();
    }

    @Override
    public List<FormMarketCategoryCount> getCategoryCounts() {
        // 20260825-统计各市场属性分类下的已发布表单数量，前端用做分类按钮角标
        // 如"精品表单(4)"。UNION ALL 查询结果 code 依次为 recommend/boutique/selected/useMost/justIn
        return formMarketMapper.selectCategoryCounts();
    }

    // ================================================================
    // 推荐 / 热门
    // ================================================================

    @Override
    public List<FormMarketVO> getRecommendForms(Integer limit) {
        if (limit == null || limit <= 0) limit = 10;
        return formMarketMapper.selectRecommend(limit).stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
    }

    @Override
    public List<FormMarketVO> getHotForms(Integer limit) {
        if (limit == null || limit <= 0) limit = 10;
        return formMarketMapper.selectHot(limit).stream()
                .map(this::convertToVO)
                .collect(Collectors.toList());
    }

    // ================================================================
    // 内部工具方法
    // ================================================================

    private FormMarket findById(Long id) {
        FormMarket market = formMarketMapper.selectById(id);
        if (market == null) {
            throw new ServiceException("表单市场记录不存在: " + id);
        }
        return market;
    }

    private FormMarketVO convertToVO(FormMarket market) {
        if (market == null) return null;
        FormMarketVO vo = new FormMarketVO();
        BeanUtils.copyProperties(market, vo);
        BigDecimal price = market.getPrice();
        vo.setIsFree(price == null || price.compareTo(BigDecimal.ZERO) <= 0);
        return vo;
    }

    private void syncCategoryFormCount(String marketGroup, int delta) {
        if (!StringUtils.hasText(marketGroup)) return;
        try {
            formMarketMapper.updateCategoryFormCount(marketGroup, delta);
        } catch (Exception e) {
            log.warn("[syncCategoryFormCount] 同步分类数量失败: code={}, delta={}, err={}",
                    marketGroup, delta, e.getMessage());
        }
    }

    private String generateId() {
        return UUID.randomUUID().toString().replace("-", "");
    }
}
package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.form.domain.model.aggregate.FormMarket;
import org.flowengine.form.domain.model.aggregate.FormMarketCategoryCount;

import java.util.List;

/**
 * 20260730-陈伟华-表单市场 Mapper
 * <p>
 * 单表 CRUD 走 MyBatis-Plus BaseMapper，复杂查询走 XML。
 *
 * @author 陈伟华
 * @date 2026-04-16
 */
@Mapper
public interface FormMarketMapper extends BaseMapper<FormMarket> {

    /**
     * 根据 formId 查询市场记录（每张表单最多一条，依赖 uk_fe_form_market_form_id 唯一约束）
     */
    FormMarket selectByFormId(String formId);

    /**
     * 按 categoryId 查询（已发布 + 已审核）
     */
    List<FormMarket> selectByCategoryId(String categoryId);

    /**
     * 查询所有已发布表单（market_status='published' AND review_status='approved'）
     */
    List<FormMarket> selectPublished();

    /**
     * 查询推荐表单（recommend='1'）
     */
    List<FormMarket> selectRecommend(Integer limit);

    /**
     * 查询热门表单（按 use_count desc）
     */
    List<FormMarket> selectHot(Integer limit);

    /**
     * 同步更新表单的统计字段（收藏数）
     */
    int incrementFavoriteCount(Long marketId, int delta);

    /**
     * 同步更新表单的统计字段（浏览数）
     */
    int incrementViewCount(Long marketId, int delta);

    /**
     * 同步更新表单的统计字段（使用数）
     */
    int incrementUseCount(Long marketId, int delta);

    /**
     * 同步更新分类下的表单数量
     */
    int updateCategoryFormCount(String marketGroup, int delta);

    /**
     * 20260825-查询各市场属性分类下的已发布表单数量。
     * <p>
     * 统计条件：market_status='published' AND review_status='approved' AND del_flag=0。
     * 每个属性字段（recommend/boutique/selected/useMost/justIn）为 '1' 的计数。
     * 返回结果固定 5 行，code 分别为 recommend/boutique/selected/useMost/justIn。
     */
    List<FormMarketCategoryCount> selectCategoryCounts();
}
package org.flowengine.form.application.formmarket.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.form.application.formmarket.dto.FormCategoryVO;
import org.flowengine.form.application.formmarket.dto.FormMarketPublishDTO;
import org.flowengine.form.domain.model.aggregate.FormMarketCategoryCount;
import org.flowengine.form.application.formmarket.dto.FormMarketQueryDTO;
import org.flowengine.form.application.formmarket.dto.FormMarketVO;

import java.util.List;

/**
 * 20260730-陈伟华-表单市场应用服务接口
 */
public interface IFormMarketAppService {

    /**
     * 列表分页查询
     */
    Page<FormMarketVO> getMarketPage(FormMarketQueryDTO query);

    /**
     * 搜索表单（按 keyword 模糊匹配 formName / description / formId）
     */
    Page<FormMarketVO> searchForms(FormMarketQueryDTO query);

    /**
     * 详情（含 isFavorited 注入）
     */
    FormMarketVO getMarketDetail(Long id);

    /**
     * 手动发布（upsert，按 form_id 唯一）
     */
    Long publishForm(FormMarketPublishDTO dto);

    /**
     * 20260730-新增：表单设计器保存时的同步钩子
     * <p>
     * 当 form_design.shelves_market='1' 时，调用 publishForm 写入市场记录；
     * 当 shelves_market='0' 时，将已有市场记录下架。
     *
     * @return 市场记录 ID（下架时也可能返回 null）
     */
    Long syncFromFormDesign(FormMarketPublishDTO dto);

    /**
     * 下架
     */
    void unpublishForm(Long id);

    /**
     * 收藏
     */
    void favoriteForm(Long marketId);

    /**
     * 取消收藏
     */
    void unfavoriteForm(Long marketId);

    /**
     * 当前用户的收藏列表
     */
    List<FormMarketVO> getFavoriteList();

    /**
     * 使用市场表单（克隆为模板）
     */
    String useForm(Long marketId);

    /**
     * 获取市场分类列表
     */
    List<FormCategoryVO> getCategoryList();

    /**
     * 20260825-获取各市场属性分类下的表单数量统计。
     * 用于前端在分类按钮上显示角标，如"精品表单(4)"。
     * 仅统计已发布且已审核的表单。
     */
    List<FormMarketCategoryCount> getCategoryCounts();

    /**
     * 推荐表单
     */
    List<FormMarketVO> getRecommendForms(Integer limit);

    /**
     * 热门表单
     */
    List<FormMarketVO> getHotForms(Integer limit);
}
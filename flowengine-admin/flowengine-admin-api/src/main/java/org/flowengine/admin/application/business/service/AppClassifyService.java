package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.admin.application.dto.AppClassifyPageDTO;
import org.flowengine.admin.application.vo.AppClassifyTreeVO;
import org.flowengine.admin.application.vo.PageVO;
import org.flowengine.admin.domain.model.business.entity.AppClassifyEntity;

import java.util.List;

/**
 * 应用分类服务接口
 *
 * @author 陈伟华
 */
public interface AppClassifyService {

    /**
     * 分页查询
     */
    PageVO<AppClassifyEntity> page(AppClassifyPageDTO dto);

    /**
     * 获取所有分类
     */
    List<AppClassifyEntity> list();

    /**
     * 获取显示的分类
     */
    List<AppClassifyEntity> listShow();

    /**
     * 获取「在应用页面显示」开关已打开的分类（应用页面 /wecom/apps-standalone 专用）
     */
    List<AppClassifyEntity> listForAppPage();

    /**
     * 获取分类树形结构
     */
    List<AppClassifyTreeVO> getTree();

    /**
     * 根据ID获取分类
     */
    AppClassifyEntity getById(Long id);

    /**
     * 根据父级ID获取子分类
     */
    List<AppClassifyTreeVO> getChildrenByParentId(Long parentId);

    /**
     * 根据ID列表获取分类
     */
    List<AppClassifyEntity> listByIds(List<Long> ids);

    /**
     * 根据编码获取分类列表
     */
    List<AppClassifyEntity> listByCode(String classifyCode);

    /**
     * 根据名称获取分类列表
     */
    List<AppClassifyEntity> listByName(String classifyName);

    /**
     * 保存分类
     */
    void saveClassify(Object dto);

    /**
     * 删除分类
     */
    boolean deleteClassify(Long id);

    /**
     * 批量删除分类
     */
    boolean deleteBatch(List<Long> ids);

    /**
     * 检查分类编码唯一性（使用String类型，避免大数字精度丢失）
     * @param classifyCode 分类编码
     * @param excludeIdStr 排除的分类ID（String类型）
     */
    boolean checkCodeUniqueByString(String classifyCode, String excludeIdStr);

    /**
     * 检查分类名称唯一性（使用String类型，避免大数字精度丢失）
     * @param classifyName 分类名称
     * @param excludeIdStr 排除的分类ID（String类型）
     */
    boolean checkNameUniqueByString(String classifyName, String excludeIdStr);

    /**
     * 检查分类编码唯一性（使用Long类型，避免大数字精度丢失）
     * @param classifyCode 分类编码
     * @param excludeId 排除的分类ID（Long类型）
     */
    boolean checkCodeUniqueByLong(String classifyCode, Long excludeId);

    /**
     * 检查分类名称唯一性（使用Long类型，避免大数字精度丢失）
     * @param classifyName 分类名称
     * @param excludeId 排除的分类ID（Long类型）
     */
    boolean checkNameUniqueByLong(String classifyName, Long excludeId);

    /**
     * 根据业务类型获取分类树
     * @param businessType 业务类型（如：form-表单）
     */
    List<AppClassifyTreeVO> getTreeByBusinessType(String businessType);

    /**
     * 检查一级分类的业务类型是否重复
     * @param businessType 业务类型
     * @param excludeId 排除的分类ID（编辑时排除自身）
     * @return 是否唯一
     */
    boolean checkBusinessTypeUnique(String businessType, Long excludeId);
}

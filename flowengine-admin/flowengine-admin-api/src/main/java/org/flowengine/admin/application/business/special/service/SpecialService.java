package org.flowengine.admin.application.business.special.service;

import org.flowengine.admin.application.business.special.dto.*;
import org.flowengine.admin.domain.model.business.special.entity.*;
import com.baomidou.mybatisplus.core.metadata.IPage;

import java.util.List;

/**
 * 专题管理 Service 接口
 *
 * @author ChenWeihua
 */
public interface SpecialService {

    // ==================== 服务专题 ====================
    List<SpecialPO> listServiceSpecial();
    SpecialPO getServiceSpecialById(String id);
    boolean saveServiceSpecial(SpecialPO special);
    boolean deleteServiceSpecial(String id);

    // ==================== 办事专题 ====================
    List<SpecialPO> listWorkSpecial();
    SpecialPO getWorkSpecialById(String id);
    boolean saveWorkSpecial(SpecialPO special);
    boolean deleteWorkSpecial(String id);

    // ==================== 系统专题 ====================
    List<SpecialPO> listAppSpecial();
    SpecialPO getAppSpecialById(String id);
    boolean saveAppSpecial(SpecialPO special);
    boolean deleteAppSpecial(String id);

    // ==================== 登录配置 ====================
    List<SystemLoginConfigPO> listLoginConfig(String systemId, String configType);
    boolean saveLoginConfig(SystemLoginConfigPO config);
    boolean deleteLoginConfig(String id);
    boolean chooseLoginConfig(String systemId, List<String> configIds);

    // ==================== 统一专题操作 ====================

    /**
     * 分页查询专题
     */
    IPage<SpecialPO> pageSpecial(SpecialQueryDTO query);

    /**
     * 获取专题详情（包含关联数据）
     */
    SpecialPO getSpecialDetail(String id, String specialType);

    /**
     * 保存专题（统一接口，支持所有类型）
     */
    boolean saveSpecial(SpecialSaveDTO dto);

    /**
     * 删除专题（统一接口）
     */
    boolean deleteSpecial(String id, String specialType);

    /**
     * 审核专题
     */
    boolean auditSpecial(SpecialAuditDTO dto);

    /**
     * 更新专题浏览次数
     */
    boolean incrementViewCount(String id, String specialType);

    /**
     * 更新专题点赞次数
     */
    boolean incrementLikeCount(String id, String specialType);

    /**
     * 获取首页轮播图
     */
    List<SpecialBannerPO> listIndexBanners();

    /**
     * 获取专题分类
     */
    List<SpecialClassifyPO> listClassify(String specialType);
}

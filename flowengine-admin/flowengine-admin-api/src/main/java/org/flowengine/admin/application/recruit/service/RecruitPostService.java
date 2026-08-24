package org.flowengine.admin.application.recruit.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.recruit.dto.*;
import org.flowengine.admin.domain.model.recruit.entity.RecruitPostEntity;

import java.util.List;

/**
 * 招聘信息服务接口
 *
 * @author 陈伟华
 */
public interface RecruitPostService {

    /**
     * 分页查询招聘信息
     */
    IPage<RecruitPostEntity> page(RecruitPostQueryDTO query);

    /**
     * 查询热门招聘信息
     */
    List<RecruitPostEntity> getHotList(Integer limit);

    /**
     * 获取公开招聘信息列表
     */
    IPage<RecruitPostEntity> getPublicPage(RecruitPostQueryDTO query);

    /**
     * 根据ID查询
     */
    RecruitPostEntity getById(Long id);

    /**
     * 获取公开招聘信息详情
     */
    RecruitPostEntity getPublicById(Long id);

    /**
     * 新增招聘信息
     */
    RecruitPostEntity create(RecruitPostSaveDTO dto);

    /**
     * 更新招聘信息
     */
    RecruitPostEntity update(RecruitPostSaveDTO dto);

    /**
     * 删除招聘信息
     */
    boolean delete(Long id);

    /**
     * 批量删除招聘信息
     */
    int deleteBatch(String ids);

    /**
     * 更新招聘信息状态
     */
    boolean updateStatus(Long id, String status);
}

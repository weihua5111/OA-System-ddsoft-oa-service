package org.flowengine.admin.application.recruit.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.admin.application.recruit.dto.ResumeAuditDTO;
import org.flowengine.admin.application.recruit.dto.ResumeQueryDTO;
import org.flowengine.admin.application.recruit.dto.ResumeSaveDTO;
import org.flowengine.admin.domain.model.recruit.entity.ResumeEntity;

import java.util.List;
import java.util.Map;

/**
 * 简历服务接口
 *
 * @author 陈伟华
 */
public interface ResumeService {

    /**
     * 分页查询简历
     */
    IPage<ResumeEntity> page(ResumeQueryDTO query);

    /**
     * 查询我的投递记录
     */
    IPage<ResumeEntity> getMyPage(ResumeQueryDTO query);

    /**
     * 根据ID查询
     */
    ResumeEntity getById(Long id);

    /**
     * 新增简历（提交）
     */
    ResumeEntity create(ResumeSaveDTO dto);

    /**
     * 更新简历
     */
    ResumeEntity update(ResumeSaveDTO dto);

    /**
     * 删除简历
     */
    boolean delete(Long id);

    /**
     * 审核简历
     */
    boolean audit(Long id, ResumeAuditDTO dto);

    /**
     * 取消投递
     */
    boolean cancel(Long id);

    /**
     * 获取简历统计
     */
    Map<String, Object> getStatistics();

    /**
     * 根据岗位ID查询简历
     */
    List<ResumeEntity> getByPostId(Long postId);

    /**
     * 根据用户ID查询简历
     */
    List<ResumeEntity> getByUserId(Long userId);
}

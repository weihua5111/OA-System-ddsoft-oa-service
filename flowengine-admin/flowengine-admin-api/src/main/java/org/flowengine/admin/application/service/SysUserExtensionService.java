package org.flowengine.admin.application.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.domain.entity.SysUserContact;
import org.flowengine.admin.domain.entity.SysUserDegree;
import org.flowengine.admin.domain.entity.SysUserExtension;
import org.flowengine.admin.domain.entity.SysUserJob;
import org.flowengine.admin.infrastructure.mapper.SysUserContactMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserDegreeMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserExtensionMapper;
import org.flowengine.admin.infrastructure.mapper.SysUserJobMapper;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户扩展信息服务
 * 高性能设计：
 * 1. 无事务注解，Mapper自动事务
 * 2. 逻辑删除，保护数据
 * 3. 批量操作支持
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SysUserExtensionService {

    private final SysUserJobMapper userJobMapper;
    private final SysUserDegreeMapper userDegreeMapper;
    private final SysUserContactMapper userContactMapper;
    private final SysUserExtensionMapper userExtensionMapper;

    // ==================== 工作经历 ====================

    /**
     * 查询用户工作经历列表
     */
    public List<SysUserJob> getUserJobs(Long userId) {
        return userJobMapper.selectByUserId(userId);
    }

    /**
     * 查询单个工作经历
     */
    public SysUserJob getUserJob(Long jobId) {
        return userJobMapper.selectByJobId(jobId);
    }

    /**
     * 新增工作经历
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addUserJob(SysUserJob job) {
        job.setDelFlag("0");
        job.setCreateTime(LocalDateTime.now());
        job.setCreateBy(getCurrentUsername());
        return userJobMapper.insert(job) > 0;
    }

    /**
     * 更新工作经历
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUserJob(SysUserJob job) {
        job.setUpdateTime(LocalDateTime.now());
        job.setUpdateBy(getCurrentUsername());
        return userJobMapper.updateById(job) > 0;
    }

    /**
     * 删除工作经历
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserJob(Long jobId) {
        return userJobMapper.deleteByJobId(jobId) > 0;
    }

    /**
     * 删除用户所有工作经历
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserJobs(Long userId) {
        return userJobMapper.deleteByUserId(userId) > 0;
    }

    // ==================== 学历信息 ====================

    /**
     * 查询用户学历列表
     */
    public List<SysUserDegree> getUserDegrees(Long userId) {
        return userDegreeMapper.selectByUserId(userId);
    }

    /**
     * 查询单个学历
     */
    public SysUserDegree getUserDegree(Long degreeId) {
        return userDegreeMapper.selectByDegreeId(degreeId);
    }

    /**
     * 新增学历
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addUserDegree(SysUserDegree degree) {
        degree.setDelFlag("0");
        degree.setCreateTime(LocalDateTime.now());
        degree.setCreateBy(getCurrentUsername());
        return userDegreeMapper.insert(degree) > 0;
    }

    /**
     * 更新学历
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUserDegree(SysUserDegree degree) {
        degree.setUpdateTime(LocalDateTime.now());
        degree.setUpdateBy(getCurrentUsername());
        return userDegreeMapper.updateById(degree) > 0;
    }

    /**
     * 删除学历
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserDegree(Long degreeId) {
        return userDegreeMapper.deleteByDegreeId(degreeId) > 0;
    }

    /**
     * 删除用户所有学历
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserDegrees(Long userId) {
        return userDegreeMapper.deleteByUserId(userId) > 0;
    }

    // ==================== 紧急联系人 ====================

    /**
     * 查询用户联系人列表
     */
    public List<SysUserContact> getUserContacts(Long userId) {
        return userContactMapper.selectByUserId(userId);
    }

    /**
     * 查询单个联系人
     */
    public SysUserContact getUserContact(Long contactId) {
        return userContactMapper.selectByContactId(contactId);
    }

    /**
     * 新增联系人
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean addUserContact(SysUserContact contact) {
        contact.setDelFlag("0");
        contact.setCreateTime(LocalDateTime.now());
        contact.setCreateBy(getCurrentUsername());
        return userContactMapper.insert(contact) > 0;
    }

    /**
     * 更新联系人
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUserContact(SysUserContact contact) {
        contact.setUpdateTime(LocalDateTime.now());
        contact.setUpdateBy(getCurrentUsername());
        return userContactMapper.updateById(contact) > 0;
    }

    /**
     * 删除联系人
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserContact(Long contactId) {
        return userContactMapper.deleteByContactId(contactId) > 0;
    }

    /**
     * 删除用户所有联系人
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserContacts(Long userId) {
        return userContactMapper.deleteByUserId(userId) > 0;
    }

    // ==================== 用户扩展信息 ====================

    /**
     * 查询用户扩展信息
     */
    public SysUserExtension getUserExtension(Long userId) {
        return userExtensionMapper.selectByUserId(userId);
    }

    /**
     * 保存用户扩展信息（存在则更新，不存在则插入）
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveUserExtension(SysUserExtension extension) {
        extension.setDelFlag("0");
        if (extension.getCreateTime() == null) {
            extension.setCreateTime(LocalDateTime.now());
        }
        if (extension.getCreateBy() == null) {
            extension.setCreateBy(getCurrentUsername());
        }
        extension.setUpdateTime(LocalDateTime.now());
        extension.setUpdateBy(getCurrentUsername());
        return userExtensionMapper.upsert(extension) > 0;
    }

    /**
     * 更新用户扩展信息
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean updateUserExtension(SysUserExtension extension) {
        extension.setUpdateTime(LocalDateTime.now());
        extension.setUpdateBy(getCurrentUsername());
        return userExtensionMapper.updateById(extension) > 0;
    }

    /**
     * 当前登录用户保存自己的扩展档案（个人中心「个人信息」）
     * <p>与 {@link #saveUserExtension} 的区别：这里走 updateById，依赖 MyBatis-Plus 全局
     * updateStrategy=NOT_NULL，只更新请求里非 null 的列。个人中心只提交「个人信息」相关
     * 字段，不能把血型、紧急联系人等 HR 维护的列一起清空；需要清空某个字段时传空字符串。
     * <p>userId / 主键均以登录态和库内记录为准，避免前端伪造 id 改到他人档案。
     *
     * @param extension 个人中心提交的档案字段（userId 已由 Controller 从登录态写入）
     * @return 是否保存成功
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean saveMyExtension(SysUserExtension extension) {
        String username = LoginHelper.getUsername();
        extension.setUpdateBy(username);
        extension.setUpdateTime(LocalDateTime.now());
        SysUserExtension exist = userExtensionMapper.selectByUserId(extension.getUserId());
        if (exist == null) {
            extension.setExtensionId(null);
            extension.setDelFlag("0");
            extension.setCreateBy(username);
            extension.setCreateTime(LocalDateTime.now());
            return userExtensionMapper.insert(extension) > 0;
        }
        extension.setExtensionId(exist.getExtensionId());
        int rows = userExtensionMapper.updateById(extension);
        /*
         * 生日/首次参加工作日期需要支持「清空」：全局 updateStrategy=NOT_NULL 会忽略 null，
         * 所以前端清空时额外带 clearBirthday / clearFirstWorkDate 标记，这里补一次定向 set null。
         * 只加标记才执行，避免保存其它字段时误清空日期。
         */
        if (Boolean.TRUE.equals(extension.getClearBirthday()) || Boolean.TRUE.equals(extension.getClearFirstWorkDate())) {
            LambdaUpdateWrapper<SysUserExtension> wrapper = new LambdaUpdateWrapper<SysUserExtension>()
                .eq(SysUserExtension::getExtensionId, exist.getExtensionId())
                .set(SysUserExtension::getUpdateBy, username)
                .set(SysUserExtension::getUpdateTime, LocalDateTime.now());
            if (Boolean.TRUE.equals(extension.getClearBirthday())) {
                wrapper.set(SysUserExtension::getBirthday, null);
            }
            if (Boolean.TRUE.equals(extension.getClearFirstWorkDate())) {
                wrapper.set(SysUserExtension::getFirstWorkDate, null);
            }
            rows += userExtensionMapper.update(null, wrapper);
        }
        return rows > 0;
    }

    /**
     * 删除用户扩展信息
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserExtension(Long userId) {
        return userExtensionMapper.deleteByUserId(userId) > 0;
    }

    /**
     * 批量删除用户扩展信息
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteUserExtensions(List<Long> userIds) {
        return userExtensionMapper.deleteByUserIds(userIds) > 0;
    }

    /**
     * 根据员工状态查询
     */
    public List<SysUserExtension> getByEmployeeStatus(String employeeStatus) {
        return userExtensionMapper.selectByEmployeeStatus(employeeStatus);
    }

    // ==================== 辅助方法 ====================

    /**
     * 获取当前用户名
     */
    private String getCurrentUsername() {
        // TODO: 从安全上下文获取当前用户名
        return "system";
    }
}

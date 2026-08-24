package org.flowengine.admin.application.business.special.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.admin.application.business.special.dto.*;
import org.flowengine.admin.application.business.special.service.SpecialBannerService;
import org.flowengine.admin.application.business.special.service.SpecialClassifyService;
import org.flowengine.admin.application.business.special.service.SpecialService;
import org.flowengine.admin.domain.model.business.special.entity.*;
import org.flowengine.admin.infrastructure.business.special.mapper.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class SpecialServiceImpl implements SpecialService {

    private final SpecialMapper specialMapper;
    private final SpecialBannerService bannerService;
    private final SpecialClassifyService classifyService;
    private final SpecialUserMapper specialUserMapper;
    private final SpecialOfficeMapper specialOfficeMapper;
    private final SpecialRoleMapper specialRoleMapper;
    private final SpecialDataFileMapper specialDataFileMapper;

    private static final String DEL_FLAG_NORMAL = "0";
    private static final String DEL_FLAG_DELETED = "1";

    // ==================== 服务专题 ====================

    @Override
    public List<SpecialPO> listServiceSpecial() {
        return specialMapper.selectServiceSpecialAll();
    }

    @Override
    public SpecialPO getServiceSpecialById(String id) {
        return specialMapper.selectServiceById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveServiceSpecial(SpecialPO special) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        if (special.getId() == null || special.getId().isBlank()) {
            special.setId(IdWorker.getIdStr());
            special.setDelFlag(DEL_FLAG_NORMAL);
            special.setCreateBy(now);
            special.setCreateTime(nowTime);
            special.setUpdateBy(now);
            special.setUpdateTime(nowTime);
            special.setViewCount(0);
            special.setLikeCount(0);

            int rows = specialMapper.insertServiceSpecial(special);
            log.info("新增服务专题成功, id={}, name={}", special.getId(), special.getName());
            return rows > 0;
        } else {
            special.setUpdateBy(now);
            special.setUpdateTime(nowTime);

            int rows = specialMapper.updateServiceSpecial(special);
            log.info("更新服务专题成功, id={}, name={}", special.getId(), special.getName());
            return rows > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteServiceSpecial(String id) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        int rows = specialMapper.deleteServiceSpecial(id, now, nowTime);
        log.info("删除服务专题, id={}, rows={}", id, rows);
        return rows > 0;
    }

    // ==================== 办事专题 ====================

    @Override
    public List<SpecialPO> listWorkSpecial() {
        return specialMapper.selectWorkSpecialAll();
    }

    @Override
    public SpecialPO getWorkSpecialById(String id) {
        return specialMapper.selectWorkById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveWorkSpecial(SpecialPO special) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        if (special.getId() == null || special.getId().isBlank()) {
            special.setId(IdWorker.getIdStr());
            special.setDelFlag(DEL_FLAG_NORMAL);
            special.setCreateBy(now);
            special.setCreateTime(nowTime);
            special.setUpdateBy(now);
            special.setUpdateTime(nowTime);
            special.setViewCount(0);
            special.setLikeCount(0);

            int rows = specialMapper.insertWorkSpecial(special);
            log.info("新增办事专题成功, id={}, name={}", special.getId(), special.getName());
            return rows > 0;
        } else {
            special.setUpdateBy(now);
            special.setUpdateTime(nowTime);

            int rows = specialMapper.updateWorkSpecial(special);
            log.info("更新办事专题成功, id={}, name={}", special.getId(), special.getName());
            return rows > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteWorkSpecial(String id) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        int rows = specialMapper.deleteWorkSpecial(id, now, nowTime);
        log.info("删除办事专题, id={}, rows={}", id, rows);
        return rows > 0;
    }

    // ==================== 应用专题 ====================

    @Override
    public List<SpecialPO> listAppSpecial() {
        return specialMapper.selectAppSpecialAll();
    }

    @Override
    public SpecialPO getAppSpecialById(String id) {
        return specialMapper.selectAppById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveAppSpecial(SpecialPO special) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        if (special.getId() == null || special.getId().isBlank()) {
            special.setId(IdWorker.getIdStr());
            special.setDelFlag(DEL_FLAG_NORMAL);
            special.setCreateBy(now);
            special.setCreateTime(nowTime);
            special.setUpdateBy(now);
            special.setUpdateTime(nowTime);
            special.setViewCount(0);
            special.setLikeCount(0);

            int rows = specialMapper.insertAppSpecial(special);
            log.info("新增应用专题成功, id={}, name={}", special.getId(), special.getName());
            return rows > 0;
        } else {
            special.setUpdateBy(now);
            special.setUpdateTime(nowTime);

            int rows = specialMapper.updateAppSpecial(special);
            log.info("更新应用专题成功, id={}, name={}", special.getId(), special.getName());
            return rows > 0;
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteAppSpecial(String id) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        int rows = specialMapper.deleteAppSpecial(id, now, nowTime);
        log.info("删除应用专题, id={}, rows={}", id, rows);
        return rows > 0;
    }

    // ==================== 登录配置 ====================

    @Override
    public List<SystemLoginConfigPO> listLoginConfig(String systemId, String configType) {
        return specialMapper.selectBySystemIdAndType(systemId, configType);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveLoginConfig(SystemLoginConfigPO config) {
        log.info("保存登录配置, systemId={}, key={}", config.getSystemId(), config.getConfigKey());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteLoginConfig(String id) {
        log.info("删除登录配置, id={}", id);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean chooseLoginConfig(String systemId, List<String> configIds) {
        log.info("选择登录配置, systemId={}, configIds={}", systemId, configIds);
        return true;
    }

    // ==================== 统一专题操作 ====================

    @Override
    public IPage<SpecialPO> pageSpecial(SpecialQueryDTO query) {
        Page<SpecialPO> page = new Page<>(query.getPageNo(), query.getPageSize());
        LambdaQueryWrapper<SpecialPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(SpecialPO::getDelFlag, DEL_FLAG_NORMAL);

        if (query.getSpecialType() != null && !query.getSpecialType().isBlank()) {
            wrapper.apply("1=1");
        }

        if (query.getName() != null && !query.getName().isBlank()) {
            wrapper.like(SpecialPO::getName, query.getName());
        }

        if (query.getStatus() != null && !query.getStatus().isBlank()) {
            wrapper.eq(SpecialPO::getStatus, query.getStatus());
        }

        if (query.getAuditStatus() != null && !query.getAuditStatus().isBlank()) {
            wrapper.eq(SpecialPO::getAuditStatus, query.getAuditStatus());
        }

        if (query.getClassifyCode() != null && !query.getClassifyCode().isBlank()) {
            wrapper.eq(SpecialPO::getClassifyCode, query.getClassifyCode());
        }

        wrapper.orderByDesc(SpecialPO::getCreateTime);
        Page<SpecialPO> result = specialMapper.selectPage(page, wrapper);

        if (Boolean.TRUE.equals(query.getWithRelations())) {
            for (SpecialPO record : result.getRecords()) {
                loadRelations(record);
            }
        }

        return result;
    }

    @Override
    public SpecialPO getSpecialDetail(String id, String specialType) {
        SpecialPO special = getSpecialByType(id, specialType);
        if (special != null) {
            loadRelations(special);
        }
        return special;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean saveSpecial(SpecialSaveDTO dto) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        SpecialPO special = new SpecialPO();
        boolean isNew = (dto.getId() == null || dto.getId().isBlank());

        if (isNew) {
            special.setId(IdWorker.getIdStr());
            special.setDelFlag(DEL_FLAG_NORMAL);
            special.setCreateBy(now);
            special.setCreateTime(nowTime);
            special.setViewCount(0);
            special.setLikeCount(0);
            special.setStudyCount(0);
            special.setFollowerCount(0);
            special.setFollowingCount(0);
        } else {
            special = getSpecialByType(dto.getId(), dto.getSpecialType());
            if (special == null) {
                log.warn("专题不存在, id={}", dto.getId());
                return false;
            }
        }

        special.setName(dto.getName());
        special.setTitle(dto.getTitle());
        special.setSubTitle(dto.getSubTitle());
        special.setSynopsis(dto.getSynopsis());
        special.setCoverImage(dto.getCoverImage());
        special.setContent(dto.getContent());
        special.setSortOrder(dto.getSortOrder() != null ? dto.getSortOrder() : 0);
        special.setStatus(dto.getStatus() != null ? dto.getStatus() : SpecialPO.STATUS_ENABLED);
        special.setLabelOne(dto.getLabelOne());
        special.setLabelTwo(dto.getLabelTwo());
        special.setLabelTree(dto.getLabelTree());
        special.setAuthor(dto.getAuthor());
        special.setAuthorAvatar(dto.getAuthorAvatar());
        special.setAuthorSignature(dto.getAuthorSignature());
        special.setClassifyCode(dto.getClassifyCode());
        special.setEnableAuth(dto.getEnableAuth());
        special.setUpdateBy(now);
        special.setUpdateTime(nowTime);

        boolean result = saveSpecialByType(special, dto.getSpecialType());
        if (!result) {
            return false;
        }

        if (dto.getAuthUserIds() != null) {
            saveSpecialUsers(special.getId(), dto.getSpecialType(), dto.getAuthUserIds());
        }
        if (dto.getAuthDeptIds() != null) {
            saveSpecialOffices(special.getId(), dto.getSpecialType(), dto.getAuthDeptIds());
        }
        if (dto.getAuthRoleIds() != null) {
            saveSpecialRoles(special.getId(), dto.getSpecialType(), dto.getAuthRoleIds());
        }
        if (dto.getDataFiles() != null) {
            saveDataFiles(special.getId(), dto.getSpecialType(), dto.getDataFiles());
        }

        log.info("{}专题成功, id={}, name={}", isNew ? "新增" : "更新", special.getId(), special.getName());
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteSpecial(String id, String specialType) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        SpecialPO special = getSpecialByType(id, specialType);
        if (special == null) {
            log.warn("专题不存在, id={}", id);
            return false;
        }

        special.setDelFlag(DEL_FLAG_DELETED);
        special.setUpdateBy(now);
        special.setUpdateTime(nowTime);

        boolean result = updateSpecialByType(special, specialType);
        log.info("删除专题, id={}, specialType={}, rows={}", id, specialType, result);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean auditSpecial(SpecialAuditDTO dto) {
        String now = getNowUser();
        LocalDateTime nowTime = LocalDateTime.now();

        SpecialPO special = getSpecialByType(dto.getId(), dto.getSpecialType());
        if (special == null) {
            log.warn("专题不存在, id={}", dto.getId());
            return false;
        }

        special.setAuditStatus(dto.getAuditStatus());
        special.setAuditRemark(dto.getAuditRemark());
        special.setUpdateBy(now);
        special.setUpdateTime(nowTime);

        boolean result = updateSpecialByType(special, dto.getSpecialType());
        log.info("审核专题, id={}, status={}, rows={}", dto.getId(), dto.getAuditStatus(), result);
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean incrementViewCount(String id, String specialType) {
        log.debug("增加专题浏览次数, id={}", id);
        return true;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean incrementLikeCount(String id, String specialType) {
        log.debug("增加专题点赞次数, id={}", id);
        return true;
    }

    @Override
    public List<SpecialBannerPO> listIndexBanners() {
        return bannerService.listIndexBanners();
    }

    @Override
    public List<SpecialClassifyPO> listClassify(String specialType) {
        if (specialType == null || specialType.isBlank()) {
            return classifyService.listEnabled();
        }
        return classifyService.listBySpecialType(specialType);
    }

    // ==================== 私有方法 ====================

    private SpecialPO getSpecialByType(String id, String specialType) {
        if (SpecialPO.TYPE_SERVICE.equals(specialType)) {
            return specialMapper.selectServiceById(id);
        } else if (SpecialPO.TYPE_WORK.equals(specialType)) {
            return specialMapper.selectWorkById(id);
        } else if (SpecialPO.TYPE_APP.equals(specialType)) {
            return specialMapper.selectAppById(id);
        }
        return specialMapper.selectServiceById(id);
    }

    private boolean saveSpecialByType(SpecialPO special, String specialType) {
        if (special.getId() == null || special.getId().isBlank()) {
            if (SpecialPO.TYPE_SERVICE.equals(specialType)) {
                return specialMapper.insertServiceSpecial(special) > 0;
            } else if (SpecialPO.TYPE_WORK.equals(specialType)) {
                return specialMapper.insertWorkSpecial(special) > 0;
            } else if (SpecialPO.TYPE_APP.equals(specialType)) {
                return specialMapper.insertAppSpecial(special) > 0;
            }
        } else {
            return updateSpecialByType(special, specialType);
        }
        return false;
    }

    private boolean updateSpecialByType(SpecialPO special, String specialType) {
        if (SpecialPO.TYPE_SERVICE.equals(specialType)) {
            return specialMapper.updateServiceSpecial(special) > 0;
        } else if (SpecialPO.TYPE_WORK.equals(specialType)) {
            return specialMapper.updateWorkSpecial(special) > 0;
        } else if (SpecialPO.TYPE_APP.equals(specialType)) {
            return specialMapper.updateAppSpecial(special) > 0;
        }
        return false;
    }

    private void loadRelations(SpecialPO special) {
        List<Long> userIds = specialUserMapper.selectUserIdsBySpecialId(special.getId());
        if (!userIds.isEmpty()) {
            List<SpecialUserPO> users = new ArrayList<>();
            for (Long userId : userIds) {
                SpecialUserPO user = new SpecialUserPO();
                user.setUserId(userId);
                users.add(user);
            }
            special.setSpecialUserList(users);
        }

        List<Long> officeIds = specialOfficeMapper.selectOfficeIdsBySpecialId(special.getId());
        if (!officeIds.isEmpty()) {
            List<SpecialOfficePO> offices = new ArrayList<>();
            for (Long officeId : officeIds) {
                SpecialOfficePO office = new SpecialOfficePO();
                office.setOfficeId(officeId);
                offices.add(office);
            }
            special.setSpecialOfficeList(offices);
        }

        List<Long> roleIds = specialRoleMapper.selectRoleIdsBySpecialId(special.getId());
        if (!roleIds.isEmpty()) {
            List<SpecialRolePO> roles = new ArrayList<>();
            for (Long roleId : roleIds) {
                SpecialRolePO role = new SpecialRolePO();
                role.setRoleId(roleId);
                roles.add(role);
            }
            special.setSpecialRoleList(roles);
        }

        List<SpecialDataFilePO> files = specialDataFileMapper.selectBySpecialId(special.getId());
        if (!files.isEmpty()) {
            special.setDataFileList(files);
        }
    }

    private void saveSpecialUsers(String specialId, String specialType, List<Long> userIds) {
        for (Long userId : userIds) {
            SpecialUserPO user = new SpecialUserPO();
            user.setId(IdWorker.getIdStr());
            user.setSpecialId(specialId);
            user.setUserId(userId);
            user.setSpecialType(specialType);
            user.setDelFlag(DEL_FLAG_NORMAL);
            specialUserMapper.insert(user);
        }
    }

    private void saveSpecialOffices(String specialId, String specialType, List<Long> officeIds) {
        for (Long officeId : officeIds) {
            SpecialOfficePO office = new SpecialOfficePO();
            office.setId(IdWorker.getIdStr());
            office.setSpecialId(specialId);
            office.setOfficeId(officeId);
            office.setSpecialType(specialType);
            office.setDelFlag(DEL_FLAG_NORMAL);
            specialOfficeMapper.insert(office);
        }
    }

    private void saveSpecialRoles(String specialId, String specialType, List<Long> roleIds) {
        for (Long roleId : roleIds) {
            SpecialRolePO role = new SpecialRolePO();
            role.setId(IdWorker.getIdStr());
            role.setSpecialId(specialId);
            role.setRoleId(roleId);
            role.setSpecialType(specialType);
            role.setDelFlag(DEL_FLAG_NORMAL);
            specialRoleMapper.insert(role);
        }
    }

    private void saveDataFiles(String specialId, String specialType, List<DataFileDTO> files) {
        int sort = 0;
        for (DataFileDTO file : files) {
            SpecialDataFilePO dataFile = new SpecialDataFilePO();
            dataFile.setId(IdWorker.getIdStr());
            dataFile.setSpecialId(specialId);
            dataFile.setFileName(file.getFileName());
            dataFile.setFilePath(file.getFilePath());
            dataFile.setFileSize(file.getFileSize());
            dataFile.setFileType(file.getFileType());
            dataFile.setSortOrder(sort++);
            dataFile.setSpecialType(specialType);
            dataFile.setDelFlag(DEL_FLAG_NORMAL);
            specialDataFileMapper.insert(dataFile);
        }
    }

    private String getNowUser() {
        try {
            if (StpUtil.isLogin()) {
                return StpUtil.getLoginIdAsString();
            }
        } catch (Exception e) {
            log.debug("获取当前用户失败", e);
        }
        return "system";
    }
}

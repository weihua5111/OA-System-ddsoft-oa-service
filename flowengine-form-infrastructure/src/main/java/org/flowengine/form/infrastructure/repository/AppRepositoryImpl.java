package org.flowengine.form.infrastructure.repository;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.form.domain.model.aggregate.App;
import org.flowengine.form.domain.repository.AppRepository;
import org.flowengine.form.infrastructure.mapper.AppMapper;
import org.flowengine.infrastructure.form.persistence.AppPO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 应用仓储实现
 *
 * @author 陈伟华
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class AppRepositoryImpl implements AppRepository {

    private final AppMapper appMapper;

    @Override
    public Optional<App> findById(String id) {
        AppPO po = appMapper.selectById(id);
        return po != null ? Optional.of(convertToDomain(po)) : Optional.empty();
    }

    @Override
    public Optional<App> findByUuid(String uuid) {
        AppPO po = appMapper.selectByUuid(uuid);
        return po != null ? Optional.of(convertToDomain(po)) : Optional.empty();
    }

    @Override
    public List<App> findByIds(List<String> ids) {
        return appMapper.selectByIds(ids).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<App> findByGroupId(String groupId) {
        return appMapper.selectByGroupId(groupId).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<App> findByGroupIds(List<String> groupIds) {
        return appMapper.selectByGroupIds(groupIds).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<App> findAllOrderBy(String order) {
        return appMapper.selectAllOrderBy(order).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<App> findByCondition(String appName, String appGroup,
                                     Integer appShowStatus, String order) {
        return appMapper.selectByCondition(appName, appGroup, appShowStatus, order).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public List<App> findPage(String appName, String appGroup, Integer appShowStatus,
                              String appType, String appIndustry, String option,
                              String ranking, String boutique, String recommend,
                              String order, int offset, int limit) {
        return appMapper.selectPage(appName, appGroup, appShowStatus,
                appType, appIndustry, option, ranking, boutique, recommend,
                order, offset, limit).stream()
                .map(this::convertToDomain)
                .collect(Collectors.toList());
    }

    @Override
    public long countByCondition(String appName, String appGroup, Integer appShowStatus,
                                 String appType, String appIndustry, String option,
                                 String ranking, String boutique, String recommend) {
        return appMapper.countByCondition(appName, appGroup, appShowStatus,
                appType, appIndustry, option, ranking, boutique, recommend);
    }

    @Override
    public long countByGroupId(String groupId) {
        return appMapper.countByGroupId(groupId);
    }

    @Override
    public App save(App app) {
        if (app.getId() == null || app.getId().isEmpty()) {
            // 使用 MyBatis-Plus 雪花算法生成数字 ID，兼容数据库 bigint 类型
            app.setId(String.valueOf(IdWorker.getId()));
        }
        AppPO po = convertToPO(app);
        if (appMapper.selectById(po.getId()) != null) {
            appMapper.updateById(po);
        } else {
            appMapper.insert(po);
        }
        app.setId(po.getId() == null ? null : String.valueOf(po.getId()));
        return app;
    }

    @Override
    public void deleteById(String id) {
        AppPO po = appMapper.selectById(id);
        if (po != null) {
            // 逻辑删除：del_flag 列类型为 varchar，写入字符串 '1'
            po.setDelFlag("1");
            appMapper.updateById(po);
        }
    }

    private App convertToDomain(AppPO po) {
        App app = new App();
        app.setId(po.getId() == null ? null : String.valueOf(po.getId()));
        app.setUuid(po.getUuid());
        app.setAppName(po.getAppName());
        app.setAppNoun(po.getAppNoun());
        app.setSource(po.getSource());
        app.setLinkType(po.getLinkType());
        app.setLinkUrl(po.getLinkUrl());
        app.setOpenMode(po.getOpenMode());
        app.setTableFormId(po.getTableFormId());
        app.setDataSelectorId(po.getDataSelectorId());
        app.setBusFlowId(po.getBusFlowId());
        app.setBusFlowStepId(po.getBusFlowStepId());
        app.setWebIcon(po.getWebIcon());
        app.setAppIcon(po.getAppIcon());
        app.setAppGroup(po.getAppGroup());
        app.setSubscriptUrl(po.getSubscriptUrl());
        app.setAppShowStatus(po.getAppShowStatus());
        app.setSortNo(po.getSortNo());
        app.setMenuId(po.getMenuId());
        app.setModelId(po.getModelId());
        app.setOaOpenType(po.getOaOpenType());
        app.setAppDescription(po.getAppDescription());
        app.setPrice(po.getPrice());
        app.setIsTrial(po.getIsTrial());
        app.setTrialDay(po.getTrialDay());
        app.setTrialVesion(po.getTrialVesion());
        app.setComputerIcon(po.getComputerIcon());
        app.setPhoneIcon(po.getPhoneIcon());
        app.setTableIcon(po.getTableIcon());
        app.setPopUpHeight(po.getPopUpHeight());
        app.setPopUpWidth(po.getPopUpWidth());
        app.setCreateBy(po.getCreateBy());
        app.setCreateTime(po.getCreateTime());
        app.setUpdateBy(po.getUpdateBy());
        app.setUpdateTime(po.getUpdateTime());
        app.setDelFlag("1".equals(po.getDelFlag()) ? 1 : 0);
        app.setRemark(po.getRemark());
        app.setNum(po.getNum());
        return app;
    }

    private AppPO convertToPO(App app) {
        AppPO po = new AppPO();
        // 领域层 id 为 String，持久化层为 Long（兼容数据库 bigint 列）
        po.setId(StrUtil.isBlank(app.getId()) ? null : Long.parseLong(app.getId()));
        po.setUuid(app.getUuid());
        po.setAppName(app.getAppName());
        po.setAppNoun(app.getAppNoun());
        po.setSource(app.getSource());
        po.setLinkType(app.getLinkType());
        po.setLinkUrl(app.getLinkUrl());
        po.setOpenMode(app.getOpenMode());
        po.setTableFormId(app.getTableFormId());
        po.setDataSelectorId(app.getDataSelectorId());
        po.setBusFlowId(app.getBusFlowId());
        po.setBusFlowStepId(app.getBusFlowStepId());
        po.setWebIcon(app.getWebIcon());
        po.setAppIcon(app.getAppIcon());
        po.setAppGroup(app.getAppGroup());
        po.setSubscriptUrl(app.getSubscriptUrl());
        po.setAppShowStatus(app.getAppShowStatus());
        po.setSortNo(app.getSortNo());
        po.setMenuId(app.getMenuId());
        po.setModelId(app.getModelId());
        po.setOaOpenType(app.getOaOpenType());
        po.setAppDescription(app.getAppDescription());
        po.setPrice(app.getPrice());
        po.setIsTrial(app.getIsTrial());
        po.setTrialDay(app.getTrialDay());
        po.setTrialVesion(app.getTrialVesion());
        po.setComputerIcon(app.getComputerIcon());
        po.setPhoneIcon(app.getPhoneIcon());
        po.setTableIcon(app.getTableIcon());
        po.setPopUpHeight(app.getPopUpHeight());
        po.setPopUpWidth(app.getPopUpWidth());
        po.setCreateBy(app.getCreateBy());
        po.setCreateTime(app.getCreateTime());
        po.setUpdateBy(app.getUpdateBy());
        po.setUpdateTime(app.getUpdateTime());
        // 正常记录置 null，让 insert/update 走数据库默认值 '0'；已删除记录写 '1'
        po.setDelFlag(app.getDelFlag() != null && app.getDelFlag() == 1 ? "1" : null);
        po.setRemark(app.getRemark());
        po.setNum(app.getNum());
        return po;
    }
}

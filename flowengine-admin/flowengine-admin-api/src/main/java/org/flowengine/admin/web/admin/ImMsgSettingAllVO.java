package org.flowengine.admin.web.admin;

import org.flowengine.admin.domain.model.business.entity.*;
import lombok.Data;

import java.io.Serializable;
import java.util.List;

/**
 * IM设置全量聚合返回对象
 * <p>前端 im-config.vue 的 loadAllData 一次性加载全部 8 个子功能配置，本 VO 与之字段一一对应。</p>
 *
 * @author WorkBuddy
 */
@Data
public class ImMsgSettingAllVO implements Serializable {
    private static final long serialVersionUID = 1L;

    /** 8.1 窗体右边显示（来自 sys_im_settings，含 xianshi / authorityManagement） */
    private List<IMSettings> imMsgSetting;
    /** 8.2 消息存储时长 */
    private List<ImMsgSaveSetting> imMsgSaveSettings;
    /** 8.3 可撤回设置 */
    private List<ImMsgRecallSetting> imMsgRecallSettings;
    /** 8.4 聊天监控设置 */
    private List<ImMsgMonitoringSetting> imMsgMonitoringSettings;
    /** 8.5 全局禁言设置 */
    private List<ImMsgJinyanSetting> imMsgJinyanSettings;
    /** 8.6 禁用IM设置 */
    private List<ImMsgForbiddeSetting> imMsgForbiddeSettings;
    /** 8.7 列表自定义 */
    private List<ImSettingsCustomList> imCustomLists;
    /** 8.8 左上角自定义 */
    private List<ImSettingsCorner> imTopLeftCornerCustoms;
}

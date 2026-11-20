package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 个人设置 VO（语言与主题）
 *
 * <p>与 {@link org.flowengine.system.domain.bo.SysUserSettingsBo} 成对：
 * 写入走 PUT /system/user/settings，读取走 GET /system/user/settings。
 *
 * <p>只暴露 locale / themeSettings 两个字段，不返回 sys_user 上的其它列
 * （口令哈希、手机号、邮箱等）。用户 ID 一律由登录态决定，不接受前端传值，
 * 与写入接口的权限口径保持一致（只能读自己的设置）。
 *
 * @author 陈伟华
 * @date 2026-11-17
 */
@Data
public class SysUserSettingsVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 语言
     */
    private String locale;

    /**
     * 主题设置（JSON 字符串，内容结构由前端约定）
     */
    private String themeSettings;
}

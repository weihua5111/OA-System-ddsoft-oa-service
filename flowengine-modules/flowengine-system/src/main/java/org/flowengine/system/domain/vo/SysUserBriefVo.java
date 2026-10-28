package org.flowengine.system.domain.vo;

import lombok.Data;
import org.flowengine.common.translation.annotation.Translation;
import org.flowengine.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;

/**
 * 用户简要信息（前端 {@code GET /system/user/info} 的返回契约）。
 *
 * <p>20261022-chenweihua 新增。此前前端 {@code oa-web/src/service/api/project.ts} 的
 * {@code fetchUserInfo} 调用 {@code GET /system/user/info?userid=xxx}，
 * 但后端从未存在过该端点：路径被 {@code SysUserController#getInfo} 的
 * {@code @GetMapping({"/", "/{userId}"})} 吞掉，拿 {@code "info"} 去转 {@code Long}，
 * 抛 MethodArgumentTypeMismatchException，日志表现为「请求参数类型不匹配」
 * ——把「端点不存在」伪装成了「接口参数有问题」，排查方向被带偏。
 * 路径收紧成 {@code \d+} 之后该请求会走 404，故补上本 VO 与对应端点。
 *
 * <p><b>为什么不用 {@link SysUserVo} 直接返回</b>：{@code SysUserVo} 是用户管理的
 * 全量视图，除本端点要的字段外还带 idCard / address / wechat / loginIp / themeSettings
 * 等敏感或无关字段；而前端此处只需要「选人组件里显示一个人」的那几个字段。
 * 收窄成显式字段，既满足契约，又不会顺手把个人信息批量放出去。
 *
 * <p>字段名与前端 {@code project.ts:642-652} 声明的类型逐字对齐
 * （{@code id}/{@code name}/{@code nickName}/{@code avatar}/{@code deptName}/
 * {@code postName}/{@code phone}/{@code email}），改动任一侧都会静默失配。
 *
 * <p>本 VO 的字段与 {@code SysUserVo} 不逐字相同（{@code id} vs {@code userId}、
 * {@code name} vs {@code nickName}、多了 {@code postName}），MapStruct 自动映射反而要靠
 * 一串 {@code @AutoMapping} 硬凑，因此刻意不加 {@code @AutoMapper}：
 * {@code SysUserController#getUserBriefInfo} 手工逐字段赋值，读起来比隐式映射更直白，
 * 也避免为一个只有 8 个字段的返回体生成一整套映射代码。
 */
@Data
public class SysUserBriefVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户ID（前端按 {@code id} 取值）
     */
    private Long id;

    /**
     * 用户昵称（前端按 {@code name} 取值，显示名）
     */
    private String name;

    /**
     * 用户昵称
     */
    private String nickName;

    /**
     * 头像地址。
     *
     * <p>20261022-chenweihua：声明为 {@code Long}（OSS 对象 ID）+ {@code @Translation}，
     * 由翻译器在序列化时换成可访问的 URL——与 {@code SysUserVo.avatar} 同一套机制。
     * 若在 Controller 里直接 {@code String.valueOf(avatar)}，前端拿到的是 OSS ID 数字串，
     * 不是能渲染的图片地址。
     */
    @Translation(type = TransConstant.OSS_ID_TO_URL)
    private Long avatar;

    /**
     * 部门名
     */
    private String deptName;

    /**
     * 岗位名（多岗位以「，」分隔，与 {@code selectUserPostGroup} 口径一致）
     */
    private String postName;

    /**
     * 手机号码
     */
    private String phone;

    /**
     * 用户邮箱
     */
    private String email;
}
package org.flowengine.system.controller.monitor;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.exception.NotLoginException;
import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.domain.R;
import org.flowengine.common.core.utils.StreamUtils;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.idempotent.annotation.RepeatSubmit;
import org.flowengine.common.log.annotation.Log;
import org.flowengine.common.log.enums.BusinessType;
import org.flowengine.common.mybatis.core.page.TableDataInfo;
import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.common.web.core.BaseController;
import org.flowengine.system.domain.SysUserOnline;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * 在线用户监控
 *
 * @author 陈伟华
 */
@Slf4j
@RequiredArgsConstructor
@RestController
@RequestMapping("/monitor/online")
public class SysUserOnlineController extends BaseController {

    /**
     * 获取在线用户监控列表
     *
     * @param ipaddr   IP地址
     * @param userName 用户名
     */
    @SaCheckPermission("monitor:online:list")
    @GetMapping("/list")
    public TableDataInfo<SysUserOnline> list(String ipaddr, String userName) {
        // 获取所有未过期的 token
        String prefix = org.flowengine.common.core.constant.CacheConstants.ONLINE_TOKEN_KEY;
        Collection<String> keys = RedisUtils.keys(prefix + "*");
        List<org.flowengine.common.core.domain.dto.UserOnlineDTO> userOnlineDTOList = new ArrayList<>();
        for (String key : keys) {
            // 去掉前缀获取 token
            String token = key.substring(prefix.length());
            // 如果已经过期则跳过
            if (StpUtil.stpLogic.getTokenActiveTimeoutByToken(token) < -1) {
                continue;
            }
            try {
                userOnlineDTOList.add(RedisUtils.getCacheObject(prefix + token));
            } catch (Exception e) {
                // 数据损坏，自动清理
                // 20260907-chenweihua-安全加固：日志Token截断，修复SEC-H7明文Token泄露
                log.warn("在线用户数据损坏，已自动清理: {}***", cn.hutool.core.util.StrUtil.sub(token, 0, Math.min(10, token.length())));
                RedisUtils.deleteObject(key);
            }
        }
        if (StringUtils.isNotEmpty(ipaddr) && StringUtils.isNotEmpty(userName)) {
            userOnlineDTOList = StreamUtils.filter(userOnlineDTOList, userOnline ->
                StringUtils.equals(ipaddr, userOnline.getIpaddr()) &&
                    StringUtils.equals(userName, userOnline.getUserName())
            );
        } else if (StringUtils.isNotEmpty(ipaddr)) {
            userOnlineDTOList = StreamUtils.filter(userOnlineDTOList, userOnline ->
                StringUtils.equals(ipaddr, userOnline.getIpaddr())
            );
        } else if (StringUtils.isNotEmpty(userName)) {
            userOnlineDTOList = StreamUtils.filter(userOnlineDTOList, userOnline ->
                StringUtils.equals(userName, userOnline.getUserName())
            );
        }
        Collections.reverse(userOnlineDTOList);
        userOnlineDTOList.removeAll(Collections.singleton(null));
        List<SysUserOnline> userOnlineList = BeanUtil.copyToList(userOnlineDTOList, SysUserOnline.class);
        // 20261002-整改：标记当前会话（后端对比当前 token 与行 tokenId，isCurrent 由后端计算）
        String currentToken = StpUtil.getTokenValue();
        userOnlineList.forEach(online -> online.setIsCurrent(StringUtils.equals(currentToken, online.getTokenId())));
        return TableDataInfo.build(userOnlineList);
    }

    /**
     * 强退用户
     *
     * @param tokenId token值
     */
    @SaCheckPermission("monitor:online:forceLogout")
    @Log(title = "在线用户", businessType = BusinessType.FORCE)
    @RepeatSubmit()
    @DeleteMapping("/{tokenId}")
    public R<Void> forceLogout(@PathVariable String tokenId) {
        try {
            StpUtil.kickoutByTokenValue(tokenId);
        } catch (Exception e) {
            // API禁用或token无效时，直接删除Redis中的损坏数据
            // 20260907-chenweihua-安全加固：日志Token截断，修复SEC-H7明文Token泄露
            log.warn("踢出用户失败（可能数据损坏），尝试清理: {}***", cn.hutool.core.util.StrUtil.sub(tokenId, 0, Math.min(10, tokenId.length())));
            String key = org.flowengine.common.core.constant.CacheConstants.ONLINE_TOKEN_KEY + tokenId;
            try {
                RedisUtils.deleteObject(key);
                log.info("已清理损坏的在线用户数据: {}***", cn.hutool.core.util.StrUtil.sub(tokenId, 0, Math.min(10, tokenId.length())));
            } catch (Exception ex) {
                log.error("清理失败: {}***", cn.hutool.core.util.StrUtil.sub(tokenId, 0, Math.min(10, tokenId.length())), ex);
            }
        }
        return R.ok();
    }

    /**
     * 获取当前用户登录在线设备
     */
    @GetMapping()
    public TableDataInfo<SysUserOnline> getInfo() {
        // 获取指定账号 id 的 token 集合
        List<String> tokenIds = StpUtil.getTokenValueListByLoginId(StpUtil.getLoginIdAsString());
        List<org.flowengine.common.core.domain.dto.UserOnlineDTO> userOnlineDTOList = tokenIds.stream()
            .filter(token -> StpUtil.stpLogic.getTokenActiveTimeoutByToken(token) >= -1)
            .map(token -> {
                try {
                    return (org.flowengine.common.core.domain.dto.UserOnlineDTO) RedisUtils.getCacheObject(org.flowengine.common.core.constant.CacheConstants.ONLINE_TOKEN_KEY + token);
                } catch (Exception e) {
                    // 20260907-chenweihua-安全加固：日志Token截断，修复SEC-H7明文Token泄露
                    log.warn("在线用户数据损坏，已自动清理: {}***", cn.hutool.core.util.StrUtil.sub(token, 0, Math.min(10, token.length())));
                    RedisUtils.deleteObject(org.flowengine.common.core.constant.CacheConstants.ONLINE_TOKEN_KEY + token);
                    return null;
                }
            })
            .filter(dto -> dto != null)
            .collect(Collectors.toList());
        //复制和处理 SysUserOnline 对象列表
        Collections.reverse(userOnlineDTOList);
        List<SysUserOnline> userOnlineList = BeanUtil.copyToList(userOnlineDTOList, SysUserOnline.class);
        return TableDataInfo.build(userOnlineList);
    }

    /**
     * 强退当前在线设备
     *
     * @param tokenId token值
     */
    @Log(title = "在线设备", businessType = BusinessType.FORCE)
    @RepeatSubmit()
    @DeleteMapping("/myself/{tokenId}")
    public R<Void> remove(@PathVariable("tokenId") String tokenId) {
        if (tokenId == null || tokenId.isEmpty() || "undefined".equals(tokenId)) {
            return R.fail("无效的会话ID");
        }
        try {
            List<String> keys = StpUtil.getTokenValueListByLoginId(StpUtil.getLoginIdAsString());
            keys.stream()
                .filter(key -> key.equals(tokenId))
                .findFirst()
                .ifPresent(key -> StpUtil.kickoutByTokenValue(tokenId));
        } catch (Exception e) {
            // API禁用或token无效时，直接删除Redis中的损坏数据
            // 20260907-chenweihua-安全加固：日志Token截断，修复SEC-H7明文Token泄露
            log.warn("强退设备失败（可能数据损坏），尝试清理: {}***", cn.hutool.core.util.StrUtil.sub(tokenId, 0, Math.min(10, tokenId.length())));
            String key = org.flowengine.common.core.constant.CacheConstants.ONLINE_TOKEN_KEY + tokenId;
            try {
                RedisUtils.deleteObject(key);
                log.info("已清理损坏的在线用户数据: {}***", cn.hutool.core.util.StrUtil.sub(tokenId, 0, Math.min(10, tokenId.length())));
            } catch (Exception ex) {
                log.error("清理失败: {}***", cn.hutool.core.util.StrUtil.sub(tokenId, 0, Math.min(10, tokenId.length())), ex);
            }
        }
        return R.ok();
    }

    /**
     * 清理所有损坏的在线用户数据
     */
    @SaCheckPermission("monitor:online:clean")
    @Log(title = "在线用户", businessType = BusinessType.CLEAN)
    @DeleteMapping("/clean")
    public R<Void> clean() {
        String prefix = org.flowengine.common.core.constant.CacheConstants.ONLINE_TOKEN_KEY;
        Collection<String> keys = RedisUtils.keys(prefix + "*");
        int count = 0;
        for (String key : keys) {
            try {
                RedisUtils.getCacheObject(key);
            } catch (Exception e) {
                // 数据损坏，删除
                RedisUtils.deleteObject(key);
                count++;
                log.info("清理损坏的在线用户数据: {}", key);
            }
        }
        return R.ok("已清理 " + count + " 条损坏数据");
    }

}
